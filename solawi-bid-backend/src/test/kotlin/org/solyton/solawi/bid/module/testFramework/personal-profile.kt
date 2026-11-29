package org.solyton.solawi.bid.module.testFramework

import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import org.evoleq.ktorx.headers.Header
import org.solyton.solawi.bid.module.user.data.api.userprofile.CreateAddress
import org.solyton.solawi.bid.module.user.data.api.userprofile.CreateUserProfile
import org.solyton.solawi.bid.module.values.Firstname
import org.solyton.solawi.bid.module.values.Lastname
import org.solyton.solawi.bid.module.values.UserId
import kotlin.test.assertEquals

suspend fun ApplicationTestBuilder.createCompletePersonalProfile(username: String, accessToken: String, contextId: String) {
    val userId = client.getUserId(username)
    val profile = CreateUserProfile(
        userId = UserId(userId),
        firstname = Firstname("Test"),
        lastname = Lastname("User"),
        title = null,
        phoneNumber = null,
        phoneNumber1 = null,
        address = CreateAddress(
            recipientName = "Test User",
            organizationName = null,
            addressLine1 = "Test Street 1",
            addressLine2 = "",
            city = "Test City",
            stateOrProvince = "Test Region",
            postalCode = "12345",
            countryCode = "DE"
        )
    )

    val response = client.post("users/profiles/create") {
        header(HttpHeaders.ContentType, ContentType.Application.Json)
        header(HttpHeaders.Authorization, "Bearer $accessToken")
        header(Header.CONTEXT, contextId)
        setBody(Json.encodeToString(CreateUserProfile.serializer(), profile))
    }

    assertEquals(HttpStatusCode.OK, response.status)
}
