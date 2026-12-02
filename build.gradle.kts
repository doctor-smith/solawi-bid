allprojects {
    repositories {
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
        google()
        // Keep preview repositories from intercepting AndroidX and stable artifacts.
        maven("https://maven.pkg.jetbrains.space/public/p/ktor/eap") {
            content { includeGroupByRegex("io[.]ktor([.].*)?") }
        }
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev") {
            content { includeGroupByRegex("org[.]jetbrains[.]compose([.].*)?") }
        }
        mavenLocal()
    }
}

plugins{
    alias(libs.plugins.android) apply false
    alias(libs.plugins.jvm) apply false
    alias(libs.plugins.serialization) apply false
    alias(libs.plugins.mpp) apply false
    alias(libs.plugins.ktor) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.shadow) apply false
    alias(libs.plugins.evoleq.exposedx.migrations) apply false
    alias(libs.plugins.evoleq.api.doc) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.evoleq.fp.axioms) apply false
}

tasks.register("detektAll") {
    group = "verification"
    description = "Runs all detekt tasks in all projects"

    val detektTasks = listOf("detekt", "detektMain", "detektTest",
        "detektJs" , "detektJsMain", "detektJsTest",
        "detektJvm" , "detektJvmMain", "detektJvmTest",
    )

    dependsOn(
        rootProject.allprojects.flatMap { project ->
            project.tasks.matching {
                if(it.name in detektTasks){ println("${project.name}:${it.name}")}
                it.name in detektTasks
            }
        }
    )
}

tasks.register("analyseDependencies") {
    group = "architect"
    description = "Analyse all dependencies and generate reports"

    // Sammelt alle relevanten Tasks aus allen Projekten
    val analyserTasks = rootProject.allprojects.flatMap { project ->
        project.tasks.matching {
            it.name.endsWith("DependencyAnalyser") || it.name.endsWith("HasCyclicDependencies")
        }
    }

    // Macht diese Tasks zu Abhängigkeiten für den Wrapper-Task
    dependsOn(analyserTasks)

    doLast {
        println("✅ All dependency analysis tasks were triggered.")
        println("Wrapper task depends on ${analyserTasks.size} tasks.")
    }
}
