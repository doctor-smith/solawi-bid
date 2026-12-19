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

## Commit, push and CI on 2026-12-19

- Local HEAD and the remote branch both started at `9efa144d`. The staged diff
  contained only this report, the version catalog and the root settings.
  `git diff --cached --check` passed. No tracked build or workflow references
  to Breed GitHub Packages credentials remained.
- The regular pre-commit hook ran `./gradlew detektAll -PstagedOnly=true`
  and passed in 52 seconds (exit 0). Individual Detekt tasks were skipped
  or up to date. Gradle reported existing KSP, Compose and deprecation warnings.
- [Commit f129c857](https://github.com/doctor-smith/solawi-bid/commit/f129c857129997200a1a6ec4cb87654f153d0b92)
  was pushed to `origin/fix/sma-475-flaky-breed-alpha2` (exit 0).
  The branch name predates the Alpha.3 update. The push triggered
  [Continuous Integration, run 50526719017](https://github.com/doctor-smith/solawi-bid/actions/runs/50526719017)
  for that exact SHA. GitHub Actions orchestrated the run. No Breed
  mission or role was started.
- [Backend image](https://github.com/doctor-smith/solawi-bid/actions/runs/50526719017/job/155904050601)
  and [frontend image](https://github.com/doctor-smith/solawi-bid/actions/runs/50526719017/job/155904050626)
  passed. Both initial cache-warming builds could not resolve the JitPack
  dependency `org.evoleq.fp-axioms-plugin:0.1.4`. The Dockerfiles
  allow this step to fail (`|| true`). The subsequent Gradle builds passed.
  Docker uses the dedicated backend and frontend settings files. The local
  resolution check above exercised the root settings.
- The E2E runner image built successfully. The [E2E job](https://github.com/doctor-smith/solawi-bid/actions/runs/50526719017/job/155909015870)
  failed in the Playwright step with exit code 1 before any test ran.
  Gradle stopped at `buildSrc/build.gradle.kts:1`. Three requests for the
  `org.gradle.kotlin.kotlin-dsl` 5.2.0 marker POM at `repo.maven.apache.org`
  received HTTP 429 (Too Many Requests) at 19:15:29–19:15:30 UTC.
  This plugin uses the separate [buildSrc settings](../buildSrc/settings.gradle.kts),
  which were unchanged. The log does not report a Breed resolution failure.
- Run 50526719017 ended in failure at 19:15:37 UTC. Seven jobs passed,
  one failed, and five were skipped, including application deployment
  and smoke tests. The local Portal result remains valid. This run provides
  no result for the E2E test cases.
- Every push triggers [the branch workflow](https://github.com/doctor-smith/solawi-bid/actions/workflows/CI.yml?query=branch%3Afix%2Fsma-475-flaky-breed-alpha2).
  Check the documentation commit's run separately. It changes no build
  inputs, so its result can be compared with the first run above.
