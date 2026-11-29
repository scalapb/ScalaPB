package scalapb

import com.google.protobuf.{DynamicMessage, Message => JavaMessage, UnknownFieldSet => JavaFields}
import scalapb.internal.compat.JavaConverters._

/** Used by generated Java conversions to preserve unknown fields and registered extensions. */
object JavaUnknownFields {
  def fromJava(fields: JavaFields): UnknownFieldSet =
    if (fields.asMap().isEmpty) UnknownFieldSet.empty
    else
      UnknownFieldSet(
        fields
          .asMap()
          .asScala
          .iterator
          .map { case (number, field) =>
            number.intValue -> UnknownFieldSet.Field(
              varint = field.getVarintList.asScala.iterator.map(_.longValue).toVector,
              fixed64 = field.getFixed64List.asScala.iterator.map(_.longValue).toVector,
              fixed32 = field.getFixed32List.asScala.iterator.map(_.intValue).toVector,
              lengthDelimited = field.getLengthDelimitedList.asScala.toVector,
              group = field.getGroupList.asScala.iterator.map(fromJava).toVector
            )
          }
          .toMap
      )

  def toJava(fields: UnknownFieldSet): JavaFields = {
    if (fields.asMap.isEmpty) return JavaFields.getDefaultInstance
    val result = JavaFields.newBuilder()
    fields.asMap.foreach { case (number, field) =>
      val builder = JavaFields.Field.newBuilder()
      field.varint.foreach(builder.addVarint)
      field.fixed64.foreach(builder.addFixed64)
      field.fixed32.foreach(builder.addFixed32)
      field.lengthDelimited.foreach(builder.addLengthDelimited)
      field.group.foreach(value => builder.addGroup(toJava(value)))
      result.addField(number, builder.build())
    }
    result.build()
  }

  /** Serialize only registered extensions; declared fields and unknown fields are copied directly.
    * buildPartial allows the extension-only message to omit required declared fields.
    */
  def fromJavaMessage(message: JavaMessage): UnknownFieldSet = {
    val unknown                            = fromJava(message.getUnknownFields)
    var extensions: DynamicMessage.Builder = null
    message.getAllFields.asScala.foreach { case (field, value) =>
      if (field.isExtension) {
        if (extensions == null) extensions = DynamicMessage.newBuilder(message.getDescriptorForType)
        extensions.setField(field, value)
      }
    }
    if (extensions == null) return unknown

    val input      = extensions.buildPartial().toByteString.newCodedInput()
    val builder    = new UnknownFieldSet.Builder
    val messageSet = message.getDescriptorForType.getOptions.getMessageSetWireFormat
    var tag        = input.readTag()
    while (tag != 0) {
      if (messageSet && tag == 11) builder.parseMessageSetItem(input)
      else builder.parseField(tag, input)
      tag = input.readTag()
    }
    input.checkLastTagWas(0)
    val registered = builder.result()
    // Java writes registered extensions before unknown fields. Keep that order even when both
    // representations contain values for the same field number (e.g. closed enum extensions).
    UnknownFieldSet(unknown.asMap.foldLeft(registered.asMap) { case (result, (number, field)) =>
      result.updated(
        number,
        result.get(number).fold(field) { first =>
          UnknownFieldSet.Field(
            varint = first.varint ++ field.varint,
            fixed64 = first.fixed64 ++ field.fixed64,
            fixed32 = first.fixed32 ++ field.fixed32,
            lengthDelimited = first.lengthDelimited ++ field.lengthDelimited,
            group = first.group ++ field.group
          )
        }
      )
    })
  }
}
