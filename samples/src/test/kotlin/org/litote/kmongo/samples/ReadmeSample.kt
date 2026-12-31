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

package org.litote.kmongo.samples

import com.mongodb.kotlin.client.coroutine.MongoCollection
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import org.junit.jupiter.api.Tag
import org.litote.kmongo.Id
import org.litote.kmongo.coroutine.KMongo
import org.litote.kmongo.coroutine.aggregate
import org.litote.kmongo.coroutine.findOne
import org.litote.kmongo.coroutine.getCollection
import org.litote.kmongo.coroutine.insertOne
import org.litote.kmongo.coroutine.toList
import org.litote.kmongo.coroutine.updateOne
import org.litote.kmongo.eq
import org.litote.kmongo.gt
import org.litote.kmongo.lt
import org.litote.kmongo.match
import org.litote.kmongo.newId
import org.litote.kmongo.sample
import org.litote.kmongo.setValue
import org.litote.kmongo.test.MongoTestServer
import kotlin.test.Test
import kotlin.test.assertEquals

@Serializable
data class Jedi(val name: String, val age: Int)

@Serializable
data class ReadmeHero(val name: String, val age: Int, @Contextual val _id: Id<ReadmeHero> = newId())

/**
 * The "Quick look" code snippet of the README, and the migration guide code snippets (coroutine flavor).
 */
@Tag("jackson") @Tag("serialization")
class ReadmeSample {

    private val client = KMongo.createClient(MongoTestServer.connectionString)
    private val database = client.getDatabase("samples")

    @Test
    fun `quick look`() = runBlocking {
        val col = database.getCollection<Jedi>()
        assertEquals("jedi", col.namespace.collectionName)
        col.drop()

        col.insertOne(Jedi("Luke Skywalker", 19))
        col.insertOne("{name:'Yoda',age:896}")

        val yoda: Jedi? = col.findOne("{name: {\$regex: 'Yo.*'}}")
        assertEquals(Jedi("Yoda", 896), yoda)

        val luke = col.aggregate<Jedi>(
            match(Jedi::age lt yoda?.age),
            sample(1)
        ).firstOrNull()
        assertEquals(Jedi("Luke Skywalker", 19), luke)
    }

    @Test
    fun `migration guide`() = runBlocking {
        val col: MongoCollection<ReadmeHero> = database.getCollection<ReadmeHero>()
        col.drop()
        col.insertOne(ReadmeHero("Batman", 40))
        assertEquals("Batman", col.findOne(ReadmeHero::name eq "Batman")?.name)
        col.updateOne(ReadmeHero::name eq "Batman", setValue(ReadmeHero::age, 41))
        assertEquals(listOf(41), col.find(ReadmeHero::age gt 30).toList().map { it.age })
        assertEquals(41, col.find(ReadmeHero::name eq "Batman").firstOrNull()?.age)
    }
}
