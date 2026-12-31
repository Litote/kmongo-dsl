# KMongo DSL

[![CI](https://github.com/Litote/kmongo-dsl/actions/workflows/ci.yml/badge.svg)](https://github.com/Litote/kmongo-dsl/actions/workflows/ci.yml)
[![Maven Central](https://img.shields.io/maven-central/v/org.litote.kmongo/kmongo-dsl-core)](https://central.sonatype.com/artifact/org.litote.kmongo/kmongo-dsl-core)
[![KDoc](https://img.shields.io/badge/KDoc-API_Reference-blue)](https://kmongo-dsl.litote.org/api/)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=Litote_kmongo-dsl&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=Litote_kmongo-dsl)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=Litote_kmongo-dsl&metric=coverage)](https://sonarcloud.io/summary/new_code?id=Litote_kmongo-dsl)
[![Bugs](https://sonarcloud.io/api/project_badges/measure?project=Litote_kmongo-dsl&metric=bugs)](https://sonarcloud.io/summary/new_code?id=Litote_kmongo-dsl)
[![Vulnerabilities](https://sonarcloud.io/api/project_badges/measure?project=Litote_kmongo-dsl&metric=vulnerabilities)](https://sonarcloud.io/summary/new_code?id=Litote_kmongo-dsl)
[![Code Smells](https://sonarcloud.io/api/project_badges/measure?project=Litote_kmongo-dsl&metric=code_smells)](https://sonarcloud.io/summary/new_code?id=Litote_kmongo-dsl)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=Litote_kmongo-dsl&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=Litote_kmongo-dsl)
[![Reliability Rating](https://sonarcloud.io/api/project_badges/measure?project=Litote_kmongo-dsl&metric=reliability_rating)](https://sonarcloud.io/summary/new_code?id=Litote_kmongo-dsl)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=Litote_kmongo-dsl&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=Litote_kmongo-dsl)
[![Apache2 license](https://img.shields.io/badge/license-Apache%20License%202.0-blue.svg?style=flat)](https://www.apache.org/licenses/LICENSE-2.0)

**KMongo DSL** is a Kotlin glue on top of the **official MongoDB Kotlin drivers**
[coroutine](https://www.mongodb.com/docs/drivers/kotlin/coroutine/current/) and
[sync](https://www.mongodb.com/docs/languages/kotlin/kotlin-sync-driver/current/).

It brings features that the official drivers do not provide:

- a type-safe query DSL: `col.findOne(Jedi::name eq "Yoda")`
- JSON queries: `col.find("{age: {\$lt: 40}}")`
- collection helpers: `findOneById`, `save`, `updateOne(entity)`, typed `projection`, `ensureIndex`...
- default collection names: `database.getCollection<Jedi>()`
- `Id<T>` typed ids
- generated property paths (KSP or KAPT): `Friend_.Coordinate.lat`
- change streams that survive the errors: `col.watchIndefinitely()`

KMongo DSL does **not** wrap the driver: you use the official `MongoClient` / `MongoCollection` classes,
KMongo DSL adds extension functions in the KMongo packages (`org.litote.kmongo`, `org.litote.kmongo.coroutine`).

## Quick look

```kotlin
import org.litote.kmongo.*           // the type-safe query DSL
import org.litote.kmongo.coroutine.* // the coroutine extensions

@Serializable
data class Jedi(val name: String, val age: Int)

val client = KMongo.createClient() // the official com.mongodb.kotlin.client.coroutine.MongoClient
val col = client.getDatabase("test").getCollection<Jedi>() // collection "jedi"

col.insertOne(Jedi("Luke Skywalker", 19)) // official driver method
col.insertOne("{name:'Yoda',age:896}")    // KMongo DSL extension function

// object mapping & mongo shell query format are supported ->
val yoda: Jedi? = col.findOne("{name: {\$regex: 'Yo.*'}}")

// type-safe query style is recommended for complex apps ->
val luke = col.aggregate<Jedi>( // an AggregateFlow, i.e. a Kotlin Flow
    match(Jedi::age lt yoda?.age),
    sample(1)
).firstOrNull()
```

## Install

```kotlin
plugins {
    kotlin("plugin.serialization") version "<kotlin version>" // the kotlinx.serialization compiler plugin
}

dependencies {
    implementation(platform("org.litote.kmongo:kmongo-dsl-bom:<version>")) // latest: see the Maven Central badge
    implementation("org.litote.kmongo:kmongo-dsl-coroutine-serialization")
}
```

Sync flavor, Jackson mapping (no compiler plugin, no annotation), Maven: see the [Quick Start](https://kmongo-dsl.litote.org/quick-start/).

Requirements: JDK 17+, Kotlin 2.4+, MongoDB Kotlin driver 5.14+, MongoDB server 5.0+.

## Documentation

**https://kmongo-dsl.litote.org/**

Changes: [CHANGELOG](CHANGELOG.md)

Migrating from KMongo? Read the [migration guide](https://kmongo-dsl.litote.org/migration-kmongo-to-kmongo-dsl/) 

## Community

- questions, ideas, feedback: [GitHub Discussions](https://github.com/Litote/kmongo-dsl/discussions)
- bugs: [GitHub issues](https://github.com/Litote/kmongo-dsl/issues)
- contributing: read [CONTRIBUTING](CONTRIBUTING.md)
