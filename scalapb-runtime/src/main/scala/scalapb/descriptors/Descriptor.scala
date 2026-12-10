package scalapb.descriptors

import com.google.protobuf.descriptor._
import com.google.protobuf.descriptor.FeatureSet._
import com.google.protobuf.util.json_enumvalue_options.JsonEnumvalueOptionsProto

import annotation.tailrec

sealed trait ScalaType {
  type PValueType <: PValue
}

object ScalaType {
  case object Boolean extends ScalaType {
    type PValueType = PBoolean
  }

  case object ByteString extends ScalaType {
    type PValueType = PByteString
  }

  case object Double extends ScalaType {
    type PValueType = PDouble
  }

  case object Float extends ScalaType {
    type PValueType = PFloat
  }

  case object Int extends ScalaType {
    type PValueType = PInt
  }

  case object Long extends ScalaType {
    type PValueType = PLong
  }

  case object String extends ScalaType {
    type PValueType = PString
  }

  case class Message(descriptor: Descriptor) extends ScalaType {
    type PValueType = PMessage
  }

  case class Enum(descriptor: EnumDescriptor) extends ScalaType {
    type PValueType = PEnum
  }
}

class DescriptorValidationException(descriptor: BaseDescriptor, msg: String)
    extends Exception(descriptor.fullName + ": " + msg)

sealed trait BaseDescriptor {
  def fullName: String
}

class PackageDescriptor private[descriptors] (val fullName: String) extends BaseDescriptor {
  override def toString: String = fullName
}

class Descriptor private[descriptors] (
    val fullName: String,
    val index: Int,
    val asProto: DescriptorProto,
    val containingMessage: Option[Descriptor],
    val file: FileDescriptor
) extends BaseDescriptor {
  val nestedMessages: Vector[Descriptor] = asProto.nestedType.zipWithIndex.map { case (d, index) =>
    new Descriptor(FileDescriptor.join(fullName, d.getName), index, d, Some(this), file)
  }.toVector

  val enums: Vector[EnumDescriptor] = asProto.enumType.zipWithIndex.map { case (d, index) =>
    new EnumDescriptor(FileDescriptor.join(fullName, d.getName), index, d, Some(this), file)
  }.toVector

  lazy val fields: Vector[FieldDescriptor] =
    asProto.field.zipWithIndex.map { case (fd, index) =>
      FieldDescriptor.buildFieldDescriptor(fd, index, this)
    }.toVector

  private lazy val sortedFields: Array[FieldDescriptor] = fields.toArray.sortBy(_.number)

  lazy val oneofs = asProto.oneofDecl.toVector.zipWithIndex.map { case (oneof, index) =>
    val oneofFields = fields.filter { t =>
      t.asProto.oneofIndex.isDefined && t.asProto.oneofIndex.get == index
    }
    new OneofDescriptor(FileDescriptor.join(fullName, oneof.getName), this, oneofFields, oneof)
  }

  /** Core protobuf features after applying lexical overrides. */
  lazy val resolvedFeatures: FeatureSet =
    DescriptorFeatures.merge(
      containingMessage.fold(file.resolvedFeatures)(_.resolvedFeatures),
      getOptions.getFeatures
    )

  def name: String = asProto.getName

  def findFieldByName(name: String): Option[FieldDescriptor] =
    file.fieldDescriptorsByName.get((this, name))

  def findFieldByNumber(number: Int): Option[FieldDescriptor] = binarySearchSortedFields(number)

  def location = file.findLocationByPath(SourceCodePath.get(this))

  def getOptions = asProto.getOptions

  override def toString: String = fullName

  private def binarySearchSortedFields(number: Int): Option[FieldDescriptor] = {
    @tailrec
    def go(left: Int, right: Int): Option[FieldDescriptor] =
      if (left <= right) {
        val midIndex: Int             = (left + right) / 2
        val midValue: FieldDescriptor = sortedFields(midIndex)
        val midValueNumber            = midValue.number
        if (number < midValueNumber)
          go(left, midIndex - 1)
        else if (number > midValueNumber)
          go(midIndex + 1, right)
        else
          Some(midValue)
      } else None

    go(0, sortedFields.length - 1)
  }

}

