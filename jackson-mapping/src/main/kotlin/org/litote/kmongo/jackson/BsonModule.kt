/*
 * Copyright (C) 2016/2026 Litote
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.litote.kmongo.jackson

import tools.jackson.core.Base64Variants
import tools.jackson.core.JsonGenerator
import tools.jackson.core.JsonParser
import tools.jackson.core.JsonToken
import tools.jackson.core.JsonToken.VALUE_NUMBER_FLOAT
import tools.jackson.core.JsonToken.VALUE_STRING
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.JavaType
import tools.jackson.databind.ValueDeserializer
import tools.jackson.databind.ValueSerializer
import tools.jackson.databind.SerializationContext
import tools.jackson.databind.deser.DeserializationProblemHandler.NOT_HANDLED
import tools.jackson.databind.deser.jdk.UUIDDeserializer
import tools.jackson.databind.jsonFormatVisitors.JsonFormatVisitorWrapper
import tools.jackson.databind.module.SimpleModule
import tools.jackson.databind.node.BinaryNode
import tools.jackson.databind.node.POJONode
import tools.jackson.databind.node.StringNode
import tools.jackson.databind.node.ValueNode
import tools.jackson.databind.ser.jdk.UUIDSerializer
import de.undercouch.bson4jackson.BsonConstants
import de.undercouch.bson4jackson.BsonGenerator
import de.undercouch.bson4jackson.BsonParser
import de.undercouch.bson4jackson.types.Decimal128
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinLocalDateTime
import kotlinx.datetime.toKotlinLocalTime
import org.bson.BsonBinarySubType
import org.bson.BsonTimestamp
import org.bson.UuidRepresentation
import org.bson.internal.UuidHelper
import org.bson.types.Decimal128 as DriverDecimal128
import org.bson.types.Binary
import org.bson.types.MaxKey
import org.bson.types.MinKey
import org.bson.types.ObjectId
import org.litote.kmongo.Id
import org.litote.kmongo.id.IdTransformer
import org.litote.kmongo.id.StringId
import org.litote.kmongo.id.WrappedObjectId
import org.litote.kmongo.id.jackson.IdKeyDeserializer
import org.litote.kmongo.id.jackson.IdKeySerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.BinaryExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.BsonTimestampExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.CalendarExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.DateExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.InstantExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.LocalDateExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.LocalDateTimeExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.LocalTimeExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.DriverDecimal128ExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.MaxKeyExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.MinKeyExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.ObjectIdExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.OffsetDateTimeExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.OffsetTimeExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.ZonedDateTimeExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.KTXInstantExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.KTXLocalDateExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.KTXLocalDateTimeExtendedJsonSerializer
import org.litote.kmongo.jackson.ExtendedJsonModule.KTXLocalTimeExtendedJsonSerializer
import org.litote.kmongo.jackson.KMongoBsonFactory.Companion.createFromLegacyFormat
import org.litote.kmongo.jackson.KMongoBsonFactory.KMongoBsonGenerator
import org.litote.kmongo.projection
import org.litote.kmongo.util.KotlinxDatetimeLoader
import java.math.BigDecimal
import java.nio.ByteBuffer
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.OffsetTime
import java.time.ZoneId
import java.time.ZoneOffset.UTC
import java.time.ZonedDateTime
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import java.util.UUID
import kotlin.reflect.KClass
import kotlin.reflect.KProperty
import kotlinx.datetime.Instant as KTXInstant
import kotlinx.datetime.LocalDate as KTXLocalDate
import kotlinx.datetime.LocalDateTime as KTXLocalDateTime
import kotlinx.datetime.LocalTime as KTXLocalTime

internal class BsonModule(uuidRepresentation: UuidRepresentation? = null) : SimpleModule() {

    /** A 12 bytes ObjectId, read as three integers: maps them to the bson4jackson ObjectId fields. */
    class KMongoObjectId(val time: Int, val machine: Int, val inc: Int) :
        de.undercouch.bson4jackson.types.ObjectId(
            time,
            inc and 0xFFFFFF,
            machine ushr 8,
            (((machine and 0xFF) shl 8) or (inc ushr 24)).toShort()
        ) {

        override fun toString(): String {
            return createFromLegacyFormat(time, machine, inc).toString()
        }
    }

    private object BsonObjectIdDeserializer : ValueDeserializer<de.undercouch.bson4jackson.types.ObjectId>() {
        override fun deserialize(
            jp: JsonParser,
            ctxt: DeserializationContext
        ): de.undercouch.bson4jackson.types.ObjectId {
            return if (jp is BsonParser) {
                if (jp.currentToken() != JsonToken.VALUE_EMBEDDED_OBJECT || jp.currentBsonType != BsonConstants.TYPE_OBJECTID) {
                    throw ctxt.instantiationException(de.undercouch.bson4jackson.types.ObjectId::class.java, "not object id")
                }
                when (val id = jp.embeddedObject) {
                    is de.undercouch.bson4jackson.types.ObjectId -> id
                    // the KMongo parser converts the ids to the driver type
                    else -> ByteBuffer.wrap((id as ObjectId).toByteArray()).let { KMongoObjectId(it.int, it.int, it.int) }
                }
            } else {
                val tree = ctxt.readTree(jp)
                val time = (tree.get("\$time") as ValueNode).asInt()
                val machine = (tree.get("\$machine") as ValueNode).asInt()
                val inc = (tree.get("\$inc") as ValueNode).asInt()
                KMongoObjectId(time, machine, inc)
            }
        }
    }

    private object ObjectIdBsonSerializer : ValueSerializer<ObjectId>() {

        override fun serialize(objectId: ObjectId, gen: JsonGenerator, serializerProvider: SerializationContext) {
            if (gen is KMongoBsonGenerator) {
                gen.writeObjectId(objectId)
            } else {
                ObjectIdExtendedJsonSerializer.serialize(objectId, gen, serializerProvider)
            }
        }
    }

    private object ObjectIdBsonDeserializer : ValueDeserializer<ObjectId>() {

        override fun deserialize(p: JsonParser, ctxt: DeserializationContext): ObjectId {
            return if (p is BsonParser) {
                p.embeddedObject as ObjectId
            } else {
                val tree = ctxt.readTree(p)
                if (tree is POJONode) {
                    tree.pojo as ObjectId
                } else {
                    ObjectId(tree.get("\$oid").stringValue())
                }
            }
        }
    }

    private object BsonTimestampBsonSerializer : ValueSerializer<BsonTimestamp>() {

        override fun serialize(obj: BsonTimestamp, gen: JsonGenerator, serializerProvider: SerializationContext) {
            if (gen is KMongoBsonGenerator) {
                gen.writeBsonTimestamp(obj)
            } else {
                BsonTimestampExtendedJsonSerializer.serialize(obj, gen, serializerProvider)
            }
        }
    }

    private object BsonTimestampBsonDeserializer : ValueDeserializer<BsonTimestamp>() {

        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): BsonTimestamp {
            val tree = ctxt.readTree(jp)
            return when {
                tree.isObject -> {
                    val timestamp = tree.get("\$timestamp")
                    val time = (timestamp.get("t") as ValueNode).asInt()
                    val inc = (timestamp.get("i") as ValueNode).asInt()
                    BsonTimestamp(time, inc)
                }
                tree is POJONode -> tree.pojo as BsonTimestamp
                else -> ctxt.handleUnexpectedToken(BsonTimestamp::class.java, jp) as BsonTimestamp
            }
        }
    }

    private object BinaryBsonSerializer : ValueSerializer<Binary>() {

        override fun serialize(obj: Binary, gen: JsonGenerator, serializerProvider: SerializationContext) {
            if (gen is KMongoBsonGenerator) {
                gen.writeBinary(obj)
            } else {
                BinaryExtendedJsonSerializer.serialize(obj, gen, serializerProvider)
            }
        }
    }

    private object BinaryBsonDeserializer : ValueDeserializer<Binary>() {

        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): Binary {
            val tree = ctxt.readTree(jp)
            return when {
                tree.isObject -> {
                    val binary = Base64Variants.MIME_NO_LINEFEEDS.decode((tree.get("\$binary") as ValueNode).asString())
                    val type = Integer.valueOf((tree.get("\$type") as ValueNode).asString().lowercase(), 16).toByte()
                    Binary(type, binary)
                }
                tree is POJONode -> tree.pojo as Binary
                tree is BinaryNode -> Binary(tree.binaryValue())
                else -> ctxt.handleUnexpectedToken(Binary::class.java, jp) as Binary
            }
        }
    }

    private object MaxKeyBsonSerializer : ValueSerializer<MaxKey>() {

        override fun serialize(obj: MaxKey, jsonGenerator: JsonGenerator, serializerProvider: SerializationContext) {
            if (jsonGenerator is KMongoBsonGenerator) {
                jsonGenerator.writeMaxKey()
            } else {
                MaxKeyExtendedJsonSerializer.serialize(obj, jsonGenerator, serializerProvider)
            }
        }
    }

    private object MaxKeyBsonDeserializer : ValueDeserializer<MaxKey>() {

        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): MaxKey {
            val tree = ctxt.readTree(jp)
            return when {
                tree.isObject -> {
                    val value = (tree.get("\$maxKey") as ValueNode).asInt()
                    if (value == 1) MaxKey() else ctxt.handleUnexpectedToken(MaxKey::class.java, jp) as MaxKey
                }
                tree is POJONode -> tree.pojo as MaxKey
                tree is StringNode -> MaxKey()
                else -> ctxt.handleUnexpectedToken(MaxKey::class.java, jp) as MaxKey
            }
        }
    }

    private object MinKeyBsonSerializer : ValueSerializer<MinKey>() {

        override fun serialize(obj: MinKey, jsonGenerator: JsonGenerator, serializerProvider: SerializationContext) {
            if (jsonGenerator is KMongoBsonGenerator) {
                jsonGenerator.writeMinKey()
            } else {
                MinKeyExtendedJsonSerializer.serialize(obj, jsonGenerator, serializerProvider)
            }
        }
    }

    private object MinKeyBsonDeserializer : ValueDeserializer<MinKey>() {

        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): MinKey {
            val tree = ctxt.readTree(jp)
            return when {
                tree.isObject -> {
                    val value = (tree.get("\$minKey") as ValueNode).asInt()
                    if (value == 1) MinKey() else ctxt.handleUnexpectedToken(MinKey::class.java, jp) as MinKey
                }
                tree is POJONode -> tree.pojo as MinKey
                tree is StringNode -> MinKey()
                else -> ctxt.handleUnexpectedToken(MinKey::class.java, jp) as MinKey
            }
        }
    }

    private abstract class TemporalBsonSerializer<T> : ValueSerializer<T>() {

        override fun serialize(value: T, gen: JsonGenerator, serializerProvider: SerializationContext) {
            if (gen is KMongoBsonGenerator) {
                gen.writeDateTime(date(value))
            } else {
                DateExtendedJsonSerializer.serialize(date(value), gen, serializerProvider)
            }
        }

        fun date(temporal: T): Date = Date(epochMillis(temporal))

        abstract fun epochMillis(temporal: T): Long
    }

    private object CalendarBsonSerializer : TemporalBsonSerializer<Calendar>() {
        override fun epochMillis(temporal: Calendar): Long = CalendarExtendedJsonSerializer.epochMillis(temporal)
    }

    private object ZonedDateTimeBsonSerializer : TemporalBsonSerializer<ZonedDateTime>() {

        override fun epochMillis(temporal: ZonedDateTime): Long =
            ZonedDateTimeExtendedJsonSerializer.epochMillis(temporal)
    }

    private object OffsetDateTimeBsonSerializer : TemporalBsonSerializer<OffsetDateTime>() {

        override fun epochMillis(temporal: OffsetDateTime): Long =
            OffsetDateTimeExtendedJsonSerializer.epochMillis(temporal)
    }

    private object LocalDateBsonSerializer : TemporalBsonSerializer<LocalDate>() {

        override fun epochMillis(temporal: LocalDate): Long = LocalDateExtendedJsonSerializer.epochMillis(temporal)
    }

    private object LocalTimeBsonSerializer : TemporalBsonSerializer<LocalTime>() {

        override fun epochMillis(temporal: LocalTime): Long = LocalTimeExtendedJsonSerializer.epochMillis(temporal)
    }

    private object OffsetTimeBsonSerializer : TemporalBsonSerializer<OffsetTime>() {

        override fun epochMillis(temporal: OffsetTime): Long = OffsetTimeExtendedJsonSerializer.epochMillis(temporal)
    }

    private object InstantBsonSerializer : TemporalBsonSerializer<Instant>() {

        override fun epochMillis(temporal: Instant): Long = InstantExtendedJsonSerializer.epochMillis(temporal)
    }

    private object KotlinInstantBsonSerializer : TemporalBsonSerializer<kotlin.time.Instant>() {

        override fun epochMillis(temporal: kotlin.time.Instant): Long =
            ExtendedJsonModule.KotlinInstantExtendedJsonSerializer.epochMillis(temporal)
    }

    private object LocalDateTimeBsonSerializer : TemporalBsonSerializer<LocalDateTime>() {

        override fun epochMillis(temporal: LocalDateTime): Long =
            LocalDateTimeExtendedJsonSerializer.epochMillis(temporal)
    }

    @Suppress("DEPRECATION_ERROR") // kotlinx.datetime.Instant is still supported
    private object KTXInstantBsonSerializer : TemporalBsonSerializer<KTXInstant>() {
        override fun epochMillis(temporal: KTXInstant): Long =
            KTXInstantExtendedJsonSerializer.epochMillis(temporal)
    }

    private object KTXLocalDateBsonSerializer : TemporalBsonSerializer<KTXLocalDate>() {
        override fun epochMillis(temporal: KTXLocalDate): Long =
            KTXLocalDateExtendedJsonSerializer.epochMillis(temporal)
    }

    private object KTXLocalDateTimeBsonSerializer : TemporalBsonSerializer<KTXLocalDateTime>() {
        override fun epochMillis(temporal: KTXLocalDateTime): Long =
            KTXLocalDateTimeExtendedJsonSerializer.epochMillis(temporal)
    }

    private object KTXLocalTimeBsonSerializer : TemporalBsonSerializer<KTXLocalTime>() {
        override fun epochMillis(temporal: KTXLocalTime): Long =
            KTXLocalTimeExtendedJsonSerializer.epochMillis(temporal)
    }

    private abstract class TemporalBsonDeserializer<T> : ValueDeserializer<T>() {

        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): T {
            return toObject(jp.embeddedObject.run {
                //sometimes the date is a timestamp ( see https://github.com/Litote/kmongo/issues/35 )
                if (this == null) {
                    Date(jp.longValue)
                } else {
                    this as Date
                }
            })
        }

        abstract fun toObject(date: Date): T
    }

    private object CalendarBsonDeserializer : TemporalBsonDeserializer<Calendar>() {

        override fun toObject(date: Date): Calendar =
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                time = date
            }
    }

    private object ZonedDateTimeBsonDeserializer : TemporalBsonDeserializer<ZonedDateTime>() {

        override fun toObject(date: Date): ZonedDateTime = ZonedDateTime.ofInstant(date.toInstant(), UTC)
    }

    private object OffsetDateTimeBsonDeserializer : TemporalBsonDeserializer<OffsetDateTime>() {

        override fun toObject(date: Date): OffsetDateTime = OffsetDateTime.ofInstant(date.toInstant(), UTC)
    }

    private object LocalDateTimeBsonDeserializer : TemporalBsonDeserializer<LocalDateTime>() {

        override fun toObject(date: Date): LocalDateTime = LocalDateTime.ofInstant(date.toInstant(), UTC)
    }

    private object LocalDateBsonDeserializer : TemporalBsonDeserializer<LocalDate>() {

        override fun toObject(date: Date): LocalDate = LocalDateTimeBsonDeserializer.toObject(date).toLocalDate()
    }

    private object LocalTimeBsonDeserializer : TemporalBsonDeserializer<LocalTime>() {

        override fun toObject(date: Date): LocalTime = LocalDateTimeBsonDeserializer.toObject(date).toLocalTime()
    }

    private object OffsetTimeBsonDeserializer : TemporalBsonDeserializer<OffsetTime>() {

        override fun toObject(date: Date): OffsetTime = OffsetDateTimeBsonDeserializer.toObject(date).toOffsetTime()
    }

    private object InstantBsonDeserializer : TemporalBsonDeserializer<Instant>() {

        override fun toObject(date: Date): Instant = date.toInstant()
    }

    private object KotlinInstantBsonDeserializer : TemporalBsonDeserializer<kotlin.time.Instant>() {

        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): kotlin.time.Instant =
            if (jp.currentToken() == JsonToken.START_OBJECT) {
                // the previous versions stored the properties of the class
                val tree = ctxt.readTree(jp)
                kotlin.time.Instant.fromEpochSeconds(
                    tree.required("epochSeconds").asLong(),
                    tree.required("nanosecondsOfSecond").asInt()
                )
            } else {
                super.deserialize(jp, ctxt)
            }

        override fun toObject(date: Date): kotlin.time.Instant = kotlin.time.Instant.fromEpochMilliseconds(date.time)
    }

    @Suppress("DEPRECATION_ERROR") // kotlinx.datetime.Instant is still supported
    private object KTXInstantBsonDeserializer : TemporalBsonDeserializer<KTXInstant>() {

        override fun toObject(date: Date): KTXInstant = KTXInstant.fromEpochMilliseconds(date.toInstant().toEpochMilli())
    }

    // kotlinx-datetime is provided by the user: only its java.time converters are the same in all its versions
    private object KTXLocalDateBsonDeserializer : TemporalBsonDeserializer<KTXLocalDate>() {

        override fun toObject(date: Date): KTXLocalDate = LocalDateBsonDeserializer.toObject(date).toKotlinLocalDate()
    }

    private object KTXLocalDateTimeBsonDeserializer : TemporalBsonDeserializer<KTXLocalDateTime>() {

        override fun toObject(date: Date): KTXLocalDateTime = LocalDateTimeBsonDeserializer.toObject(date).toKotlinLocalDateTime()
    }

    private object KTXLocalTimeBsonDeserializer : TemporalBsonDeserializer<KTXLocalTime>() {

        override fun toObject(date: Date): KTXLocalTime = LocalTimeBsonDeserializer.toObject(date).toKotlinLocalTime()
    }

    private object IdBsonSerializer : ValueSerializer<Id<*>>() {

        override fun serialize(id: Id<*>, generator: JsonGenerator, provider: SerializationContext) {
            IdTransformer.unwrapId(id).also {
                when (it) {
                    is String -> generator.writeString(it)
                    is ObjectId -> ObjectIdBsonSerializer.serialize(it, generator, provider)
                    else -> error("unsupported id type $id")
                }
            }
        }
    }

    private object IdBsonDeserializer : AbstractIdBsonDeserializer<Id<*>>(Id::class)

    private object StringIdBsonDeserializer : AbstractIdBsonDeserializer<StringId<*>>(String::class)

    private object WrappedObjectIdBsonDeserializer : AbstractIdBsonDeserializer<WrappedObjectId<*>>(Id::class)

    private abstract class AbstractIdBsonDeserializer<T : Id<*>>(val targetClass: KClass<out Any>) : ValueDeserializer<T>() {

        @Suppress("UNCHECKED_CAST")
        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): T {
            return if (jp.currentToken() == VALUE_STRING) {
                IdTransformer.wrapId(jp.valueAsString) as T
            } else {
                (jp.embeddedObject?.let { IdTransformer.wrapId(it) }
                    ?: StringDeserializationProblemHandler.handleUnexpectedToken(
                        ctxt,
                        ctxt.constructType(targetClass.java),
                        jp.currentToken(),
                        jp,
                        ""
                    )
                        .let {
                            if (it == NOT_HANDLED) {
                                error("not valid object found when trying to deserialize Id")
                            } else {
                                it
                            }
                        }
                        )
                        as T
            }
        }
    }

    private object BigDecimalBsonSerializer : ValueSerializer<BigDecimal>() {

        override fun serialize(decimal: BigDecimal, generator: JsonGenerator, provider: SerializationContext) {
            generator.writeNumber(decimal)
        }
    }

    private object BigDecimalBsonDeserializer : ValueDeserializer<BigDecimal>() {
        
        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): BigDecimal {
            return if (jp.currentToken() == VALUE_NUMBER_FLOAT) {
                jp.doubleValue.toBigDecimal()
            } else {
                when (val v = jp.embeddedObject) {
                    is Int -> v.toBigDecimal()
                    is Long -> v.toBigDecimal()
                    is Float -> v.toBigDecimal()
                    is Double -> v.toBigDecimal()
                    is Decimal128 -> v.bigDecimalValue()
                    is String -> v.toBigDecimal()
                    else -> throw ClassCastException(
                        v.javaClass.name + " cannot be cast to " + BigDecimal::class.java.name + ": " + v
                    )
                }
            }
        }
    }

    private object Decimal128BsonSerializer : ValueSerializer<Decimal128>() {

        override fun serialize(decimal: Decimal128, generator: JsonGenerator, provider: SerializationContext) {
            BigDecimalBsonSerializer.serialize(decimal.bigDecimalValue(), generator, provider)
        }
    }

    private object Decimal128BsonDeserializer : ValueDeserializer<Decimal128>() {

        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): Decimal128 {
            return Decimal128(BigDecimalBsonDeserializer.deserialize(jp, ctxt))
        }
    }

    private object DriverDecimal128BsonSerializer : ValueSerializer<DriverDecimal128>() {

        override fun serialize(decimal: DriverDecimal128, generator: JsonGenerator, provider: SerializationContext) {
            if (generator is KMongoBsonGenerator) {
                generator.writeDecimal128(decimal)
            } else {
                DriverDecimal128ExtendedJsonSerializer.serialize(decimal, generator, provider)
            }
        }
    }

    private object DriverDecimal128BsonDeserializer : ValueDeserializer<DriverDecimal128>() {

        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): DriverDecimal128 {
            val embedded = if (jp.currentToken() == JsonToken.VALUE_EMBEDDED_OBJECT) jp.embeddedObject else null
            return if (embedded is Decimal128) {
                // keeps the exact value: NaN, the infinities and -0 have no BigDecimal representation
                DriverDecimal128.fromIEEE754BIDEncoding(embedded.high, embedded.low)
            } else {
                DriverDecimal128(BigDecimalBsonDeserializer.deserialize(jp, ctxt))
            }
        }
    }

    private object KPropertySerializer : ValueSerializer<KProperty<*>>() {

        override fun serialize(property: KProperty<*>, generator: JsonGenerator, provider: SerializationContext) {
            generator.writeString(property.projection)
        }

        override fun acceptJsonFormatVisitor(visitor: JsonFormatVisitorWrapper, type: JavaType) {
            visitor.expectStringFormat(type)
        }
    }

    private object ZoneIdBsonSerializer : ValueSerializer<ZoneId>() {
        override fun serialize(obj: ZoneId, gen: JsonGenerator, serializerProvider: SerializationContext) {
            gen.writeString(obj.toString())
        }
    }

    private object ZoneIdBsonDeserializer : ValueDeserializer<ZoneId>() {
        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): ZoneId {
            return ZoneId.of(jp.valueAsString)
        }
    }

    private object BsonDateDeserializer : ValueDeserializer<Date>() {

        override fun deserialize(jp: JsonParser, ctxt: DeserializationContext): Date {
            return if (jp is BsonParser) {
                if (jp.currentToken() != JsonToken.VALUE_EMBEDDED_OBJECT || jp.currentBsonType != BsonConstants.TYPE_DATETIME) {
                    throw ctxt.handleUnexpectedToken(Date::class.java, jp) as Throwable
                }
                jp.embeddedObject as Date
            } else {
                jp.embeddedObject?.let { it as Date } ?: Date(jp.longValue)
            }
        }
    }

    class UuidSerializer(private val uuidRepresentation: UuidRepresentation) : ValueSerializer<UUID>() {
        private val binaryType =
            if (uuidRepresentation == UuidRepresentation.STANDARD) BsonBinarySubType.UUID_STANDARD.value else BsonBinarySubType.UUID_LEGACY.value

        override fun serialize(value: UUID, gen: JsonGenerator, serializers: SerializationContext) {
            if (gen is BsonGenerator)
                gen.writeBinary(null, binaryType, UuidHelper.encodeUuidToBinary(value, uuidRepresentation), 0, 16)
            else
                UUIDSerializer().serialize(value, gen, serializers)
        }
    }

    class UuidDeserializer(private val uuidRepresentation: UuidRepresentation) : ValueDeserializer<UUID>() {
        private val binaryType =
            if (uuidRepresentation == UuidRepresentation.STANDARD) BsonBinarySubType.UUID_STANDARD.value else BsonBinarySubType.UUID_LEGACY.value

        override fun deserialize(p: JsonParser, ctxt: DeserializationContext): UUID {
            val bytes = p.embeddedObject as? ByteArray
            return if (p.currentToken() == JsonToken.VALUE_EMBEDDED_OBJECT && bytes != null) {
                UuidHelper.decodeBinaryToUuid(bytes, binaryType, uuidRepresentation)
            } else {
                UUIDDeserializer().deserialize(p, ctxt)
            }
        }
    }

    override fun setupModule(context: SetupContext) {
        super.setupModule(context)

        context.appendAnnotationIntrospector(KMongoAnnotationIntrospector.INTROSPECTOR)
    }

    init {
        addSerializer(ObjectId::class.java, ObjectIdBsonSerializer)
        addDeserializer(ObjectId::class.java, ObjectIdBsonDeserializer)
        addDeserializer(de.undercouch.bson4jackson.types.ObjectId::class.java, BsonObjectIdDeserializer)
        addSerializer(Binary::class.java, BinaryBsonSerializer)
        addDeserializer(Binary::class.java, BinaryBsonDeserializer)
        addSerializer(BsonTimestamp::class.java, BsonTimestampBsonSerializer)
        addDeserializer(BsonTimestamp::class.java, BsonTimestampBsonDeserializer)
        addSerializer(MaxKey::class.java, MaxKeyBsonSerializer)
        addDeserializer(MaxKey::class.java, MaxKeyBsonDeserializer)
        addSerializer(MinKey::class.java, MinKeyBsonSerializer)
        addDeserializer(MinKey::class.java, MinKeyBsonDeserializer)
        addSerializer(BigDecimal::class.java, BigDecimalBsonSerializer)
        addDeserializer(BigDecimal::class.java, BigDecimalBsonDeserializer)
        addSerializer(Decimal128::class.java, Decimal128BsonSerializer)
        addDeserializer(Decimal128::class.java, Decimal128BsonDeserializer)
        addSerializer(DriverDecimal128::class.java, DriverDecimal128BsonSerializer)
        addDeserializer(DriverDecimal128::class.java, DriverDecimal128BsonDeserializer)

        addSerializer(Id::class.java, IdBsonSerializer)
        addDeserializer(Id::class.java, IdBsonDeserializer)
        addKeySerializer(Id::class.java, IdKeySerializer())
        addKeyDeserializer(Id::class.java, IdKeyDeserializer())
        addDeserializer(StringId::class.java, StringIdBsonDeserializer)
        addKeyDeserializer(StringId::class.java, IdKeyDeserializer())
        addDeserializer(WrappedObjectId::class.java, WrappedObjectIdBsonDeserializer)
        addKeyDeserializer(WrappedObjectId::class.java, IdKeyDeserializer())

        addSerializer(Instant::class.java, InstantBsonSerializer)
        addSerializer(kotlin.time.Instant::class.java, KotlinInstantBsonSerializer)
        addSerializer(ZonedDateTime::class.java, ZonedDateTimeBsonSerializer)
        addSerializer(OffsetDateTime::class.java, OffsetDateTimeBsonSerializer)
        addSerializer(LocalDate::class.java, LocalDateBsonSerializer)
        addSerializer(LocalDateTime::class.java, LocalDateTimeBsonSerializer)
        addSerializer(LocalTime::class.java, LocalTimeBsonSerializer)
        addSerializer(OffsetTime::class.java, OffsetTimeBsonSerializer)
        addSerializer(Calendar::class.java, CalendarBsonSerializer)
        addDeserializer(Instant::class.java, InstantBsonDeserializer)
        addDeserializer(kotlin.time.Instant::class.java, KotlinInstantBsonDeserializer)
        addDeserializer(ZonedDateTime::class.java, ZonedDateTimeBsonDeserializer)
        addDeserializer(OffsetDateTime::class.java, OffsetDateTimeBsonDeserializer)
        addDeserializer(LocalDate::class.java, LocalDateBsonDeserializer)
        addDeserializer(LocalDateTime::class.java, LocalDateTimeBsonDeserializer)
        addDeserializer(LocalTime::class.java, LocalTimeBsonDeserializer)
        addDeserializer(OffsetTime::class.java, OffsetTimeBsonDeserializer)
        addDeserializer(Calendar::class.java, CalendarBsonDeserializer)
        addSerializer(ZoneId::class.java, ZoneIdBsonSerializer)
        addDeserializer(ZoneId::class.java, ZoneIdBsonDeserializer)
        addDeserializer(Date::class.java, BsonDateDeserializer)

        addSerializer(KProperty::class.java, KPropertySerializer)

        KotlinxDatetimeLoader.loadKotlinxInstant({
            @Suppress("DEPRECATION_ERROR") // kotlinx.datetime.Instant is still supported
            addSerializer(KTXInstant::class.java, KTXInstantBsonSerializer)
            @Suppress("DEPRECATION_ERROR") // kotlinx.datetime.Instant is still supported
            addDeserializer(KTXInstant::class.java, KTXInstantBsonDeserializer)
        }, {})
        KotlinxDatetimeLoader.loadKotlinxDateTime({
            addSerializer(KTXLocalDate::class.java, KTXLocalDateBsonSerializer)
            addSerializer(KTXLocalDateTime::class.java, KTXLocalDateTimeBsonSerializer)
            addSerializer(KTXLocalTime::class.java, KTXLocalTimeBsonSerializer)

            addDeserializer(KTXLocalDate::class.java, KTXLocalDateBsonDeserializer)
            addDeserializer(KTXLocalDateTime::class.java, KTXLocalDateTimeBsonDeserializer)
            addDeserializer(KTXLocalTime::class.java, KTXLocalTimeBsonDeserializer)
        }, {})

        if (uuidRepresentation != null) {
            addSerializer(UUID::class.java, UuidSerializer(uuidRepresentation))
            addDeserializer(UUID::class.java, UuidDeserializer(uuidRepresentation))
        }
    }
}
