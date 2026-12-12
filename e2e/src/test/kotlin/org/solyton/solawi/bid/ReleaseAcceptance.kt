package org.solyton.solawi.bid

import org.junit.jupiter.api.Tag

enum class ReleasePriority { P0, P1, P2 }

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@Tag("release-acceptance")
annotation class ReleaseAcceptance(
    val id: String,
    val priority: ReleasePriority,
    val modules: Array<String>,
    val alwaysRun: Boolean = false
)
