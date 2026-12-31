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

package org.litote.kmongo

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import org.bson.BsonDocument
import org.bson.BsonDocumentReader
import org.bson.BsonDocumentWriter
import org.bson.codecs.DecoderContext
import org.bson.codecs.EncoderContext
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Tag
import org.litote.kmongo.serialization.registerSerializer
import org.litote.kmongo.service.ClassMappingType
import org.litote.kmongo.util.KMongoUtil
import java.io.File
import java.net.URLClassLoader
import java.util.concurrent.Callable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * The regular kotlinx-datetime 0.7+ artifacts (without the "-0.6.x-compat" suffix) do not contain
 * `kotlinx.datetime.Instant`: the other classes have to be supported.
 */
@Tag("JacksonMappingCategory") @Tag("SerializationMappingCategory")
class KTXDateWithoutInstantTest {

    @Serializable
    data class LocalDates(
        @Contextual val dateTime: LocalDateTime,
        @Contextual val date: LocalDate,
        @Contextual val time: LocalTime
    )

    /** Runs in [WithoutInstantClassLoader]: the result only uses JDK classes. */
    class RoundTrip : Callable<List<String>> {

        override fun call(): List<String> {
            val value = LocalDates(LocalDateTime(2020, 9, 14, 1, 2, 3), LocalDate(1969, 12, 31), LocalTime(4, 5, 6))
            val codec = ClassMappingType.codecRegistry(KMongoUtil.defaultCodecRegistry).get(LocalDates::class.java)
            val bson = BsonDocument()
            codec.encode(BsonDocumentWriter(bson), value, EncoderContext.builder().build())
            val loaded = codec.decode(BsonDocumentReader(bson), DecoderContext.builder().build())
            return listOf(bson.toJson(), BsonDocument.parse(value.json).toJson(), loaded.toString())
        }
    }

    /** The way to keep the ISO strings, documented in the migration guide. */
    class IsoStringsRoundTrip : Callable<List<String>> {

        override fun call(): List<String> {
            registerSerializer(LocalDateTime.serializer())
            registerSerializer(LocalDate.serializer())
            registerSerializer(LocalTime.serializer())
            val filter = (LocalDates::date eq LocalDate(1969, 12, 31))
                .toBsonDocument(BsonDocument::class.java, ClassMappingType.codecRegistry(KMongoUtil.defaultCodecRegistry))
            return RoundTrip().call() + filter.toJson()
        }
    }

    private class WithoutInstantClassLoader : URLClassLoader(
        System.getProperty("java.class.path").split(File.pathSeparator).map { File(it).toURI().toURL() }.toTypedArray(),
        getPlatformClassLoader()
    ) {
        override fun findClass(name: String): Class<*> =
            if (name in hiddenClasses) throw ClassNotFoundException(name) else super.findClass(name)
    }

    private fun callWithoutInstant(callable: Class<out Callable<*>>): Any? =
        WithoutInstantClassLoader().use { classLoader ->
            assertFailsWith<ClassNotFoundException> { classLoader.loadClass("kotlinx.datetime.Instant") }

            val thread = Thread.currentThread()
            val contextClassLoader = thread.contextClassLoader
            thread.contextClassLoader = classLoader // used by the ServiceLoader
            try {
                (classLoader.loadClass(callable.name).getConstructor().newInstance() as Callable<*>).call()
            } finally {
                thread.contextClassLoader = contextClassLoader
            }
        }

    @Test
    fun `local dates are supported without the Instant class`() {
        val json = """{"dateTime": {"${'$'}date": "2020-09-14T01:02:03Z"}, """ +
            """"date": {"${'$'}date": {"${'$'}numberLong": "-86400000"}}, """ +
            """"time": {"${'$'}date": "1970-01-01T04:05:06Z"}}"""
        assertEquals<Any?>(listOf(json, json, LOADED), callWithoutInstant(RoundTrip::class.java))
    }

    @Test
    fun `local dates are stored as ISO strings with the kotlinx-datetime serializers`() {
        assumeTrue(System.getProperty("org.litote.mongo.mapping.service").contains("Serialization"))

        val json = """{"dateTime": "2020-09-14T01:02:03", "date": "1969-12-31", "time": "04:05:06"}"""
        assertEquals<Any?>(
            listOf(json, json, LOADED, """{"date": "1969-12-31"}"""),
            callWithoutInstant(IsoStringsRoundTrip::class.java)
        )
    }

    private companion object {
        const val LOADED = "LocalDates(dateTime=2020-09-14T01:02:03, date=1969-12-31, time=04:05:06)"
        val hiddenClasses = setOf("kotlinx.datetime.Instant", "kotlinx.datetime.Clock")
    }
}
