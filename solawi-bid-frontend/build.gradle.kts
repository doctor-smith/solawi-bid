import org.jetbrains.kotlin.gradle.targets.js.ir.DefaultIncrementalSyncTask
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootExtension

plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.mpp)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.serialization)
    alias(libs.plugins.evoleq.architecture.dependency)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
    alias(libs.plugins.ksp)
    alias(libs.plugins.evoleq.fp.axioms)
}

repositories {
    mavenCentral()
    maven("https://maven.pkg.jetbrains.space/public/p/compose/dev") {
        content { includeGroupByRegex("org[.]jetbrains[.]compose([.].*)?") }
    }
    maven("https://maven.pkg.jetbrains.space/kotlin/p/kotlin/dev") {
        content { includeGroupByRegex("org[.]jetbrains[.]kotlin([.].*)?") }
    }
    maven("https://maven.pkg.jetbrains.space/public/p/ktor/eap") {
        content { includeGroupByRegex("io[.]ktor([.].*)?") }
    }
    google()
    mavenLocal()
}

group = libs.versions.solytonGroup
version = libs.versions.solawi.get()

kotlin {
    js(IR) {
        browser{
            testTask {
                useKarma {
                    useChromeHeadlessNoSandbox()
                }
            }
        }
        binaries.executable()
    }

    androidTarget {

    }

    targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinAndroidTarget> {
        compilations.all {
            kotlinOptions {
                jvmTarget = "1.8"
            }
        }
    }

    sourceSets {
        val jsMain by getting {
            kotlin.srcDir("src/jsMain/kotlin")
            resources.srcDir("src/main/resources")

            dependencies {
                // kotlin coroutines
                implementation(libs.kotlinx.coroutines.core)

                // ktor client
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.js)
                implementation(libs.ktor.http)
                implementation(libs.ktor.http.cio)

                // own dependencies
                api(project(":solawi-bid-api-data"))
                api(project(":evoleq"))

                // Serialization
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.ktor.client.serialization)

                // dotenv
                implementation(npm("dotenv", "16.0.1"))

                // compose
                implementation(compose.html.core)
                implementation(compose.runtime)

                // qr todo "Add dependency to lib, if possible"
                implementation(npm("qrcode", "1.5.1"))

                // Cache busting
                implementation(devNpm("html-webpack-plugin", "5.6.0"))

                // bundle-analyzer
                implementation(devNpm("webpack-bundle-analyzer", "4.10.2"))
            }
        }

        val jsTest by getting {
            kotlin.srcDir("src/jsTest/kotlin")
            resources.srcDir("src/main/resources")
            resources.exclude("index.html")

            dependencies {
                implementation(libs.kotlinx.coroutines.core)
                implementation(kotlin("test-js"))
                implementation(compose.html.testUtils)
                implementation(libs.ktor.client.mock) // Ktor Client Mock)
            }
        }

        val commonMain by getting {
            kotlin.srcDir("src/commonMain/kotlin")
            dependencies {
                // kotlin coroutines
                implementation(libs.kotlinx.coroutines.core)

                // compose
                implementation(compose.runtime)

                // datetime
                implementation(libs.kotlinx.datetime)

                // ktor client
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.http)
                implementation(libs.ktor.http.cio)

                // own dependencies
                implementation(project(":solawi-bid-api-data"))
                implementation(project(":evoleq"))
                // Serialization
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.ktor.client.serialization)
            }


        }
        val commonTest by getting {
            kotlin.srcDir("src/commonTest/kotlin")
            dependencies {
                implementation(libs.kotlinx.coroutines.core)
                implementation(kotlin("test"))
            }
        }

        val androidMain by getting{
            kotlin.srcDir("src/androidMain/kotlin")
            dependencies {
                // kotlin coroutines
                implementation(libs.kotlinx.coroutines.core)

                // compose
                val composeBom = platform("androidx.compose:compose-bom:2024.10.00")
                implementation(composeBom)
                implementation("androidx.activity:activity-compose")
                implementation("androidx.compose.ui:ui")
                implementation("androidx.compose.material3:material3")

                // datetime
                implementation(libs.kotlinx.datetime)

                // ktor client
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.android)
                implementation(libs.ktor.http)
                implementation(libs.ktor.http.cio)

                // own dependencies
                implementation(project(":solawi-bid-api-data"))
                implementation(project(":evoleq"))
                // Serialization
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.ktor.client.serialization)
            }
        }
        val androidUnitTest by getting {
            kotlin.srcDir("src/androidUnitTest/kotlin")
            dependencies {
                implementation(libs.kotlinx.coroutines.core)
                implementation(kotlin("test"))
            }
        }
    }
}
android {
    namespace = "org.solyton.solawi.bid"
    compileSdk = 36

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.6.0"
    }
}