class ServiceDescriptor private[descriptors] (
    val fullName: String,
    val index: Int,
    val asProto: ServiceDescriptorProto,
    val file: FileDescriptor
) extends BaseDescriptor {
  val methods: Vector[MethodDescriptor] =
    (asProto.method.zipWithIndex).map { case (m, index) =>
      new MethodDescriptor(FileDescriptor.join(fullName, m.getName), index, m, this)
    }.toVector

  def name = asProto.getName

  def location = file.findLocationByPath(SourceCodePath.get(this))

  def getOptions = asProto.getOptions
}

class MethodDescriptor private[descriptors] (
    val fullName: String,
    val index: Int,
    val asProto: MethodDescriptorProto,
    val containingService: ServiceDescriptor
) extends BaseDescriptor {
  def name = asProto.getName

  def location = containingService.file.findLocationByPath(SourceCodePath.get(this))

  def getOptions = asProto.getOptions

  lazy val inputType: Descriptor = {
    val inputType = asProto.inputType.getOrElse(
      throw new DescriptorValidationException(
        this,
        s"Missing method input type for method $fullName"
      )
    )

    FileDescriptor.find(containingService.file, this, inputType) match {
      case Some(descriptor: Descriptor) => descriptor
      case Some(otherDescriptor)        =>
        throw new DescriptorValidationException(
          this,
          s"Unexpected descriptor type ${otherDescriptor.getClass.getName} for input type $inputType"
        )
      case None =>
        throw new DescriptorValidationException(
          this,
          s"Couldn't find descriptor for input type $inputType"
        )
    }
  }

  lazy val outputType: Descriptor = {
    val outputType = asProto.outputType.getOrElse(
      throw new DescriptorValidationException(
        this,
        s"Missing method output type for method $fullName"
      )
    )

    FileDescriptor.find(containingService.file, this, outputType) match {
      case Some(descriptor: Descriptor) => descriptor
      case Some(otherDescriptor)        =>
        throw new DescriptorValidationException(
          this,
          s"Unexpected descriptor type ${otherDescriptor.getClass.getName} for output type $outputType"
        )
      case None =>
        throw new DescriptorValidationException(
          this,
          s"Couldn't find descriptor for output type $outputType"
        )
    }
  }
}

class EnumDescriptor private[descriptors] (
    val fullName: String,
    val index: Int,
    val asProto: EnumDescriptorProto,
    val containingMessage: Option[Descriptor],
    val file: FileDescriptor
) extends BaseDescriptor {
  val values: Vector[EnumValueDescriptor] =
    (asProto.value.zipWithIndex).map { case (v, index) =>
      new EnumValueDescriptor(FileDescriptor.join(fullName, v.getName), this, v, index)
    }.toVector

  /** Core protobuf features after applying lexical overrides. */
  lazy val resolvedFeatures: FeatureSet =
    DescriptorFeatures.merge(
      containingMessage.fold(file.resolvedFeatures)(_.resolvedFeatures),
      getOptions.getFeatures
    )

  def isClosed: Boolean = resolvedFeatures.getEnumType == EnumType.CLOSED

  def name = asProto.getName

  def findValueByNumber(number: Int): Option[EnumValueDescriptor] = values.find(_.number == number)

  // We port the trick described here to Scala:
  // https://github.com/protocolbuffers/protobuf/blob/d36c0c538a545fac5d9db6ba65c525246d4efa95/java/core/src/main/java/com/google/protobuf/Descriptors.java#L1600
  // With one difference that we use an Option[Int] as key instead of java.lang.Integer.  We need to have the key
  // reachable from the EnumValueDescriptor, so we take advantage of enumValueDescriptor.proto.number which happens
  // to be Option[Int].
  private val unknownValues = new ConcurrentWeakReferenceMap[Option[Int], EnumValueDescriptor]

  def findValueByNumberCreatingIfUnknown(number: Int): EnumValueDescriptor = {
    findValueByNumber(number).getOrElse {
      val numberKey: Option[Int] = Some(number)
      unknownValues.getOrElseUpdate(
        numberKey, {
          val valueName = s"UNKNOWN_ENUM_VALUE_${name}_${number}"
          val proto     = EnumValueDescriptorProto(name = Some(valueName), number = numberKey)
          new EnumValueDescriptor(FileDescriptor.join(fullName, "Unrecognized"), this, proto, -1)
        }
      )
    }
  }

  def location = file.findLocationByPath(SourceCodePath.get(this))

  def getOptions = asProto.getOptions

  override def toString: String = fullName
}

