# Contributing

## Prerequisites

- JDK 17+ (the Gradle toolchain is JDK 17)
- Docker: the integration tests start a MongoDB server with Testcontainers
- Maven 3.9+ (optional): the Maven + KAPT sample (`maven-sample`)
- Python 3.11+ and `tools/install-docs.sh` (optional): the documentation site

## Quick reference

```bash
# after every change
./gradlew build

# a module, a test
./gradlew :kmongo-dsl-core:test
./gradlew :kmongo-dsl-sync-tests:test --tests "*.AggregateTest"
# the kotlinx.serialization run of the integration tests (the Jackson run is `test`)
./gradlew :kmongo-dsl-sync-tests:testSerialization

# another MongoDB server / another test JDK (the CI checks MongoDB 5.0 to 8.2, JDK 17, 21 and 25)
./gradlew test -Dkmongo.test.mongodb.image=mongo:5.0
./gradlew test -Pkmongo.test.java.version=25

# missing license headers
./gradlew spotlessApply

# the Maven + KAPT setup
./gradlew publishToMavenLocal
mvn -f maven-sample/pom.xml verify

# the migration tooling
tools/update-migration-symbols.sh --check
tools/test/kmongo-dsl-migration-check-test.sh

# the documentation site (build/site), after tools/install-docs.sh
tools/build-docs.sh

# SonarCloud (systemProp.sonar.token=<token> in ~/.gradle/gradle.properties)
# `sonar` waits for the quality gate and fails if it is not OK
./gradlew build jacocoAggregatedReport sonar -Dsonar.branch.name=$(git branch --show-current)
```

## What `./gradlew build` checks

| Check | Task | When it fails |
|---|---|---|
| Tests (Jackson & kotlinx.serialization mappings) | `test`, `testSerialization` | |
| License headers, ktlint formatting | `spotlessCheck` | `./gradlew spotlessApply` |
| Public API (binary compatibility) | `checkKotlinAbi` | intended API change: `./gradlew updateKotlinAbi` and commit the `api/*.api` files |
| Coroutine sources | `:kmongo-dsl-coroutine:checkCoroutineSources` | edit the sync sources (`kmongo-dsl-sync`), then `./gradlew :kmongo-dsl-coroutine:generateCoroutineSources` |
| Duplicate classes | `:kmongo-dsl-samples:checkDuplicateClasses` | a class is provided by two jars of the runtime classpath |

ktlint is not enforced yet: the code has to be reformatted first, in a dedicated commit.

1. `./gradlew spotlessApply -Pktlint`, then `./gradlew :kmongo-dsl-coroutine:generateCoroutineSources`
2. remove the `-Pktlint` condition of `build.gradle.kts` and this section
3. commit, then add the commit to `.git-blame-ignore-revs`

## Project layout

The Gradle project names are the published artifact ids (`:kmongo-dsl-core` → `org.litote.kmongo:kmongo-dsl-core`).
Their directories do not have the `kmongo-dsl-` prefix (`core/`, `benchmark/jackson/`): see `settings.gradle.kts`.
Use the project name in Gradle commands and the directory in file paths.

## Compatibility rules

- **Kotlin**: the published libraries require Kotlin 2.4+ (language & API versions, standard library and
  `kotlin-reflect`). Do not use a Kotlin 2.5+ API in the published code.
- **JDK**: the code is compiled for Java 17.
- **Versions**: the MongoDB dependencies are declared without version (the MongoDB driver BOM is an `api` platform).

## Dependencies

Declare the versions in the version catalog (`gradle/libs.versions.toml`).

The downloaded artifacts are verified (`gradle/verification-metadata.xml`). After a dependency change, regenerate the
checksums with the tasks run by the CI:

```bash
tools/update-verification-metadata.sh
```

The script uses an empty Gradle user home: it downloads everything, and needs a few minutes. Do not run
`--write-verification-metadata` with your Gradle cache, as the parent POMs and BOMs it holds would not be recorded.

The sources, javadoc and `src.zip` artifacts are only downloaded by the IDEs: they are trusted without checksum
(`trusted-artifacts`). The `.pom` and `.module` files take part in the dependency resolution and stay verified.

The Dependabot pull requests are updated automatically by the `dependabot-gradle-verification` workflow. It also
commits the `api/*.api` dumps whose changes only add non abstract members (a new default method of an implemented
interface, for instance). A removed or changed declaration, or an abstract member, is left to a review: the ABI check
of the CI fails.

