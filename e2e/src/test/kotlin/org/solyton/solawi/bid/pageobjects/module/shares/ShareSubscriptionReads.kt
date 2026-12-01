package org.solyton.solawi.bid.pageobjects.module.shares

import com.microsoft.playwright.Page
import com.microsoft.playwright.options.RequestOptions
import kotlinx.serialization.json.Json
import org.evoleq.ktorx.headers.Header
import org.evoleq.ktorx.result.Result
import org.evoleq.ktorx.result.ResultSerializer
import org.solyton.solawi.bid.application.api.solawiApi
import org.solyton.solawi.bid.module.shares.data.api.ShareSubscription
import org.solyton.solawi.bid.module.shares.data.api.ShareSubscriptionStatusHistories
import org.solyton.solawi.bid.module.shares.data.api.ShareSubscriptionStatusHistoryEntry
import org.solyton.solawi.bid.module.shares.data.api.ShareSubscriptions
import org.solyton.solawi.bid.module.shares.data.api.UpdateShareStatuses
import org.solyton.solawi.bid.waitForApi
import java.net.URI
import java.util.UUID

/** Read persisted state through the same authenticated Shares endpoints as the browser. */
class ShareSubscriptionReads(private val page: Page) {
    fun afterStatusChange(action: () -> Unit): Session {
        val response = page.waitForApi(
            solawiApi, UpdateShareStatuses::class,
            options = Page.WaitForResponseOptions().setTimeout(45_000.0),
            action = action
        )
        val request = response.request()
        return Session(
            page,
            URI.create(response.url()).resolve("."),
            requireNotNull(request.headerValue("Authorization")),
            requireNotNull(request.headerValue(Header.CONTEXT))
        )
    }

    class Session internal constructor(
        private val page: Page,
        private val endpoint: URI,
        private val authorization: String,
        private val context: String
    ) {
        fun subscriptions(providerId: String): Map<String, ShareSubscription> =
            get<ShareSubscriptions>("all?provider=${UUID.fromString(providerId)}")
                .all.associateBy { it.id }

        fun history(subscriptionIds: Set<String>): Map<String, List<ShareSubscriptionStatusHistoryEntry>> {
            val query = subscriptionIds.joinToString("&") { "share_subscription_id=${UUID.fromString(it)}" }
            return get<ShareSubscriptionStatusHistories>("history?$query")
                .all.associate { it.shareSubscriptionId.value to it.entries }
        }

        private inline fun <reified T : Any> get(path: String): T {
            val response = page.context().request().get(
                endpoint.resolve(path).toString(),
                RequestOptions.create()
                    .setHeader("Authorization", authorization)
                    .setHeader(Header.CONTEXT, context)
            )
            try {
                check(response.ok()) { "Reading Shares via $path returned HTTP ${response.status()}" }
                val result = Json.decodeFromString(ResultSerializer<T>(), response.text())
                check(result is Result.Success<T>) { "Reading Shares via $path failed" }
                return result.data
            } finally {
                response.dispose()
            }
        }
    }
}