class EnumValueDescriptor private[descriptors] (
    val fullName: String,
    val containingEnum: EnumDescriptor,
    val asProto: EnumValueDescriptorProto,
    val index: Int
) extends BaseDescriptor {
  def number = asProto.getNumber

  def name = asProto.getName

  /** The custom ProtoJSON name, or the declared enum value name when no option is set. */
  lazy val jsonName: String =
    getOptions.extension(JsonEnumvalueOptionsProto.json).flatMap(_.string).getOrElse(name)

  def scalaName: String =
    asProto.getOptions
      .extension(scalapb.options.ScalapbProto.enumValue)
      .getOrElse(scalapb.options.EnumValueOptions.defaultInstance)
      .getScalaName

  def isUnrecognized = (index == -1)

  def location = containingEnum.file.findLocationByPath(SourceCodePath.get(this))

  def getOptions = asProto.getOptions

  override def toString: String = fullName
}

class FieldDescriptor private[descriptors] (
    val containingMessage: Descriptor,
    val scalaType: ScalaType,
    val index: Int,
    val file: FileDescriptor,
    val asProto: FieldDescriptorProto
) extends BaseDescriptor {
  def name: String = asProto.getName

  def scalaName: String =
    asProto.getOptions
      .extension(scalapb.options.ScalapbProto.field)
      .getOrElse(scalapb.options.FieldOptions.defaultInstance)
      .getScalaName

  def number: Int = asProto.getNumber

  def containingOneof: Option[OneofDescriptor] = asProto.oneofIndex.map(containingMessage.oneofs)

  /** Resolved core features; language-specific feature extensions are not interpreted. */
  lazy val resolvedFeatures: FeatureSet = {
    val parent = asProto.oneofIndex.fold(containingMessage.resolvedFeatures) { index =>
      DescriptorFeatures.merge(
        containingMessage.resolvedFeatures,
        containingMessage.asProto.oneofDecl(index).getOptions.getFeatures
      )
    }
    val inherited = DescriptorFeatures.merge(parent, getOptions.getFeatures)
    // Normalize legacy options once so the semantic accessors are syntax-independent.
    if (file.isEdition) inherited
    else
      inherited.copy(
        fieldPresence = Some(
          if (asProto.getLabel.isLabelRequired) FieldPresence.LEGACY_REQUIRED
          else if (asProto.getProto3Optional) FieldPresence.EXPLICIT
          else inherited.getFieldPresence
        ),
        repeatedFieldEncoding = getOptions.packed
          .map { packed =>
            if (packed) RepeatedFieldEncoding.PACKED
            else RepeatedFieldEncoding.EXPANDED
          }
          .orElse(inherited.repeatedFieldEncoding),
        messageEncoding = Some(
          if (asProto.getType.isTypeGroup) MessageEncoding.DELIMITED
          else MessageEncoding.LENGTH_PREFIXED
        )
      )
  }

  def isOptional = !isRequired && !isRepeated

  def isRequired =
    !isRepeated && resolvedFeatures.getFieldPresence == FieldPresence.LEGACY_REQUIRED

  /** Whether a singular field distinguishes an unset value from its default. */
  def hasPresence: Boolean = !isRepeated && (
    asProto.oneofIndex.isDefined || scalaType.isInstanceOf[ScalaType.Message] ||
      resolvedFeatures.getFieldPresence != FieldPresence.IMPLICIT
  )

  def isPackable: Boolean = isRepeated && (scalaType match {
    case ScalaType.String | ScalaType.ByteString | ScalaType.Message(_) => false
    case _                                                              => true
  })

  def isPacked: Boolean = isPackable &&
    resolvedFeatures.getRepeatedFieldEncoding == RepeatedFieldEncoding.PACKED

  /** The schema's UTF-8 policy, independent of language-specific parser behavior. */
  def needsUtf8Check: Boolean = scalaType == ScalaType.String &&
    resolvedFeatures.getUtf8Validation == Utf8Validation.VERIFY

  /** Maps always use length-prefixed encoding, including their synthetic entry fields. */
  def messageEncoding: MessageEncoding =
    if (
      scalaType.isInstanceOf[ScalaType.Message] && !isMapField &&
      !containingMessage.getOptions.getMapEntry
    )
      resolvedFeatures.getMessageEncoding
    else MessageEncoding.LENGTH_PREFIXED

  /** Legacy group names are preserved by structurally equivalent Editions fields. */
  def textFormatName: String = scalaType match {
    case ScalaType.Message(message)
        if messageEncoding == MessageEncoding.DELIMITED &&
          message.name.map(c => if (c >= 'A' && c <= 'Z') (c + 32).toChar else c) == name &&
          message.file == file && message.containingMessage.contains(containingMessage) =>
      message.name
    case _ => name
  }

  def isRepeated = asProto.getLabel.isLabelRepeated

  def isMapField = scalaType match {
    case ScalaType.Message(msgDesc) if isRepeated && msgDesc.asProto.getOptions.getMapEntry => true
    case _                                                                                  => false
  }

  def getOptions = asProto.getOptions

  val fullName: String = FileDescriptor.join(containingMessage.fullName, name)

  def protoType = asProto.getType

  def location = file.findLocationByPath(SourceCodePath.get(this))

  override def toString: String = fullName
}

