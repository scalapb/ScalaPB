package scalapb

/** Used by generated Java conversions to preserve every unknown wire type, including groups. */
object JavaUnknownFields {
  def fromJava(fields: com.google.protobuf.UnknownFieldSet): UnknownFieldSet =
    if (fields.asMap().isEmpty) UnknownFieldSet.empty
    else UnknownFieldSet.readGroup(fields.toByteString.newCodedInput(), 0)

  def toJava(fields: UnknownFieldSet): com.google.protobuf.UnknownFieldSet =
    if (fields.asMap.isEmpty) com.google.protobuf.UnknownFieldSet.getDefaultInstance
    else com.google.protobuf.UnknownFieldSet.parseFrom(fields.toByteString)
}
