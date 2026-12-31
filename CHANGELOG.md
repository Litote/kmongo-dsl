# Changelog

## [5.17.0](https://github.com/Litote/kmongo-dsl/compare/v5.15.0...v5.17.0) (2026-12-31)


### ⚠ BREAKING CHANGES

* `kotlin.time.Instant` is now stored as a BSON date (in milliseconds) instead of an ISO string (kotlinx.serialization) or an object (Jackson). The previous formats are still read, but the queries now use dates and do not match them. With kotlinx.serialization, `@Contextual` is mandatory on these properties: without it, they are still stored as strings and the queries silently find nothing. To keep the ISO strings, call `registerSerializer(Instant.serializer())` at startup: see the [migration guide](https://kmongo-dsl.litote.org/migration-kmongo-to-kmongo-dsl/#kotlintimeinstant).
* with the kotlinx.serialization mapping and a kotlinx-datetime 0.7+ version without the `-0.6.x-compat` suffix, `LocalDate`, `LocalDateTime` and `LocalTime` are now stored as BSON dates instead of ISO strings if the property is annotated with `@Contextual`. The stored strings are still read, but the queries now use dates and do not match them. Without `@Contextual`, the property is still stored as a string and the queries silently find nothing: add the annotation, or keep the ISO strings. To keep the ISO strings, call `registerSerializer(LocalDate.serializer())`, `registerSerializer(LocalDateTime.serializer())` and `registerSerializer(LocalTime.serializer())` at startup: see the [migration guide](https://kmongo-dsl.litote.org/migration-kmongo-to-kmongo-dsl/#kotlinx-datetime-local-dates-stored-as-iso-strings).

### Features

* store kotlin.time.Instant as a BSON date ([#73](https://github.com/Litote/kmongo-dsl/issues/73)) ([9227a40](https://github.com/Litote/kmongo-dsl/commit/9227a409ed3fe146dfdf3651cefd23f02c0fd491))


### Bug Fixes

* support the kotlinx-datetime versions without the Instant class ([#71](https://github.com/Litote/kmongo-dsl/issues/71)) ([7f9c24d](https://github.com/Litote/kmongo-dsl/commit/7f9c24d5ac965c41fe06557cf6f5f558c49ca031))


### Documentation

* explain that `@Contextual` is mandatory on the kotlinx-datetime properties ([#72](https://github.com/Litote/kmongo-dsl/issues/72)) ([27bcd8d](https://github.com/Litote/kmongo-dsl/commit/27bcd8d33ae64ecba99362f19bebdb58cc0e7202))
* simplify the README and use the coroutine flavor in its example ([#69](https://github.com/Litote/kmongo-dsl/issues/69)) ([e6865c0](https://github.com/Litote/kmongo-dsl/commit/e6865c039273d1859fdd325c902e171193c501ab))


### Build System

* **deps:** bump org.mongodb:mongodb-driver-bom from 5.15.0 to 5.17.0 ([#56](https://github.com/Litote/kmongo-dsl/issues/56)) ([f733337](https://github.com/Litote/kmongo-dsl/commit/f733337d36284736334acf7dc31ccf1492a8fe14))

## [5.15.0](https://github.com/Litote/kmongo-dsl/compare/v5.14.1...v5.15.0) (2026-12-10)


### Bug Fixes

* **deps:** bump jackson to 3.3.0 and keep the Locale map key format ([#35](https://github.com/Litote/kmongo-dsl/issues/35)) ([fd59e5b](https://github.com/Litote/kmongo-dsl/commit/fd59e5b81717eabbb763d805c8e90ac20b8bdd43))
* **deps:** bump ksp to 2.3.14 and update the ABI dump ([#41](https://github.com/Litote/kmongo-dsl/issues/41)) ([67f71d3](https://github.com/Litote/kmongo-dsl/commit/67f71d350495e9df83c68d667318a06bd1792563))


### Documentation

* recommend the coroutine flavor and the serialization mapping in the quick start ([#27](https://github.com/Litote/kmongo-dsl/issues/27)) ([a3174fe](https://github.com/Litote/kmongo-dsl/commit/a3174fe54d4ea2652eddc63357299966d75e07d7))
* use kotlinx.serialization in the README and multi-dollar interpolation for mongo shell queries ([#28](https://github.com/Litote/kmongo-dsl/issues/28)) ([a4ad2da](https://github.com/Litote/kmongo-dsl/commit/a4ad2da4a05b6520f96a5c807245d67868d135d7))


### Build System

* **deps:** bump org.mongodb:mongodb-driver-bom from 5.14.0 to 5.15.0 ([#44](https://github.com/Litote/kmongo-dsl/issues/44)) ([b8c79b8](https://github.com/Litote/kmongo-dsl/commit/b8c79b8c0fed7620f5c833d0255abb0e5326ae9f))

## [5.14.1](https://github.com/Litote/kmongo-dsl/compare/v5.14.0...v5.14.1) (2026-11-17)


### Bug Fixes

* **jackson-mapping:** remove the id written by a custom serializer in filterIdToBson ([#24](https://github.com/Litote/kmongo-dsl/issues/24)) ([809c4f9](https://github.com/Litote/kmongo-dsl/commit/809c4f92bbb8bbc0164a6cff30b30eb28c5617b2))


### Documentation

* add the KDoc and SonarCloud badges to the README ([#17](https://github.com/Litote/kmongo-dsl/issues/17)) ([d3ebd3d](https://github.com/Litote/kmongo-dsl/commit/d3ebd3dea5a42806161bfad318332477b6c9ed5c))
* document the Decimal128 format change in the migration guide ([#11](https://github.com/Litote/kmongo-dsl/issues/11)) ([ebb0ac7](https://github.com/Litote/kmongo-dsl/commit/ebb0ac7a7dd471fca5fd82e314bc577c2a933703))
* move the documentation site to kmongo-dsl.litote.org ([#16](https://github.com/Litote/kmongo-dsl/issues/16)) ([76a5f7c](https://github.com/Litote/kmongo-dsl/commit/76a5f7c484708d670b8667b6b71c8e4185493df6))
* polish the README and the documentation before the announcement ([#25](https://github.com/Litote/kmongo-dsl/issues/25)) ([6d5b9a2](https://github.com/Litote/kmongo-dsl/commit/6d5b9a28d4389df4cd7e9fc72cd66ec029f29fc6))

## 5.14.0 (2026-11-05)

First KMongo DSL version: KMongo on top of the official MongoDB Kotlin drivers.
The KMongo DSL version follows the version of the MongoDB driver it is built on (5.14.0: driver 5.14.0).
See the [migration guide](docs/migration-kmongo-to-kmongo-dsl.md).

Requirements: JDK 17+, Kotlin 2.4+: the published libraries use the Kotlin 2.4 language & API versions,
standard library and `kotlin-reflect`. The Jackson mapping uses Jackson 3, with the same BSON format as KMongo.

### Added

- `kmongo-dsl-sync` and `kmongo-dsl-coroutine`: KMongo extensions for the official Kotlin sync & coroutine drivers
  (the coroutine extensions are generated from the sync ones).
- KMongo 4/5 coroutine compatibility layer (deprecated type aliases and functions).
- `kmongo-dsl-serialization-mapping` on top of the official `bson-kotlinx` (replaces kbson).
- `kmongo-dsl-ksp`: KSP property paths generator (replaces the KAPT processor), incremental,
  with `@file:DataRegistry` support.
- `kmongo-dsl-annotation-processor`: KAPT processor generating the same code as `kmongo-dsl-ksp` (for Maven:
  `kotlin-maven-plugin` `kapt` goal), the generator is shared (`kmongo-dsl-codegen`) and a test checks that both outputs are identical.
- `kmongo-dsl-annotation-generator`: KAPT processor generating the Jackson serializers of the `@JacksonData` classes
  (replaces `org.litote.jackson:jackson-generator`, same generated classes, no `kreflect` dependency).
- the KAPT processors embed and relocate their dependencies (KotlinPoet, `kotlin-metadata-jvm`): they can share
  the KAPT classpath with processors using other versions of these libraries.
- `kmongo-dsl-testcontainers`: test MongoDB server (Testcontainers single node replica set), replaces `kmongo-flapdoodle`.
- `kmongo-dsl-sync-jackson`, `kmongo-dsl-sync-serialization`, `kmongo-dsl-coroutine-jackson`, `kmongo-dsl-coroutine-serialization`:
  a flavor + a mapping in one dependency.
- `watchIndefinitely` (coroutine) and `listenIndefinitely` (sync): change streams that survive the errors
  and the invalidations (resume token kept, retry with backoff).
- `KMongo.createJavaClient` / `KMongo.createClient(javaClient)` (sync): Java driver client with the KMongo mapping,
  for GridFS.
- KMongo 4/5 source compatibility: deprecated `org.litote.kmongo.reactivestreams` `getCollection` / `getCollectionOfName`,
  sync `MongoIterable.iterator()` / `into`, `org.litote.kmongo.withDocumentClass` import.
- `tools/kmongo-dsl-migration-check.sh`: lists the code to review when migrating (including the sync `first()` calls
  that the compiler can not detect), `--add-imports` adds the explicit imports of the kmongo-dsl extensions
  from the compiler errors.
- `kmongo-dsl-id`, `kmongo-dsl-data`, `kmongo-dsl-id-jackson`, `kmongo-dsl-id-serialization`: the KMongo 5.12
  `kmongo-id*` / `kmongo-data` classes (same packages), with the Gradle capabilities of the KMongo artifacts.
- `kmongo-dsl-bom`.
- BSON format compatibility tests against KMongo 5.12 (`kmongo-dsl-golden`).
- the KMongo documentation code samples are compiled and run against kmongo-dsl.

### Changed (compared to KMongo 5.12)

- `save` returns `UpdateResult?`, `deleteOne` accepts `DeleteOptions` (sync).
- single property `projection` returns nullable values.
- `ChangeStreamIterable.listen` returns an `AutoCloseable` and does not leak its thread any more.
- the collection-like `MongoIterable` extensions moved from `kotlin.collections` to `org.litote.kmongo`.
- coroutine: the nullable KMongo 4/5 `first()` is deprecated with the ERROR level.
- the published API is in Kotlin explicit API mode.

### Removed

- async, rxjava2, reactor and native mapping flavors.
- map-reduce helpers.
- legacy `DBObject` codecs, `MongoClientProvider` SPI.

### Fixed

- generated property paths: the code generated for the collections and maps of `@Data` classes with nullable elements
  (`List<Address?>`, `Map<String, Address?>`), the `Iterable<Data>` properties, the star projected maps (`Map<String, *>`)
  and the type aliases now compiles.
- generated property paths: the protected properties and the internal properties of the classes of other modules
  (`@DataRegistry`) are accessed through `kotlin-reflect` (the generated code did not compile).
- `@JacksonData` classes: the property paths are generated only if `kmongo-dsl-core` is in the classpath.
