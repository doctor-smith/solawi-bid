# SMA-475 — Breed plugin resolution from the Gradle Plugin Portal

## Change on 2026-12-19

Starting from `9efa144d` on `fix/sma-475-flaky-breed-alpha2`, the version
catalog now selects [Bees ’n’ Drones 0.1.0-alpha.3](https://plugins.gradle.org/plugin/org.evoleq.bees.n.drones/0.1.0-alpha.3)
instead of Alpha.2. The root build still applies `libs.plugins.evoleq.bees.n.drones`.
The mission configuration is unchanged.

Removed the Breed GitHub Packages repository, its two group filters and its
credential lookups from `settings.gradle.kts`. This restores the plugin
repositories from `d7a4aeca`, with `gradlePluginPortal()` first. The remaining
repositories and the JitPack mapping for the FP Axioms plugin are unchanged.
Developers and CI need no GitHub credentials to download Breed. No local
credential files or remote secrets were changed.

## Reproduce the resolution check

Use JDK 21 and the project's Gradle 8.14.5 wrapper. Run from the repository
root in a clean checkout. Before commit, the following also works with the
two modified Gradle files in the working tree.

```bash
probe=$(mktemp -d)
mkdir "$probe/source"
git archive HEAD | tar -xf - -C "$probe/source"
cp settings.gradle.kts "$probe/source/"
cp gradle/libs.versions.toml "$probe/source/gradle/"
(
  cd "$probe/source" || exit 1
  test ! -e local.properties || exit 1
  env -i JAVA_HOME="$JAVA_HOME" PATH="$JAVA_HOME/bin:/usr/bin:/bin" LANG=C.UTF-8 \
    GRADLE_USER_HOME="$probe/gradle-home" \
    ./gradlew --no-daemon --no-configuration-cache --refresh-dependencies --info \
    -Dmaven.repo.local="$probe/maven-local" help --task writeBreedPilotConfig
)
```

This setup isolates both dependency caches and excludes ignored project files.
The Gradle help task inspects the task type without executing it. Check the
download URLs in the log for both the marker POM and the implementation JAR.
A successful task alone does not establish which repository supplied them.

## Observed result

The tested configuration files were byte-identical to the working tree.
The wrapper completed in 2 minutes 11 seconds with exit code **0**.
Gradle downloaded the marker POM, implementation POM, module metadata and
implementation JAR from `https://plugins.gradle.org/m2/`. The HEAD request
for a marker JAR returned no artifact, as expected for a POM-only marker.
The log showed no GitHub Packages requests.

The downloaded `org.evoleq.breed:bees-n-drones:0.1.0-alpha.3` JAR matched
the [Portal release evidence](https://github.com/evoleq/breed/blob/1c22f28db1a3fb69a5d725734b4dc37e65ba4cf9/docs/experiments/bees-n-drones-portal-alpha-3.md).
Its SHA-256 was `c66b2a52eb8b6c57bba413f224da3c9cc25a73df69bb54a5344c325747c2de71`.
Gradle reported `org.evoleq.breed.gradle.WriteBreedPilotConfig` in the help
output. No pilot configuration was generated, no role was started and no
application or E2E tests were run.
