package scalapb.compiler

import com.google.protobuf.Descriptors._
import scala.jdk.CollectionConverters._
import com.google.protobuf.Descriptors.FieldDescriptor.Type

private[compiler] class ParseFromGenerator(
    implicits: DescriptorImplicits,
    generator: ProtobufGenerator,
    message: Descriptor
) {
  import implicits._
  import DescriptorImplicits.AsSymbolExtension
  import generator.{
    toBaseTypeExpr,
    toCustomTypeExpr,
    defaultValueForGet,
    defaultValueForDefaultInstance,
    toBaseFieldType,
    toCustomType
  }
  case class Field(
      name: String,
      targetName: String,
      typeName: String,
      default: String,
      accessor: String => String,
      builder: String,
      isRepeated: Boolean
  )

  val fields = message.fieldsWithoutOneofs.map { field =>
    if (usesBaseTypeInBuilder(field)) {
      // To handle custom types that have no default values, we wrap required/no-boxed messages in
      // Option during parsing. We also apply the type mapper after parsing is complete.
      if (field.isMessage)
        Field(
          s"__${field.scalaName}",
          field.scalaName.asSymbol,
          s"_root_.scala.Option[${field.baseSingleScalaTypeName}]",
          C.None,
          base =>
            s"_root_.scala.Some(${toBaseTypeExpr(field)(s"$base.${field.scalaName.asSymbol}", EnclosingType.None)})",
          toCustomTypeExpr(field)(
            s"__${field.scalaName}.getOrElse(${field.getMessageType.scalaType.fullName}.defaultInstance)",
            EnclosingType.None
          ),
          field.isRepeated
        )
      else
        Field(
          s"__${field.scalaName}",
          field.scalaName.asSymbol,
          field.baseSingleScalaTypeName,
          defaultValueForGet(field, uncustomized = true),
          base => toBaseTypeExpr(field)(s"$base.${field.scalaName.asSymbol}", EnclosingType.None),
          toCustomTypeExpr(field)(s"__${field.scalaName}", EnclosingType.None),
          field.isRepeated
        )
    } else if (!field.isRepeated)
      Field(
        s"__${field.scalaName}",
        field.scalaName.asSymbol,
        field.scalaTypeName,
        defaultValueForDefaultInstance(field),
        base => s"$base.${field.scalaName.asSymbol}",
        s"__${field.scalaName}",
        field.isRepeated
      )
    else {
      Field(
        s"__${field.scalaName}",
        field.scalaName.asSymbol,
        field.collection.builderType,
        field.collection.newBuilder,
        base => {
          val it =
            if (field.collection.adapter.isDefined)
              field.collection.iterator(s"$base.${field.scalaName.asSymbol}", EnclosingType.None)
            else s"$base.${field.scalaName.asSymbol}"
          s"${field.collection.newBuilder} ++= $it"
        },
        if (field.collection.adapter.isDefined)
          s"__${field.scalaName}.result().fold(throw _, identity(_))"
        else
          s"__${field.scalaName}.result()",
        field.isRepeated
      )
    }
  } ++ message.getRealOneofs.asScala.map { oneof =>
    Field(
      s"__${oneof.scalaName.name}",
      oneof.scalaName.name.asSymbol,
      oneof.scalaType.fullName,
      oneof.empty.fullName,
      base => s"$base.${oneof.scalaName.nameSymbol}",
      s"__${oneof.scalaName.name}",
      isRepeated = false
    )
  } ++ (if (message.preservesUnknownFields)
          Seq(
            Field(
              "`_unknownFields__`",
              "unknownFields",
              "_root_.scalapb.UnknownFieldSet.Builder",
              "null",
              base =>
                s"if ($base.unknownFields.isEmpty)${message.V.Then} null else new _root_.scalapb.UnknownFieldSet.Builder($base.unknownFields)",
              s"if (_unknownFields__ == null)${message.V.Then} _root_.scalapb.UnknownFieldSet.empty else _unknownFields__.result()",
              false
            )
          )
        else Seq.empty)

  private def usesBaseTypeInBuilder(field: FieldDescriptor) = field.isSingular

  private def isClosedEnum(field: FieldDescriptor): Boolean =
    message.getFile.respectsEnumOpenness && field.isEnum && field.getEnumType.isClosed

  private def unknownValue(field: FieldDescriptor, method: String, value: String): String =
    if (message.preservesUnknownFields)
      s"""if (_unknownFields__ == null)${message.V.Then} {
         |  _unknownFields__ = new _root_.scalapb.UnknownFieldSet.Builder()
         |}
         |_unknownFields__.$method(${field.getNumber}, $value)""".stripMargin
    else "()"

  private def readClosedEnum(field: FieldDescriptor, update: String): String = {
    val fieldNumber = if (message.preservesUnknownFields) s", ${field.getNumber}" else ""
    s"""val _enumValue__ = _readEnum__(${field.getEnumType.scalaType.fullName}$fieldNumber)
       |if (_enumValue__ != null)${message.V.Then} {
       |  ${update.replace("\n", "\n  ")}
       |}""".stripMargin
  }

  val requiredFieldMap: Map[FieldDescriptor, Int] =
    message.fields.filter(fd => fd.isRequired || fd.noBoxRequired).zipWithIndex.toMap

  val myFullScalaName = message.scalaType.fullName

  def generateParseFrom(printer: FunctionalPrinter): FunctionalPrinter = {
    printer
      .add(
        s"def parseFrom(`_input__`: _root_.com.google.protobuf.CodedInputStream): $myFullScalaName = __parseFrom(_input__, _root_.scala.None)",
        s"override def merge(`_message__`: $myFullScalaName, `_input__`: _root_.com.google.protobuf.CodedInputStream): $myFullScalaName = __parseFrom(_input__, _root_.scala.Some(_message__))",
        s"private def __parseFrom(`_input__`: _root_.com.google.protobuf.CodedInputStream, `_base__`: _root_.scala.Option[$myFullScalaName]): $myFullScalaName = {"
      )
      .indented(
        _.when(requiredFieldMap.nonEmpty) { fp =>
          // Sets the bit 0...(n-1) inclusive to 1.
          def hexBits(n: Int): String = "0x%xL".format((0 to (n - 1)).map(i => (1L << i)).sum)
          val requiredFieldCount      = requiredFieldMap.size
          val fullWords               = (requiredFieldCount - 1) / 64
          val bits: Seq[String]       = (1 to fullWords).map(_ => hexBits(64)) :+ hexBits(
            requiredFieldCount - 64 * fullWords
          )
          fp.print(bits.zipWithIndex) { case (fp, (bn, index)) =>
            fp.add(
              s"var __requiredFields$index: _root_.scala.Long = if (_base__.isEmpty)${message.V.Then} $bn else 0L"
            )
          }
        }
          .print(fields) { (fp, f) =>
            // An optional seed handles both case classes and generated value classes.
            // Fresh parsing uses None; merging initializes fields from the existing message.
            val accessor =
              f.accessor("_base__.get")
            val keyword = if (f.isRepeated) "val" else "var"
            fp.add(
              s"$keyword ${f.name}: ${f.typeName} = if (_base__.isEmpty)${message.V.Then} ${f.default} else $accessor"
            )
          }
          .when(message.fields.exists(isClosedEnum)) { fp =>
            val fieldNumber =
              if (message.preservesUnknownFields) ", fieldNumber: _root_.scala.Int" else ""
            fp.add(
              s"def _readEnum__[A <: _root_.scalapb.GeneratedEnum](companion: _root_.scalapb.GeneratedEnumCompanion[A]$fieldNumber): A = {",
              "  val value = companion.fromValue(_input__.readEnum())",
              s"  if (value.isUnrecognized)${message.V.Then} {"
            ).when(message.preservesUnknownFields)(
              _.add(
                s"    if (_unknownFields__ == null)${message.V.Then} {",
                "      _unknownFields__ = new _root_.scalapb.UnknownFieldSet.Builder()",
                "    }",
                "    _unknownFields__.addVarint(fieldNumber, value.value.toLong)"
              )
            ).add(
              // Null is internal to this helper: callers only update fields for recognized values.
              "    null.asInstanceOf[A]",
              "  } else value",
              "}"
            )
          }
          .add(
            s"""var _done__ = false
               |while (!_done__)${message.V.Do} {
               |  val _tag__ = _input__.readTag()
               |  _tag__ match {
               |    case 0 => _done__ = true
               |    case tag if _root_.scalapb.WireType.isEndGroup(tag) => _done__ = true""".stripMargin
          )
          .print(message.fields) { (printer, field) =>
            val p = {
              val newValBase = if (field.isMessage) {
                // In 0.10.x we can't simply call any of the new methods that relies on Builder,
                // since the references message may have been generated using an older version of
                // ScalaPB.
                val baseName   = field.baseSingleScalaTypeName
                val readMethod = if (field.isGroup) "readGroup" else "readMessage"
                val inputArgs  = if (field.isGroup) s"_input__, ${field.getNumber}" else "_input__"
                val read       =
                  if (field.isRepeated)
                    s"_root_.scalapb.LiteParser.$readMethod[$baseName]($inputArgs)"
                  else if (usesBaseTypeInBuilder(field)) {
                    s"_root_.scala.Some(__${field.scalaName}.fold(_root_.scalapb.LiteParser.$readMethod[$baseName]($inputArgs))(_root_.scalapb.LiteParser.$readMethod($inputArgs, _)))"
                  } else {
                    val expr =
                      if (field.isInOneof)
                        s"__${field.getContainingOneof.scalaName.name}.${field.scalaName.asSymbol}"
                      else s"__${field.scalaName}"
                    val mappedType = toBaseFieldType(field).apply(expr, field.enclosingType)
                    if (field.isInOneof || field.supportsPresence)
                      s"$mappedType.fold(_root_.scalapb.LiteParser.$readMethod[$baseName]($inputArgs))(_root_.scalapb.LiteParser.$readMethod($inputArgs, _))"
                    else
                      s"_root_.scalapb.LiteParser.$readMethod[$baseName]($inputArgs, $mappedType)"
                  }
                read
              } else if (field.isEnum)
                s"${field.getEnumType.scalaType.fullName}.fromValue(_input__.readEnum())"
              else if (field.getType == Type.STRING) {
                val validate =
                  (field.getFile.toProto.getSyntax != "editions" &&
                    !field.getFile.scalaOptions.getUseSchemaUtf8Validation) || field
                    .needsUtf8Check()
                if (field.shouldBeLazyUtf8String) {
                  // Validation is much cheaper than decoding because it allocates nothing,
                  // which is why it applies even to lazy strings
                  if (validate) "_root_.scalapb.LiteParser.readUtf8Bytes(_input__)"
                  else "_input__.readBytes()"
                } else {
                  if (validate) "_input__.readStringRequireUtf8()"
                  else "_input__.readString()"
                }
              } else s"_input__.read${Types.capitalizedType(field.getType)}()"

              val baseValue = if (isClosedEnum(field)) "_enumValue__" else newValBase
              val newVal    =
                if (!usesBaseTypeInBuilder(field)) toCustomType(field)(baseValue) else baseValue

              val updateOp =
                if (field.supportsPresence) s"__${field.scalaName} = _root_.scala.Option($newVal)"
                else if (field.isInOneof) {
                  s"__${field.getContainingOneof.scalaName.name} = ${field.oneOfTypeName.fullName}($newVal)"
                } else if (field.isRepeated) s"__${field.scalaName} += $newVal"
                else s"__${field.scalaName} = $newVal"

              val update = if (field.isRequired || field.noBoxRequired) {
                val fieldNumber = requiredFieldMap(field)
                s"$updateOp\n__requiredFields${fieldNumber / 64} &= 0x${"%x".format(~(1L << fieldNumber))}L"
              } else updateOp
              val body =
                if (isClosedEnum(field)) readClosedEnum(field, update)
                else if (
                  field.isMapField && isClosedEnum(field.mapType.valueField) &&
                  (field.mapType.keyField.customSingleScalaTypeName.isDefined ||
                    field.mapType.valueField.customSingleScalaTypeName.isDefined)
                ) {
                  // Preserve per-occurrence validation performed by custom type mappers.
                  val entryType  = field.getMessageType.scalaType.fullName
                  val enumType   = field.mapType.valueField.getEnumType.scalaType.fullName
                  val entryInput =
                    "_root_.scalapb.ClosedEnumMapEntry.inputFor(_entryBytes__, _input__)"
                  val mappedEntry =
                    toCustomType(field)(s"$entryType.parseFrom($entryInput)")
                  val validateKeyUtf8 = field.mapType.keyField.needsUtf8Check()
                  s"""val _entryBytes__ = _input__.readBytes()
                     |if (_root_.scalapb.ClosedEnumMapEntry.isUnknown($entryInput, $enumType, $validateKeyUtf8))${message.V.Then} {
                     |  ${unknownValue(field, "addLengthDelimited", "_entryBytes__")
                      .replace("\n", "\n  ")}
                     |} else {
                     |  __${field.scalaName} += $mappedEntry
                     |}""".stripMargin
                } else if (field.isMapField && isClosedEnum(field.mapType.valueField)) {
                  // Decode once, but defer type mappers until the final enum number is known.
                  // Rejected entries retain their exact wire payload. String validation records
                  // malformed overwritten keys too, matching the ordinary entry parser.
                  val key        = field.mapType.keyField
                  val value      = field.mapType.valueField
                  val enumType   = value.getEnumType.scalaType.fullName
                  val stringKey  = key.getType == Type.STRING
                  val keyDefault =
                    if (stringKey) "_root_.com.google.protobuf.ByteString.EMPTY"
                    else defaultValueForGet(key, uncustomized = true)
                  val keyRead =
                    if (stringKey) "_entryInput__.readBytes()"
                    else s"_entryInput__.read${Types.capitalizedType(key.getType)}()"
                  val keyTag           = (1 << 3) + Types.wireType(key.getType)
                  val validateKnownKey = stringKey && (
                    (key.getFile.toProto.getSyntax != "editions" && !key.getFile.scalaOptions.getUseSchemaUtf8Validation) || key
                      .needsUtf8Check()
                  )
                  val validateUnknownKey = stringKey && key.needsUtf8Check()
                  val checkKey           =
                    if (validateKnownKey || validateUnknownKey)
                      "_invalidKey__ = _invalidKey__ || !_key__.isValidUtf8()"
                    else ""
                  val validate =
                    if (validateKnownKey || validateUnknownKey)
                      s"""if (_invalidKey__ && (${validateUnknownKey} || !_enumValue__.isUnrecognized))${message.V.Then} {
                         |  throw new _root_.com.google.protobuf.InvalidProtocolBufferException("Protocol message had invalid UTF-8.")
                         |}""".stripMargin
                    else ""
                  val keyValue =
                    toCustomType(key)(if (stringKey) "_key__.toStringUtf8()" else "_key__")
                  val enumValue = toCustomType(value)("_enumValue__")
                  s"""val _entryBytes__ = _input__.readBytes()
                     |val _entryInput__ = _root_.scalapb.ClosedEnumMapEntry.inputFor(_entryBytes__, _input__)
                     |var _key__ = $keyDefault
                     |var _value__ = 0
                     |${if (validateKnownKey || validateUnknownKey) "var _invalidKey__ = false"
                    else ""}
                     |var _entryTag__ = _entryInput__.readTag()
                     |while (_entryTag__ != 0)${message.V.Do} {
                     |  _entryTag__ match {
                     |    case $keyTag =>
                     |      _key__ = $keyRead
                     |      $checkKey
                     |    case 16 => _value__ = _entryInput__.readEnum()
                     |    case tag =>
                     |      if (!_entryInput__.skipField(tag))${message.V.Then} {
                     |        throw new _root_.com.google.protobuf.InvalidProtocolBufferException("Unexpected end-group in map entry.")
                     |      }
                     |  }
                     |  _entryTag__ = _entryInput__.readTag()
                     |}
                     |val _enumValue__ = $enumType.fromValue(_value__)
                     |$validate
                     |if (_enumValue__.isUnrecognized)${message.V.Then} {
                     |  ${unknownValue(field, "addLengthDelimited", "_entryBytes__")
                      .replace("\n", "\n  ")}
                     |} else {
                     |  __${field.scalaName} += (($keyValue, $enumValue))
                     |}""".stripMargin
                } else update
              printer
                .add(s"    case ${(field.getNumber << 3) + Types.wireType(field.getType)} =>")
                .add(body.split("\n").iterator.map("      " + _).toSeq: _*)
            }

            if (field.isPackable) {
              val read = {
                val tmp = s"""_input__.read${Types.capitalizedType(field.getType)}()"""
                if (field.isEnum)
                  s"${field.getEnumType.scalaType.fullName}.fromValue($tmp)"
                else tmp
              }
              val readExpr = toCustomType(field)(read)
              val update   =
                if (isClosedEnum(field))
                  readClosedEnum(
                    field,
                    s"__${field.scalaName} += ${toCustomType(field)("_enumValue__")}"
                  )
                else s"__${field.scalaName} += $readExpr"
              p.add(s"""    case ${(field.getNumber << 3) + Types.WIRETYPE_LENGTH_DELIMITED} => {
                       |      val length = _input__.readRawVarint32()
                       |      val oldLimit = _input__.pushLimit(length)
                       |      while (_input__.getBytesUntilLimit > 0)${message.V.Do} {
                       |        ${update.replace("\n", "\n        ")}
                       |      }
                       |      _input__.popLimit(oldLimit)
                       |    }""".stripMargin)
            } else p
          }
          .when(!message.preservesUnknownFields)(
            _.add(
              "    case tag => _input__.skipField(tag)"
            )
          )
          .when(message.preservesUnknownFields)(
            _.add(
              s"""    case tag =>
                 |      if (_unknownFields__ == null)${message.V.Then} {
                 |        _unknownFields__ = new _root_.scalapb.UnknownFieldSet.Builder()
                 |      }
                 |      ${if (message.getOptions.getMessageSetWireFormat)
                  s"if (tag == 11)${message.V.Then} _unknownFields__.parseMessageSetItem(_input__) else _unknownFields__.parseField(tag, _input__)"
                else "val _ = _unknownFields__.parseField(tag, _input__)"}""".stripMargin
            )
          )
          .add("  }")
          .add("}")
          .when(requiredFieldMap.nonEmpty) { p =>
            val r = (0 until (requiredFieldMap.size + 63) / 64)
              .map(i => s"__requiredFields$i != 0L")
              .mkString(" || ")
            val masks = (0 until (requiredFieldMap.size + 63) / 64)
              .map(i => s"__requiredFields$i")
              .mkString(", ")
            p.add(
              s"""if (${r})${message.V.Then} { throw _root_.scalapb.LiteParser.missingRequiredFields(scalaDescriptor, _root_.scala.Array[_root_.scala.Long]($masks)) }"""
            )
          }
          .add(s"$myFullScalaName(")
          .indented(
            _.addWithDelimiter(",")(fields.map(e => s"  ${e.targetName} = ${e.builder}"))
          )
          .add(")")
      )
      .add("}")
  }
}

private[compiler] object ParseFromGenerator {
  def generateParseFrom(implicits: DescriptorImplicits, pb: ProtobufGenerator, message: Descriptor)(
      fp: FunctionalPrinter
  ): FunctionalPrinter = {
    new ParseFromGenerator(implicits, pb, message).generateParseFrom(fp)
  }
}