object FieldDescriptor {
  private[descriptors] def buildFieldDescriptor(
      field: FieldDescriptorProto,
      index: Int,
      m: Descriptor
  ): FieldDescriptor = {
    def typeError =
      new DescriptorValidationException(
        m,
        s"Invalid type ${field.getTypeName} for field ${field.getName}"
      )
    val scalaType = if (field.typeName.isDefined) {
      FileDescriptor.find(m.file, m, field.getTypeName) match {
        case Some(e: EnumDescriptor) =>
          if (field.`type`.isEmpty || field.getType.isTypeEnum) ScalaType.Enum(e)
          else throw typeError
        case Some(d: Descriptor) =>
          if (field.`type`.isEmpty || field.getType.isTypeMessage || field.getType.isTypeGroup)
            ScalaType.Message(d)
          else throw typeError
        case _ =>
          throw new DescriptorValidationException(
            m,
            s"Could not find type ${field.getTypeName} for field ${field.getName}"
          )
      }
    } else
      field.getType match {
        case FieldDescriptorProto.Type.TYPE_BOOL     => ScalaType.Boolean
        case FieldDescriptorProto.Type.TYPE_BYTES    => ScalaType.ByteString
        case FieldDescriptorProto.Type.TYPE_DOUBLE   => ScalaType.Double
        case FieldDescriptorProto.Type.TYPE_FIXED32  => ScalaType.Int
        case FieldDescriptorProto.Type.TYPE_FIXED64  => ScalaType.Long
        case FieldDescriptorProto.Type.TYPE_FLOAT    => ScalaType.Float
        case FieldDescriptorProto.Type.TYPE_INT32    => ScalaType.Int
        case FieldDescriptorProto.Type.TYPE_INT64    => ScalaType.Long
        case FieldDescriptorProto.Type.TYPE_SFIXED32 => ScalaType.Int
        case FieldDescriptorProto.Type.TYPE_SFIXED64 => ScalaType.Long
        case FieldDescriptorProto.Type.TYPE_SINT32   => ScalaType.Int
        case FieldDescriptorProto.Type.TYPE_SINT64   => ScalaType.Long
        case FieldDescriptorProto.Type.TYPE_STRING   => ScalaType.String
        case FieldDescriptorProto.Type.TYPE_UINT32   => ScalaType.Int
        case FieldDescriptorProto.Type.TYPE_UINT64   => ScalaType.Long
        case FieldDescriptorProto.Type.TYPE_ENUM | FieldDescriptorProto.Type.TYPE_MESSAGE |
            FieldDescriptorProto.Type.TYPE_GROUP =>
          throw new DescriptorValidationException(
            m,
            s"Missing type_name for field ${field.getName}"
          )
        case FieldDescriptorProto.Type.Unrecognized(x) =>
          throw new DescriptorValidationException(
            m,
            s"Unrecognized type for field ${field.getName}: $x"
          )
      }
    new FieldDescriptor(m, scalaType, index, m.file, field)
  }
}

class OneofDescriptor private[descriptors] (
    val fullName: String,
    val containingMessage: Descriptor,
    val fields: Vector[FieldDescriptor],
    val asProto: OneofDescriptorProto
) extends BaseDescriptor {
  def name: String = asProto.getName

  def getOptions = asProto.getOptions
}

