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

import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import org.bson.BsonDateTime
import org.bson.BsonDocument
import org.junit.jupiter.api.Tag
import org.litote.kmongo.KotlinInstantTest.InstantValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/**
 * [kotlin.time.Instant] is stored as a BSON date, like the other date classes.
 */
@Tag("JacksonMappingCategory") @Tag("SerializationMappingCategory")
class KotlinInstantTest : AllCategoriesKMongoBaseTest<InstantValue>() {

    @Serializable
    data class InstantValue(
        val name: String,
        @Contextual val instant: Instant?,
        val others: List<@Contextual Instant> = emptyList()
    )

    private val second = Instant.fromEpochMilliseconds(1_600_000_001_000)
    private val later = Instant.fromEpochMilliseconds(1_600_000_001_500)

    private fun bson(name: String): BsonDocument =
        col.withDocumentClass<BsonDocument>().findOne("{name: '$name'}")!!

    @Test
    fun `an instant is stored as a BSON date`() {
        val value = InstantValue("a", later, listOf(second))
        col.insertOne(value)

        assertEquals(BsonDateTime(1_600_000_001_500), bson("a")["instant"])
        assertEquals(BsonDateTime(1_600_000_001_000), bson("a").getArray("others").single())
        assertEquals(value, col.findOne())
    }

    @Test
    fun `an instant is written as a date in JSON`() {
        val value = InstantValue("a", later)
        col.insertOne(value.json)

        assertEquals(BsonDateTime(1_600_000_001_500), bson("a")["instant"])
        assertEquals(value, col.findOne())
    }

    @Test
    fun `a null instant is supported`() {
        val value = InstantValue("a", null)
        col.insertOne(value)
        assertEquals(value, col.findOne())
    }

    @Test
    fun `instants are queried, updated and sorted as dates`() {
        col.insertOne(InstantValue("later", later))
        col.insertOne(InstantValue("second", second))

        assertEquals("second", col.findOne(InstantValue::instant eq second)?.name)
        assertEquals("later", col.findOne(InstantValue::instant gt second)?.name)
        assertEquals(listOf("second", "later"), col.find().ascendingSort(InstantValue::instant).toList().map { it.name })

        col.updateOne(InstantValue::name eq "second", setValue(InstantValue::instant, later))
        assertEquals(BsonDateTime(1_600_000_001_500), bson("second")["instant"])
    }

    @Test
    fun `the formats of the previous versions are read`() {
        val instant = Instant.fromEpochSeconds(1_600_000_001, 123_456_789)
        val previousFormat =
            if (System.getProperty("org.litote.mongo.mapping.service").contains("Jackson")) {
                "{epochSeconds: {\$numberLong: '1600000001'}, nanosecondsOfSecond: 123456789}"
            } else {
                "'2020-09-13T12:26:41.123456789Z'"
            }
        col.insertOne("{name: 'a', instant: $previousFormat, others: [$previousFormat]}")

        assertEquals(InstantValue("a", instant, listOf(instant)), col.findOne())
    }
}
