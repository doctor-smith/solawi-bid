# SMA-648 · Herkunft der Infrastruktur

Grundlage ist [main vom 2. Dezember 2026](https://github.com/doctor-smith/solawi-bid/tree/8c83b23fb9dd82622c6109266e190e0bd3470ae2) vor diesem PR. Die Spalten zählen alle Zeilen einschließlich Kommentaren und Leerzeilen nach `git blame -w`. „Projekt“ fasst die drei bestätigten eigenen Autorenkennungen zusammen. „Fremd“ steht für unabhängig bezogene Dateien. Der letzte Pfad-Commit und die externen Ursprungscommits sind über `git show SHA -- Pfad` prüfbar. Die letzte Bearbeitung einer Zeile belegt weder alleinige Urheberschaft noch Schutzfähigkeit. Bei Kopien oder Umstellungen können ältere Beiträge fortwirken.

Die letzte Spalte vergleicht den Blob mit dem Stand von Kais letztem Beitrag `0e055e1d` vom 11. Juli 2025. „Neu“ bedeutet nur unter diesem Pfad damals nicht vorhanden. Das Datum bezeichnet keine Lizenzgrenze.

| Datei | Projekt | Kai | aiinhuu | Seitz | Fremd | Letzter Commit | Externe Zeilen aus | Seit Juli 2025 |
|---|---:|---:|---:|---:|---:|---|---|---|
| `.dockerignore` | 6 | 6 | 0 | 0 | 0 | d52cffa5 | f763e836 | geändert |
| `.githooks/pre-commit` | 14 | 0 | 0 | 0 | 0 | 6e41d151 | – | neu |
| `.github/actions/build-docker/action.yml` | 67 | 62 | 0 | 0 | 0 | 81febe4e | 79a70ed2, 85e6d25e, f763e836 | geändert |
| `.github/actions/deploy-application/action.yml` | 44 | 62 | 0 | 0 | 0 | 5c6c503b | 67336565 | geändert |
| `.github/actions/push-docker/action.yml` | 0 | 46 | 0 | 0 | 0 | f763e836 | f763e836 | gleich |
| `.github/workflows/CI.yml` | 844 | 80 | 5 | 0 | 0 | 5c6c503b | 0b1a7944, 1d589d17, 62ebf214, 79a70ed2, 7d47afc0, d649a03f, f763e836, f85ab354 | geändert |
| `.github/workflows/backup-database.yml` | 63 | 0 | 0 | 0 | 0 | dd3d7d99 | – | neu |
| `.github/workflows/build-e2e-runner-image.yml` | 141 | 0 | 0 | 0 | 0 | 5c6c503b | – | neu |
| `.github/workflows/build-gradle-base-image-frontend.yml` | 29 | 0 | 0 | 0 | 0 | 5360d7bd | – | neu |
| `.github/workflows/deploy_d_temp_test.yml` | 4 | 22 | 0 | 0 | 0 | 5dc89a76 | 67336565 | geändert |
| `.github/workflows/install-server.yml` | 0 | 25 | 0 | 0 | 0 | 8ee28f73 | 8ee28f73, f2657a96 | gleich |
| `.github/workflows/pr_ensure-pr-to-main.yml` | 44 | 0 | 0 | 0 | 0 | fcc8940e | – | neu |
| `.gitignore` | 49 | 0 | 0 | 0 | 0 | 5e24f9db | – | geändert |
| `build.gradle.kts` | 165 | 0 | 0 | 0 | 0 | 7698231a | – | geändert |
| `buildSrc/build.gradle.kts` | 45 | 0 | 0 | 0 | 0 | f9fa4ae9 | – | geändert |
| `buildSrc/settings.gradle.kts` | 21 | 0 | 0 | 0 | 0 | f9fa4ae9 | – | geändert |
| `buildSrc/src/main/java/Config.kt` | 13 | 0 | 0 | 0 | 0 | 28d110c7 | – | gleich |
| `buildSrc/src/main/kotlin/org/evoleq/api/documentation/extensions.kt` | 17 | 0 | 0 | 0 | 0 | 0c7a9cc8 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/api/documentation/generator.kt` | 103 | 0 | 0 | 0 | 0 | 80ee22e4 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/api/documentation/plugin.kt` | 43 | 0 | 0 | 0 | 0 | 0c7a9cc8 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/architecture/dependency/extension.kt` | 25 | 0 | 0 | 0 | 0 | 90a34d34 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/architecture/dependency/plugin.kt` | 68 | 0 | 0 | 0 | 0 | 90a34d34 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/architecture/dependency/task/computation/computation.kt` | 148 | 0 | 0 | 0 | 0 | 8425ebf4 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/architecture/dependency/task/computation/util.kt` | 43 | 0 | 0 | 0 | 0 | 90a34d34 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/architecture/dependency/task/data/data.kt` | 39 | 0 | 0 | 0 | 0 | 29ff2398 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/architecture/dependency/task/task.kt` | 249 | 0 | 0 | 0 | 0 | 8425ebf4 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/exposedx/migration/extensioin.kt` | 24 | 0 | 0 | 0 | 0 | 4b3534b3 | – | geändert |
| `buildSrc/src/main/kotlin/org/evoleq/exposedx/migration/generate-migration.kt` | 90 | 0 | 0 | 0 | 0 | bed10212 | – | geändert |
| `buildSrc/src/main/kotlin/org/evoleq/exposedx/migration/plugin.kt` | 94 | 0 | 0 | 0 | 0 | 4b3534b3 | – | geändert |
| `buildSrc/src/main/kotlin/org/evoleq/exposedx/migration/task.kt` | 79 | 0 | 0 | 0 | 0 | 4b3534b3 | – | geändert |
| `buildSrc/src/main/kotlin/org/evoleq/ktorx/config/gradle/update-configs.kt` | 45 | 0 | 0 | 0 | 0 | bf2b743d | – | geändert |
| `buildSrc/src/main/kotlin/org/evoleq/math/cat/gradle/dependencies.kt` | 102 | 0 | 0 | 0 | 0 | 28d110c7 | – | gleich |
| `buildSrc/src/main/kotlin/org/evoleq/math/cat/gradle/optics/manual/data.kt` | 47 | 0 | 0 | 0 | 0 | f9fa4ae9 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/math/cat/gradle/optics/manual/extension.kt` | 7 | 0 | 0 | 0 | 0 | f9fa4ae9 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/math/cat/gradle/optics/manual/generate-optics-dialog.kt` | 166 | 0 | 0 | 0 | 0 | f9fa4ae9 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/math/cat/gradle/optics/manual/generate-optics-from-existing-sources.kt` | 173 | 0 | 0 | 0 | 0 | f9fa4ae9 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/math/cat/gradle/optics/manual/plugin.kt` | 30 | 0 | 0 | 0 | 0 | f9fa4ae9 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/math/cat/gradle/optics/manual/render.kt` | 145 | 0 | 0 | 0 | 0 | f9fa4ae9 | – | neu |
| `buildSrc/src/main/kotlin/org/evoleq/shadow/gradle/universal-jar-name.kt` | 160 | 0 | 0 | 0 | 0 | bf2b743d | – | geändert |
| `detekt/detekt.yml` | 800 | 0 | 0 | 0 | 0 | f9b57313 | – | neu |
| `docker-compose.e2e.local.yml` | 61 | 0 | 0 | 0 | 0 | b8d21814 | – | neu |
| `docker-compose.e2e.yml` | 17 | 48 | 0 | 0 | 0 | f3ec9888 | f763e836, f85ab354 | geändert |
| `docker-compose.yml` | 29 | 53 | 0 | 0 | 0 | a139e5ab | 1d9c264d, 48f1c01e, 7684a633, f763e836 | geändert |
| `e2e/build.gradle.kts` | 288 | 0 | 28 | 0 | 0 | 3878e9d6 | 72184907, 7d47afc0 | neu |
| `e2e/src/test/resources/junit-platform.properties` | 4 | 0 | 0 | 0 | 0 | 6dc730f9 | – | neu |
| `evoleq/build.gradle.kts` | 271 | 0 | 0 | 0 | 0 | db4a4e06 | – | neu |
| `gradle.properties` | 8 | 0 | 0 | 0 | 0 | 7f28391f | – | geändert |
| `gradle/libs.versions.toml` | 104 | 0 | 0 | 0 | 0 | f3ec9888 | – | geändert |
| `gradle/wrapper/gradle-wrapper.jar` | – | – | – | – | Binärdatei | 234f24b1 | Gradle | geändert |
| `gradle/wrapper/gradle-wrapper.properties` | 0 | 0 | 0 | 0 | 7 | 10afdab8 | – | geändert |
| `gradlew` | 0 | 0 | 0 | 0 | 251 | 234f24b1 | – | geändert |
| `gradlew.bat` | 0 | 0 | 0 | 0 | 94 | 234f24b1 | – | geändert |
| `infrastructure/ansible/backup-database.requirements.yml` | 2 | 0 | 0 | 0 | 0 | b68e5436 | – | neu |
| `infrastructure/ansible/backup-database.yml` | 35 | 0 | 0 | 0 | 0 | b68e5436 | – | neu |
| `infrastructure/ansible/deploy-application.requirements.yml` | 0 | 2 | 0 | 0 | 0 | 08e9672c | 08e9672c | gleich |
| `infrastructure/ansible/deploy-application.yml` | 161 | 119 | 0 | 0 | 0 | e150fb25 | 08e9672c, 67336565, 85e6d25e, a1bcd46c, a1fa7368, d649a03f | geändert |
| `infrastructure/ansible/install-server.requirements.yml` | 0 | 6 | 0 | 0 | 0 | 888362f7 | 08e9672c, 888362f7 | gleich |
| `infrastructure/ansible/install-server.yml` | 4 | 56 | 0 | 0 | 0 | eaa13565 | 08e9672c, 888362f7, a1bcd46c | geändert |
| `infrastructure/ansible/tests/test_secret_handoff.py` | 202 | 0 | 0 | 0 | 0 | 852101c2 | – | neu |
| `infrastructure/apache/httpd.conf` | 0 | 0 | 31 | 0 | 0 | 005d54f6 | 005d54f6 | neu |
| `infrastructure/database/setup.sql` | 0 | 6 | 0 | 0 | 0 | 7684a633 | 7684a633 | gleich |
| `infrastructure/docker/Dockerfile-Backend` | 73 | 10 | 0 | 0 | 0 | d52cffa5 | 7684a633 | geändert |
| `infrastructure/docker/Dockerfile-E2E-Runner` | 96 | 0 | 0 | 0 | 0 | 927a5ea7 | – | neu |
| `infrastructure/docker/Dockerfile-Frontend` | 70 | 13 | 0 | 0 | 0 | db4a4e06 | 1d9c264d, 7684a633, 85e6d25e, f85ab354 | geändert |
| `infrastructure/docker/Dockerfile-Frontend-Base` | 29 | 0 | 0 | 0 | 0 | 9a05af57 | – | neu |
| `infrastructure/nginx/default.conf` | 8 | 14 | 0 | 0 | 0 | dbe48451 | 85e6d25e, f85ab354 | geändert |
| `local.properties.dist` | 21 | 0 | 0 | 0 | 0 | 0cc3c321 | – | neu |
| `script/clean-dbeaver-dump.sh` | 24 | 0 | 0 | 0 | 0 | fcc8940e | – | neu |
| `script/determine-version.sh` | 15 | 0 | 0 | 0 | 0 | 9288386c | – | neu |
| `script/e2e-local.sh` | 300 | 0 | 0 | 0 | 0 | ad50f8ea | – | neu |
| `script/migrate.sh` | 4 | 0 | 0 | 0 | 0 | 28d110c7 | – | gleich |
| `settings.gradle.kts` | 34 | 0 | 2 | 0 | 0 | f76c5b59 | 72184907 | geändert |
| `settings.gradle.kts.backend` | 30 | 0 | 0 | 0 | 0 | 4c8a830d | – | neu |
| `settings.gradle.kts.frontend` | 30 | 0 | 0 | 0 | 0 | 4c8a830d | – | neu |
| `solawi-bid-api-data/build.gradle.kts` | 202 | 0 | 0 | 0 | 0 | 5d4b0509 | – | geändert |
| `solawi-bid-backend/.env.dist` | 26 | 0 | 0 | 0 | 0 | fb4da595 | – | geändert |
| `solawi-bid-backend/.env.e2e.dist` | 29 | 0 | 0 | 0 | 0 | a139e5ab | – | neu |
| `solawi-bid-backend/build.gradle.kts` | 343 | 0 | 0 | 0 | 0 | 921645d8 | – | geändert |
| `solawi-bid-backend/src/main/resources/application.conf` | 52 | 0 | 0 | 0 | 0 | 9e39ea17 | – | geändert |
| `solawi-bid-backend/src/main/resources/application.env.conf` | 12 | 41 | 0 | 0 | 0 | 9e39ea17 | 7684a633 | geändert |
| `solawi-bid-backend/src/main/resources/wait-for-it.sh` | 0 | 0 | 0 | 0 | 182 | bf2b743d | – | geändert |
| `solawi-bid-backend/src/test/resources/application.api.test.conf` | 55 | 0 | 0 | 0 | 0 | c0f8b42c | – | geändert |
| `solawi-bid-backend/src/test/resources/application.module.api.test.conf` | 52 | 0 | 0 | 0 | 0 | c0f8b42c | – | neu |
| `solawi-bid-backend/src/test/resources/authentication.api.test.conf` | 52 | 0 | 0 | 0 | 0 | c0f8b42c | – | geändert |
| `solawi-bid-backend/src/test/resources/bid.api.test.conf` | 52 | 0 | 0 | 0 | 0 | c0f8b42c | – | geändert |
| `solawi-bid-backend/src/test/resources/usermanagement.api.test.conf` | 53 | 0 | 0 | 0 | 0 | 19ff5690 | – | neu |
| `solawi-bid-frontend/.env.dist` | 5 | 0 | 0 | 0 | 0 | bf2b743d | – | geändert |
| `solawi-bid-frontend/build.gradle.kts` | 359 | 0 | 0 | 1 | 0 | db4a4e06 | 98c6b2d0 | geändert |
| `solawi-bid-frontend/src/jsMain/kotlin/org/solyton/solawi/bid/application/data/env/service.kt` | 55 | 33 | 0 | 0 | 0 | 5cf140d6 | 1d9c264d | geändert |
| `solawi-bid-frontend/src/main/resources/config.json` | 2 | 5 | 0 | 0 | 0 | ed0577df | 1d9c264d, 48f1c01e | gleich |
| `solawi-bid-frontend/src/main/resources/config.json.template` | 1 | 6 | 0 | 0 | 0 | 2073f85b | 1d9c264d | gleich |
| `solawi-bid-frontend/webpack.config.d/bundle-analyzer.js` | 12 | 0 | 0 | 0 | 0 | dbe48451 | – | neu |
| `solawi-bid-frontend/webpack.config.d/cache-busting.js` | 23 | 0 | 0 | 0 | 0 | 06067a02 | – | neu |
| `solawi-bid-frontend/webpack.config.d/devServerConfig.js` | 37 | 0 | 0 | 0 | 0 | c8c45493 | – | geändert |
| `solawi-bid-frontend/webpack.config.d/environment.js` | 34 | 0 | 0 | 0 | 0 | af062064 | – | geändert |
| `solawi-bid-frontend/webpack.config.d/html.js` | 31 | 0 | 0 | 0 | 0 | dbe48451 | – | neu |
| `solawi-bid-frontend/webpack.config.d/split-chunks.js` | 42 | 0 | 0 | 0 | 0 | dbe48451 | – | neu |

## Einordnung für den Entwurf

- **CI**. Die heutige Pipeline umfasst insbesondere spätere Änderungen an Image-Auswahl, Bereitstellung und Smoke-Tests (u. a. `e150fb25`, `852101c2`). 844 von 929 Zeilen gehen zuletzt auf das Projekt zurück. Von fünf aiinhuu-Zeilen sind drei leer. Die beiden Schrittbezeichnungen stehen in den Ausgangszeilen 504 und 564. Apache-Anteile bleiben ausgenommen. § 7(b) erfasst nur berechtigte eigene Teile.
- **Deployment**. Push-Action und Installationsworkflow sind noch bytegleich mit Juli 2025. Bei der Deploy-Action stammen 62 von 106 Zeilen von Kai, im Deploy-Playbook 119 von 280. Die Dockerfiles für Frontend und Backend wurden dagegen weitgehend überarbeitet. Auch dort verbleiben frühere Teile. Die Verteilung rechtfertigt keine pauschale Neuzuordnung.
- **Konfiguration**. Kais `1d9c264d` brachte die Konfiguration zur Laufzeit. 33 Zeilen in `application/data/env/service.kt` bleiben ihm zugeordnet. aiinhuus Portänderung (`7d47afc0`) und Kommakorrektur (`3b649859`) sind im aktuellen Ergebnis erkennbar, auch wenn Git spätere Bearbeitungen zeigt. Für Apache HTTPD stammen alle 31 Zeilen aus `005d54f6`. Die Konfiguration bleibt erhalten.
- **Abgrenzung**. Für neue eigene Beiträge gilt verzeichnisunabhängig AGPLv3-only, soweit nicht ausdrücklich anders lizenziert. [COMPONENTS.md](../../COMPONENTS.md) dokumentiert unveränderte Apache-Dateistände und die Herkunft übernommener Anteile mit Zeilenbezug auf `0204c474`. Die Tabelle oben bezieht sich auf den früheren Stand `8c83b23f`. Bei gemischten Dateien gelten die ursprünglichen Bedingungen für die übernommenen Anteile weiter. Die Zusatzbedingung gilt ausschließlich im Umfang von [ATTRIBUTION.md](../../ATTRIBUTION.md). Für bereits erteilte Apache-Rechte gibt es keinen rückwirkenden Stichtag.
- **Drittmaterial**. Der Gradle Wrapper ist separat zu behandeln. Die Herkunft von Skripten ist unabhängig vom Eincheckenden zu prüfen. Für wait-for-it stimmt SHA-256 `b7a04f38de1e51e7455ecf63151c8c7e405bd2d45a2d4e16f6419db737a125d6` mit dem Original überein. Siehe [Drittanbieterhinweise](../../THIRD_PARTY_NOTICES.md). Images, Actions und aufgelöste Pakete erfordern eine gesonderte Prüfung des ausgelieferten Artefakts.