class FileDescriptor private[descriptors] (
    val asProto: FileDescriptorProto,
    dependencies: Seq[FileDescriptor]
) extends BaseDescriptor {
  val services: Vector[ServiceDescriptor] = asProto.service.zipWithIndex.map { case (d, index) =>
    new ServiceDescriptor(FileDescriptor.join(asProto.getPackage, d.getName), index, d, this)
  }.toVector

  val messages: Vector[Descriptor] = asProto.messageType.zipWithIndex.map { case (d, index) =>
    new Descriptor(FileDescriptor.join(asProto.getPackage, d.getName), index, d, None, this)
  }.toVector

  val enums: Vector[EnumDescriptor] = asProto.enumType.zipWithIndex.map { case (d, index) =>
    new EnumDescriptor(FileDescriptor.join(asProto.getPackage, d.getName), index, d, None, this)
  }.toVector

  private val descriptorsByName: Map[String, BaseDescriptor] = {
    def getAllDescriptors(m: Descriptor): Vector[(String, BaseDescriptor)] =
      m.nestedMessages.flatMap(getAllDescriptors) ++
        m.enums.flatMap(getAllEnumDescriptors) :+ ((m.fullName, m))

    def getAllEnumDescriptors(m: EnumDescriptor): Vector[(String, BaseDescriptor)] =
      m.values.map(v => (v.fullName, v)) :+ ((m.fullName, m))

    val allDescs = FileDescriptor.nameChain(asProto.getPackage).map { f =>
      (f, new PackageDescriptor(f))
    } ++
      messages.flatMap(getAllDescriptors) ++
      enums.flatMap(getAllEnumDescriptors)

    val result = allDescs.toMap
    val keySet = result.keySet
    if (allDescs.size != result.size) {
      throw new DescriptorValidationException(
        this,
        s"Duplicate names found: " +
          (allDescs.map(_._1) diff keySet.toSeq).mkString(", ")
      )
    }
    for {
      dep          <- dependencies
      (name, desc) <- dep.descriptorsByName if (keySet.contains(name))
    } {
      desc match {
        case _: PackageDescriptor if result(name).isInstanceOf[PackageDescriptor] =>
        // It's fine if both files has the same package descriptor.
        case _ =>
          throw new DescriptorValidationException(
            this,
            s"Name already defined in '${dep.asProto.getName}': ${name}"
          )
      }
    }
    result
  }

  // Force fields and one-ofs lazy vals to evaluate.
  descriptorsByName.values.foreach {
    case c: Descriptor =>
      c.fields
      c.oneofs
    case _ =>
  }

  private[descriptors] val fieldDescriptorsByName: Map[(Descriptor, String), FieldDescriptor] =
    descriptorsByName.flatMap {
      case (_, d: Descriptor) => d.fields.map(fd => (d, fd.name) -> fd)
      case _                  => Nil
    }

  def getOptions = asProto.getOptions

  def fullName: String = asProto.getName

  def packageName: String = asProto.getPackage

  private[scalapb] def findSymbol(name: String): Option[BaseDescriptor] = {
    descriptorsByName.get(name).orElse {
      dependencies.view.flatMap(_.findSymbol(name)).headOption
    }
  }

  def findLocationByPath(path: Seq[Int]): Option[SourceCodeInfo.Location] = {
    asProto.getSourceCodeInfo.location.find(_.path == path)
  }

  def isEdition: Boolean = asProto.getSyntax == "editions"

  /** Core defaults are selected by edition before lexical feature overrides are applied.
    * Source-retained features reflect defaults when protoc has stripped their overrides.
    */
  lazy val resolvedFeatures: FeatureSet = {
    val defaults =
      if (isEdition)
        DescriptorFeatures.editionDefaults.getOrElse(
          asProto.getEdition,
          throw new DescriptorValidationException(
            this,
            s"Unsupported edition: ${asProto.getEdition}"
          )
        )
      else DescriptorFeatures.defaults(isProto3, false)
    DescriptorFeatures.merge(defaults, getOptions.getFeatures)
  }

  def isProto3: Boolean = (asProto.getSyntax == "proto3")
}

object FileDescriptor {
  def buildFrom(proto: FileDescriptorProto, dependencies: Seq[FileDescriptor]): FileDescriptor = {
    val file = new FileDescriptor(proto, dependencies)
    // Reject unsupported editions even for files containing no message fields.
    if (file.isEdition) { val _ = file.resolvedFeatures }
    file
  }

  private[scalapb] def join(a: String, b: String) = if (a.isEmpty) b else (a + "." + b)

