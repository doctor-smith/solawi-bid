package org.solyton.solawi.bid.application.ui.component

import kotlin.test.Test
import kotlin.test.assertEquals

class SourceLinksTest {
    private val repo = "https://github.com/doctor-smith/solawi-bid"
    private val fe = "a".repeat(40)
    private val be = "b".repeat(40)

    @Test
    fun matchingVersionsShareOneLink() {
        assertEquals(listOf("Quellcode dieser Version" to "$repo/tree/$fe"), sourceLinks(fe, fe.uppercase()))
    }

    @Test
    fun independentVersionsKeepBothLinks() {
        assertEquals(listOf("$repo/tree/$fe", "$repo/tree/$be"), sourceLinks(fe, be).map { it.second })
    }

    @Test
    fun unknownRevisionsNeverBecomeVersionLinks() {
        for (bad in listOf("", "unknown", "main", "0".repeat(40), "../foo", fe.take(7))) {
            assertEquals(repo, sourceLinks(bad, bad).single().second)
            assertEquals("Quellcode Backend" to "$repo/tree/$be", sourceLinks(bad, be).single())
            assertEquals("Quellcode Frontend" to "$repo/tree/$fe", sourceLinks(fe, bad).single())
        }
    }
}
