package org.solyton.solawi.bid.application.ui.component

import kotlinx.browser.document
import org.w3c.dom.HTMLAnchorElement

private const val SOURCE_REPOSITORY = "https://github.com/doctor-smith/solawi-bid"
private val fullCommit = Regex("[0-9a-fA-F]{40}")

internal fun sourceLinks(frontend: String, backend: String): List<Pair<String, String>> {
    fun revision(value: String) = value.takeIf {
        fullCommit.matches(it) && it.any { digit -> digit != '0' }
    }?.lowercase()?.let { "$SOURCE_REPOSITORY/tree/$it" }

    val client = revision(frontend)
    val server = revision(backend)
    return when {
        client == null && server == null -> listOf("Quellcode · Originalprojekt" to SOURCE_REPOSITORY)
        client == server -> listOf("Quellcode dieser Version" to requireNotNull(client))
        else -> listOfNotNull(
            client?.let { "Quellcode Frontend" to it },
            server?.let { "Quellcode Backend" to it }
        )
    }
}

internal fun displaySourceLinks(frontend: String, backend: String) {
    val container = document.getElementById("source-links") ?: return
    container.textContent = ""
    sourceLinks(frontend, backend).forEachIndexed { index, (label, url) ->
        if (index > 0) container.appendChild(document.createTextNode(" · "))
        val link = document.createElement("a") as HTMLAnchorElement
        link.href = url
        link.textContent = label
        container.appendChild(link)
    }
}