  private[scalapb] def parentOf(context: String) = {
    require(context.nonEmpty)
    val dotIndex = context.lastIndexOf(".")
    if (dotIndex == -1) "" else context.substring(0, dotIndex)
  }

  @tailrec
  private[scalapb] def nameChain(fullName: String, acc: List[String] = Nil): List[String] = {
    require(!fullName.startsWith(".") && !fullName.endsWith("."))
    if (fullName.isEmpty) fullName :: acc
    else nameChain(parentOf(fullName), fullName :: acc)
  }

  /** Looks up a name in the given file and its dependencies relative to the given context.
    *
    * If name starts with a dot (.) then name is considered to be a full name (and context is
    * ignored) Otherwise, name is looked inside the given context and then on each enclosing
    * namespace.
    */
  private[descriptors] def find(
      file: FileDescriptor,
      context: BaseDescriptor,
      name: String
  ): Option[BaseDescriptor] = {
    def findFirstParent(context: String, name: String): Option[BaseDescriptor] = {
      file.findSymbol(join(context, name)).orElse {
        if (context.nonEmpty) findFirstParent(parentOf(context), name) else None
      }
    }

    if (name.startsWith(".")) {
      file.findSymbol(name.substring(1))
    } else {
      val dotIndex           = name.indexOf('.')
      val (baseName, suffix) =
        if (dotIndex == -1) (name, "") else (name.substring(0, dotIndex), name.substring(dotIndex))
      findFirstParent(context.fullName, baseName).flatMap { gd =>
        file.findSymbol(gd.fullName + suffix)
      }
    }
  }
}

/** Defaults for the core features interpreted by Scala descriptors. */
private[descriptors] object DescriptorFeatures {
  def defaults(proto3: Boolean, edition: Boolean): FeatureSet = FeatureSet(
    fieldPresence = Some(if (proto3) FieldPresence.IMPLICIT else FieldPresence.EXPLICIT),
    enumType = Some(if (proto3 || edition) EnumType.OPEN else EnumType.CLOSED),
    repeatedFieldEncoding = Some(
      if (proto3 || edition) RepeatedFieldEncoding.PACKED
      else RepeatedFieldEncoding.EXPANDED
    ),
    utf8Validation = Some(
      if (proto3 || edition) Utf8Validation.VERIFY else Utf8Validation.NONE
    ),
    messageEncoding = Some(MessageEncoding.LENGTH_PREFIXED),
    jsonFormat = Some(
      if (proto3 || edition) JsonFormat.ALLOW
      else JsonFormat.LEGACY_BEST_EFFORT
    ),
    enforceNamingStyle = Some(EnforceNamingStyle.STYLE_LEGACY),
    defaultSymbolVisibility = Some(VisibilityFeature.DefaultSymbolVisibility.EXPORT_ALL),
    enforceProtoLimits = Some(ProtoLimitsFeature.EnforceProtoLimits.LEGACY_NO_EXPLICIT_LIMITS)
  )

  // Explicit entries prevent future or experimental editions inheriting old defaults silently.
  val editionDefaults: Map[Edition, FeatureSet] = Map(
    Edition.EDITION_2023 -> defaults(false, true).copy(
      enforceNamingStyle = Some(EnforceNamingStyle.STYLE_LEGACY),
      defaultSymbolVisibility = Some(VisibilityFeature.DefaultSymbolVisibility.EXPORT_ALL)
    ),
    Edition.EDITION_2024 -> defaults(false, true).copy(
      enforceNamingStyle = Some(EnforceNamingStyle.STYLE2024),
      defaultSymbolVisibility = Some(VisibilityFeature.DefaultSymbolVisibility.EXPORT_TOP_LEVEL)
    ),
    Edition.EDITION_2026 -> defaults(false, true).copy(
      enforceNamingStyle = Some(EnforceNamingStyle.STYLE2026),
      defaultSymbolVisibility = Some(VisibilityFeature.DefaultSymbolVisibility.STRICT),
      enforceProtoLimits = Some(ProtoLimitsFeature.EnforceProtoLimits.PROTO_LIMITS2026)
    )
  )

  // Protobuf merging preserves inherited fields, explicit overrides and unknown extensions.
  def merge(parent: FeatureSet, local: FeatureSet): FeatureSet =
    FeatureSet.parseFrom(parent.toByteArray ++ local.toByteArray)
}
