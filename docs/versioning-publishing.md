# Prism Versioning & Publishing Guide

This guide covers semantic versioning, changelog maintenance, and publishing Prism to Maven Central.

---

## Semantic Versioning

Prism follows **Semantic Versioning 2.0.0**.

### Format: MAJOR.MINOR.PATCH

- **MAJOR** — Breaking API changes
- **MINOR** — Backward-compatible feature additions
- **PATCH** — Bug fixes and internal improvements

### Examples

```
1.0.0    Initial release
1.0.1    Bug fix (no new features, backward-compatible)
1.1.0    New chart type added (backward-compatible)
1.2.0    New database backend (backward-compatible)
2.0.0    Major API redesign (breaking changes)
```

---

## Unified Versioning

**All artifacts use the same version.** This simplifies dependency management and communication.

Prism artifacts:
- `prism-core:1.2.0`
- `prism-core-processor:1.2.0`
- `prism-db-room:1.2.0`
- `prism-ui-charts:1.2.0`
- `prism-ui:1.2.0`
- `prism-llm:1.2.0`

### Single Source of Truth

**File:** `gradle/libs.versions.toml`

```toml
[versions]
prism-version = "1.2.0"

[libraries]
prism-core = { module = "dev.seenu.prism:prism-core", version.ref = "prism-version" }
prism-core-processor = { module = "dev.seenu.prism:prism-core-processor", version.ref = "prism-version" }
prism-db-room = { module = "dev.seenu.prism:prism-db-room", version.ref = "prism-version" }
prism-ui-charts = { module = "dev.seenu.prism:prism-ui-charts", version.ref = "prism-version" }
prism-ui = { module = "dev.seenu.prism:prism-ui", version.ref = "prism-version" }
prism-llm = { module = "dev.seenu.prism:prism-llm", version.ref = "prism-version" }
```

All modules reference `prism-version` through the catalog.

---

## Changelog Maintenance