The minor and patch Gradle updates are then approved and merged by the `dependabot-auto-merge` workflow, once the
required checks pass. These updates stay manual: major versions, `github-actions`, `pip` and `maven`, and the MongoDB
driver (see [Versions & releases](#versions--releases)).

## Conventional Commits

The PR titles **must** follow the [Conventional Commits](https://www.conventionalcommits.org/) specification
(checked by the CI): `feat:`, `fix:`, `perf:`, `docs:`, `test:`, `refactor:`, `chore:`, `ci:` (`feat!:` for a breaking change).
The PR branches use the same prefix: `fix/enum-null-value-parsing`, `chore/update-mongodb-driver`.

## Versions & releases

The kmongo-dsl version follows the version of the MongoDB Kotlin driver it is built on (`5.14.x` → driver `5.14`).
Releases are made by [release-please](https://github.com/googleapis/release-please) (`release-please.yml`):

1. the commits merged into `main` update a release PR (CHANGELOG, version in `gradle.properties` and `maven-sample/pom.xml`)
2. merging the release PR creates the tag and the GitHub release, then publishes the artifacts on Maven Central
3. release-please then opens a snapshot PR (`x.y.z+1-SNAPSHOT`): the `release-snapshot-auto-merge` workflow approves
   it and merges it once the required checks pass, which resumes the snapshot publication

Merging the release PR stays a decision of a maintainer: it publishes the artifacts.

Each release bumps the patch version (`"versioning": "always-bump-patch"`, whatever the commit types). After an
upgrade of the MongoDB driver to a new minor version, the next release takes the driver version (`5.15.0` after the
driver `5.15`): before release-please, `tools/release-as-driver-version.sh` adds to the pull request of the upgrade
a `BEGIN_COMMIT_OVERRIDE` section with a `Release-As: <major>.<minor>.0` footer, which release-please reads in place of
its commit message. Nothing is left to remove after the release. To set another version, add
`"release-as": "<version>"` to `release-please-config.json` (and remove it after the release).

The documentation pages write the kmongo-dsl version as `{{ kmongo_dsl_version }}`: the MkDocs hook
`tools/mkdocs_hooks.py` replaces it by the last released version, read from `.release-please-manifest.json`
(updated by the release PR only), and the site is deployed again after each release. Never write a kmongo-dsl
version by hand in `docs/`: release-please can not update these files, as the snapshot PR would write its
`-SNAPSHOT` version in the documentation.

The `main` snapshots are published on Maven Central by the CI. Never publish manually.

### GitHub configuration

| Secret | Used by |
|---|---|
| `SONAR_TOKEN` | ci, release |
| `GRADLE_ENCRYPTION_KEY` | Gradle configuration cache encryption (ci, docs, release) |
| `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD` | snapshot, release |
| `SIGNING_IN_MEMORY_KEY`, `SIGNING_IN_MEMORY_KEY_ID`, `SIGNING_IN_MEMORY_KEY_PASSWORD` | snapshot, release |
| `RELEASE_PLEASE_APP_ID`, `RELEASE_PLEASE_APP_PRIVATE_KEY` | release-please, release-snapshot-auto-merge, dependabot-gradle-verification, dependabot-auto-merge |

release-please uses a GitHub App (Contents and Pull requests: read & write, installed on the repository): the events
created with the `GITHUB_TOKEN` do not trigger the workflows. The documentation site is deployed on GitHub Pages
(Settings > Pages > source "GitHub Actions").

`release-snapshot-auto-merge` approves the snapshot PR with the `GITHUB_TOKEN` (the App can not approve the pull
requests it opens): it needs the "Allow GitHub Actions to create and approve pull requests" setting (Settings >
Actions > General > Workflow permissions).

`dependabot-auto-merge` and `release-snapshot-auto-merge` need the "Allow auto-merge" repository setting and a ruleset on `main` with required status
checks: without them, a pull request is merged without waiting for the CI. A check of a reusable workflow is named
`<caller job> / <called job>`:

- `zizmor / zizmor`
- `pr-title / Validate PR title (Conventional Commits)`
- `Check`
- `Tests (mongo:5.0, JDK 17)`, `Tests (mongo:6.0, JDK 17)`, `Tests (mongo:7.0, JDK 17)`
- `Tests (mongo:8.2, JDK 21)`, `Tests (mongo:8.2, JDK 25)`

## CI workflows

The workflows are built from the reusable workflows and composite actions of [Litote/ci](https://github.com/Litote/ci),
pinned by SHA and updated by Dependabot.

| Workflow | Trigger | What it does |
|---|---|---|
| `ci.yml` | pull request, push on `main` | PR title, full check (MongoDB 8.2, JDK 17), Maven sample, migration tooling, SonarCloud, snapshot publication; tests with MongoDB 5.0/6.0/7.0 and JDK 21/25 |
| `docs.yml` | pull request, push on `main` (docs & sources) | builds the documentation site (`mkdocs build --strict`), deploys it from `main` |
| `release-please.yml` | push on `main`, manual | next version after a MongoDB driver upgrade, release PR, then release & Maven Central publication |
| `release-snapshot-auto-merge.yml` | release-please snapshot pull request | approves the snapshot PR and enables squash auto-merge |
| `dependabot-gradle-verification.yml` | Dependabot pull requests | regenerates `gradle/verification-metadata.xml` and the backward compatible ABI dumps |
| `dependabot-auto-merge.yml` | Dependabot pull request opened or reopened | approves the minor and patch Gradle updates and enables squash auto-merge |
| `zizmor.yml` | pull request, push on `main` | GitHub Actions security analysis |