/*
optics{
    sourceSet = "jsMain"
    defaultPackage = "org.solyton.solawi.bid.data"
}

 */

tasks.withType<Test> {
    reports {
        junitXml.required = true
        html.required = true
    }
}

tasks.withType<Test>().configureEach {
    // Wenn CI-Property gesetzt ist, ignoriere Failures
    ignoreFailures = project.findProperty("ignoreFailuresInTests")?.toString()?.toBoolean() ?: false
}



/*
tasks.matching { it.name == "jsBrowserTest" }.configureEach {
    // verhindert parallele Ausführung dieses Tasks mit anderen Tasks
    usesService(
        gradle.sharedServices.registerIfAbsent(
            "jsBrowserTestLock",
            BuildService::class.java // as Class<BuildService<BuildServiceParameters.None>>
        ) {})
}

 */


compose {
    web{ }
    android {  }
}

// a temporary workaround for a bug in jsRun invocation - see https://youtrack.jetbrains.com/issue/KT-48273
afterEvaluate {
    rootProject.extensions.configure<NodeJsRootExtension> {
        nodeVersion = "20.0.0"//""16.0.0"
        versions.webpack.version = "5.75.0"
        versions.webpackDevServer.version = "4.10.0"//"4.0.0"
        versions.webpackCli.version = "5.1.0"//""4.10.0"
    }
}

detekt {
    toolVersion = libs.versions.detekt.get()
    config.setFrom( files("$rootDir/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    allRules = false
}
tasks.named<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>("detektBaselineJsMain") {
    baseline.set(file("detekt/detekt-baseline-js-main.xml"))
}
tasks.named<io.gitlab.arturbosch.detekt.Detekt>("detektJsMain") {
    baseline.set(file("detekt/detekt-baseline-js-main.xml"))
}

tasks.named<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>("detektBaselineJsTest") {
    baseline.set(file("detekt/detekt-baseline-js-test.xml"))
}
tasks.named<io.gitlab.arturbosch.detekt.Detekt>("detektJsTest") {
    baseline.set(file("detekt/detekt-baseline-js-test.xml"))
}

tasks.named<DefaultIncrementalSyncTask>("jsDevelopmentExecutableCompileSync") {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    doFirst {
        if (destinationDirectory.get().exists()) {
            destinationDirectory.get().deleteRecursively()
        }
    }
}

tasks.named<DefaultIncrementalSyncTask>("jsProductionExecutableCompileSync") {
    // 1. Prevents conflicts when the same file comes from multiple sources
    duplicatesStrategy = DuplicatesStrategy.INCLUDE

    // 2. Deletes the target directory before syncing.
    // This solves the file permission issues (chmod)
    // since all files are written fresh.
    doFirst {
        if (destinationDirectory.get().exists()) {
            destinationDirectory.get().deleteRecursively()
        }
    }
}

tasks.withType<Copy>().configureEach {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
}

tasks.named<Copy>("jsBrowserDistribution") {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE

    from(rootDir) {
        include("LICENSE", "ATTRIBUTION.md", "COMPONENTS.md", "THIRD_PARTY_NOTICES.md")
        include("LICENSES/*.txt", "third-party/licenses/*.txt")
        into("licenses")
    }
    from("src/main/resources") {
        include("config.json.template", "config.json")
    }
    into(layout.buildDirectory.dir("dist/js/productionExecutable"))

    doFirst {
        delete(fileTree(layout.buildDirectory.dir("dist/js/productionExecutable")) {
            include("*.js", "*.js.map", "*.js.LICENSE.txt")
        })
    }
}

dependencyAnalyser {
    analyse("frontend") {
        domain = "org.solyton.solawi.bid"
        sourceSet = "jsMain"
        modules = setOf(
            "application",
            "authentication",
            "banking",
            "bid",
            "context",
            "control",
            "cookie",
            "dialog",
            "distribution",
            "error",
            "i18n",
            "list",
            "loading",
            "localstorage",
            "logo",
            "mobile",
            "modal",
            "navbar",
            "page",
            "pagination",
            "permissions",
            "process",
            "qrcode",
            "search",
            "separator",
            "shares",
            "statistics",
            "style",
            "user",
        )
        checkCyclesBeforeBuild = true
    }
}