Maintain a **CHANGELOG.md** following [Keep a Changelog](https://keepachangelog.com/) format.

### File: `CHANGELOG.md` (Root)

```markdown
# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/),
and this project adheres to [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added
- Experimental `PromptToChartConfig` interface in `:llm` (unstable)

### Changed
- Improved chart rendering performance by 20% in `:ui-charts`

### Fixed
- Fixed memory leak in `RoomChartConfigStore` when deleting large numbers of configs
- Fixed axis label overflow in small chart containers

### Deprecated
- `queryChartSync()` in `AnalyticsDataSource` — use `queryChart()` instead

## [1.2.0] — 2024-03-20

### Added
- New `PrismAreaChart` composable for area chart rendering
- `ScatterChart` support in chart type enum and UI
- Optional `onDataPointHover` callback for all chart types
- New `ChartTheme.pointRadius` property for customizing point sizes

### Changed
- **Breaking:** `ChartData.Point` now requires explicit `label` (was optional with null default)
- Improved schema discovery performance by caching PRAGMA results
- Updated all Material3 dependencies to 1.1.0

### Fixed
- Fixed crash when rendering charts with zero data points
- Fixed incorrect axis scaling with negative values
- Fixed config serialization failing for special characters in titles

### Deprecated
- `RoomChartConfigStore.getConfigSync()` — use `getConfig()` instead

## [1.1.0] — 2024-02-15

### Added
- New `ChartConfigStore` interface for persisting chart configurations
- `RoomChartConfigStore` implementation using internal Room database
- `PrismChartCreatorScreen` composable for interactive chart building
- Support for custom chart themes via `ChartTheme.customize()`

### Changed
- All database operations now use Dispatchers.IO

### Fixed
- Fixed crash when host database has no tables

## [1.0.0] — 2024-01-10

### Added
- Initial release
- `AnalyticsDataSource` interface with `RoomAnalyticsDataSource` implementation
- `SchemaProvider` interface with `RoomSchemaProvider` implementation
- `PrismLineChart`, `PrismBarChart`, `PrismPieChart` composables
- `PrismDashboardScreen` for displaying saved charts
- KSP annotation processor for `@PrismEntity` schema discovery
- Comprehensive documentation and testing guidelines

---

## Release Process

### Step 1: Update Changelog

Before releasing, add a new section for the version in `CHANGELOG.md`:

```markdown
## [1.3.0] — 2024-04-15

### Added
- New feature X
- New feature Y

### Changed
- Breaking change Z

### Fixed
- Bug A
- Bug B
```

### Step 2: Update Version in `libs.versions.toml`

**File:** `gradle/libs.versions.toml`

```toml
[versions]
prism-version = "1.3.0"  # <-- Update
```

### Step 3: Commit with Version Tag

```bash
git add CHANGELOG.md gradle/libs.versions.toml
git commit -m "chore(release): version 1.3.0

- Add new PrismAreaChart composable
- Fix memory leak in config store
- Update dependencies"

git tag -a v1.3.0 -m "Release v1.3.0"
```

### Step 4: Build Release Artifacts

```bash
./gradlew clean build
./gradlew assemble
```

### Step 5: Publish to Maven Central

#### Prerequisites

1. **Sonatype JIRA Account** — https://issues.sonatype.org/
2. **GPG Key** — Sign artifacts
3. **Gradle Publishing Plugin** — `vanniktech/gradle-maven-publish-plugin`

#### Configuration

**File:** `build.gradle.kts` (Root)

```gradle
plugins {
    id("com.vanniktech.maven.publish") version "0.25.3"
}

allprojects {
    apply(plugin = "com.vanniktech.maven.publish")

    mavenPublish {
        sonatypeHost = "DEFAULT"  // or "CENTRAL_PORTAL"
    }
}
```

**File:** `gradle.properties`

```properties
# Maven Publishing
SONATYPE_HOST=DEFAULT
SONATYPE_USERNAME=<your-sonatype-username>
SONATYPE_PASSWORD=<your-sonatype-password>

# GPG Signing
signing.keyId=<last-8-digits-of-gpg-key>
signing.password=<gpg-key-password>
signing.secretKeyRingFile=/path/to/.gnupg/secring.gpg
```

#### Publish Command

```bash
./gradlew publishToMavenCentral --no-configuration-cache
```

Or for staging repository (to verify before final release):

```bash
./gradlew publishToMavenCentral \
  --no-configuration-cache \
  --no-parallel \
  -Dorg.gradle.parallel=false
```

### Step 6: Close & Release Staging Repository

After publishing, close and release the staging repository:

```bash
./gradlew closeAndReleaseRepository
```

Or manually via [Sonatype Nexus UI](https://oss.sonatype.org/):
1. Log in with JIRA credentials
2. Go to Staging Repositories
3. Find `devseeenuprism-<id>`
4. Click Close, wait for validation
5. Click Release

### Step 7: Push to GitHub

```bash
git push origin main
git push origin v1.3.0
```

### Step 8: Create Release Notes

Create a GitHub Release:

1. Go to **Releases** → **Create a new release**
2. Tag: `v1.3.0`
3. Title: `Prism 1.3.0`
4. Description: Copy changelog section for this version

Example:

```markdown
## Prism 1.3.0

This release adds area chart support, fixes a memory leak, and improves rendering performance.

### Added
- New `PrismAreaChart` composable for area chart rendering
- Optional `onDataPointHover` callback for all chart types

### Fixed
- Fixed memory leak in `RoomChartConfigStore`
- Fixed incorrect axis scaling with negative values

### Changed
- Improved chart rendering performance by 20%

All artifacts are available on Maven Central:

```gradle
dependencies {
    implementation("dev.seenu.prism:prism-ui:1.3.0")
    implementation("dev.seenu.prism:prism-db-room:1.3.0")
}
```

See [full changelog](CHANGELOG.md) for details.
```

---

## Pre-Release Versions

For testing before official release, use pre-release versions.

### Snapshot Versions

For development/CI use:

```
gradle/libs.versions.toml:
[versions]
prism-version = "1.3.0-SNAPSHOT"
```

Snapshot artifacts are published to Sonatype Snapshots repository (not Maven Central).

### Release Candidates

Before a major release, test with:

```
[versions]
prism-version = "1.3.0-RC1"
```

Users can opt-in to test pre-release versions.

---

## Dependency Management

### For Users

Users depend on Prism like:

```gradle
dependencies {
    // Full UI
    implementation("dev.seenu.prism:prism-ui:1.3.0")

    // Or just charts + core
    implementation("dev.seenu.prism:prism-ui-charts:1.3.0")
    implementation("dev.seenu.prism:prism-core:1.3.0")

    // With custom database backend
    implementation("dev.seenu.prism:prism-db-sqldelight:1.3.0")
}
```

### For Contributors

Contributors use `libs.versions.toml`:

```gradle
dependencies {
    implementation(libs.prism.ui)
    implementation(libs.prism.core)
    testImplementation(libs.prism.core.processor)
}
```

---

## Breaking Changes

Breaking changes require a MAJOR version bump.

### Examples of Breaking Changes

❌ These require MAJOR version bump:

- Removing a public API
- Changing function signatures (parameters, return type)
- Changing enum variants
- Changing behavior of existing functions
- Changing package names

### Example Release with Breaking Changes

```markdown
## [2.0.0] — 2024-06-01

### Changed
- **BREAKING:** `PrismResult` sealed class renamed to `Result<T>` to match Kotlin naming conventions
- **BREAKING:** `AnalyticsDataSource.queryChart()` now returns `Result<ChartData>` instead of `Flow<Result<ChartData>>`
  - Use `queryChartFlow()` for the old reactive behavior
- **BREAKING:** `ChartConfig.title` is now required (non-nullable)
- `Prism.init()` now requires explicit dispatcher configuration

### Migration Guide

```kotlin
// 1.x code
val result = dataSource.queryChart(config)
when (result) {
    is PrismResult.Success -> { }
    is PrismResult.Error -> { }
}

// 2.0 code
val result = dataSource.queryChart(config)  // Synchronous now
when (result) {
    is Result.Success -> { }
    is Result.Error -> { }
}

// For reactive updates, use new API
dataSource.queryChartFlow(config).collect { result ->
    when (result) {
        is Result.Success -> { }
        is Result.Error -> { }
    }
}
```
```

---

## Deprecation & Removal Policy

### Timeline

1. **Version N** — API deprecated with `@Deprecated`
2. **Version N+1** — Still available (backward-compatible)
3. **Version N+2** — Removed

### Example

```kotlin
// v1.0.0
fun queryChartSync(config: ChartConfig): PrismResult<ChartData> {
    // Implementation
}

// v1.1.0 — Deprecate
@Deprecated(
    message = "Use queryChart() which returns Flow for reactive updates",
    replaceWith = ReplaceWith("queryChart(config)"),
    level = DeprecationLevel.WARNING
)
fun queryChartSync(config: ChartConfig): PrismResult<ChartData> {
    // Same implementation
}

// v1.3.0 — Remove entirely (if released after v1.1.0)
// Function no longer exists
```

---

## Publishing Checklist

Before publishing:

- [ ] All tests pass: `./gradlew test androidTest`
- [ ] Coverage meets thresholds: `./gradlew jacocoTestReport`
- [ ] No TODO or FIXME comments in public APIs
- [ ] All KDoc is complete and accurate
- [ ] CHANGELOG.md is updated with all changes
- [ ] Version in `libs.versions.toml` is bumped
- [ ] No breaking changes without MAJOR version bump
- [ ] Deprecated APIs are marked with `@Deprecated`
- [ ] Code compiles with 0 warnings: `./gradlew build -Dorg.gradle.warning.mode=all`
- [ ] Git history is clean (rebase if needed)
- [ ] Create git tag for release

Verification command:

```bash
./gradlew clean build test androidTest jacocoTestReport
```

---

## Troubleshooting

### Artifact Already Exists

Error: `Repository does not allow updating assets: devseeenuprism-...`

**Solution:** Versions can only be published once. If you need to republish:
1. Increment PATCH version
2. Create new tag and release
3. Or delete staging repo and try again

### GPG Key Issues

Error: `Could not sign version.properties`

**Solution:**
```bash
# Verify GPG key
gpg --list-keys

# Export key if needed
gpg --export-secret-keys <keyid> > ~/.gnupg/secring.gpg

# Update gradle.properties with correct key ID
```

### Sonatype Account Issues

Can't log in to Sonatype:
1. Create account at https://issues.sonatype.org/
2. Request repository (create issue `Community License Request`)
3. Wait for approval
4. Update gradle.properties with credentials

---

## Release Cadence

Recommended release cadence:

- **Patch releases (1.0.x):** As needed for bug fixes (e.g., monthly)
- **Minor releases (1.x.0):** Quarterly with new features
- **Major releases (x.0.0):** Every 1-2 years with significant changes

Example timeline:

```
1.0.0   Jan 2024
1.0.1   Jan 2024 (bug fix)
1.1.0   Mar 2024 (new features)
1.1.1   Mar 2024 (bug fix)
1.2.0   Jun 2024 (new features)
2.0.0   Jan 2025 (major redesign)
```

---

## GitHub Actions CI/CD

Example workflow for automated publishing:

**File:** `.github/workflows/publish.yml`

```yaml
name: Publish Release

on:
  push:
    tags:
      - 'v*'

jobs:
  publish:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v3
      - uses: actions/setup-java@v3
        with:
          java-version: 17
      - run: ./gradlew publishToMavenCentral --no-configuration-cache
        env:
          SONATYPE_USERNAME: ${{ secrets.SONATYPE_USERNAME }}
          SONATYPE_PASSWORD: ${{ secrets.SONATYPE_PASSWORD }}
          signing.keyId: ${{ secrets.GPG_KEY_ID }}
          signing.password: ${{ secrets.GPG_PASSWORD }}
          signing.secretKeyRingFile: ~/.gnupg/secring.gpg
      - run: ./gradlew closeAndReleaseRepository
```

---

## Summary

- **Single version** in `libs.versions.toml`
- **Semantic versioning:** MAJOR.MINOR.PATCH
- **Keep changelog:** Add entry before release
- **Tag releases:** `git tag -a v1.2.0`
- **Publish to Maven Central:** Use vanniktech plugin
- **Sign artifacts:** GPG keys in gradle.properties
- **Breaking changes:** MAJOR version only
- **Deprecation policy:** Remove after 2 minor versions

