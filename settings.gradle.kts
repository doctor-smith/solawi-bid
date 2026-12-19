rootProject.name = "solawi-bid"


include(":evoleq")
include(":solawi-bid-frontend")
include(":solawi-bid-database")
include(":solawi-bid-api-data")
include(":solawi-bid-backend")
include("e2e")

pluginManagement {


    repositories {
        gradlePluginPortal()
        maven { url = uri("https://jitpack.io") }
        google()
        mavenLocal()
        maven("https://maven.pkg.github.com/evoleq/breed") {
            content {
                includeGroup("org.evoleq.bees.n.drones")
                includeGroup("org.evoleq.breed")
            }
            credentials {
                username = providers.gradleProperty("breedPackagesUser").orNull
                password = providers.gradleProperty("breedPackagesToken").orNull
            }
        }
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
        maven ("https://maven.pkg.jetbrains.space/public/p/ktor/eap")
    }

    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "org.evoleq.fp-axioms-plugin") {
                // ...leite Gradle auf das JitPack-Artefakt des Untermoduls um
                // Format: com.github.<USER>.<REPO>:<SUBMODULE>:<VERSION>
                useModule("com.github.evoleq.fp-axioms:fp-axioms-plugin:${requested.version}")
            }
        }
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
