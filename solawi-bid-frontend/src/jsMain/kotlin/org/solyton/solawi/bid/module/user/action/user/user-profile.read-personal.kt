package org.solyton.solawi.bid.module.user.action.user

import io.ktor.http.HttpStatusCode
import org.evoleq.compose.Markup
import org.evoleq.math.Writer
import org.evoleq.optics.storage.Action
import org.evoleq.optics.storage.suffixed
import org.evoleq.optics.transform.times
import org.solyton.solawi.bid.module.user.data.Application
import org.solyton.solawi.bid.module.user.data.api.userprofile.ApiUserProfiles
import org.solyton.solawi.bid.module.user.data.api.userprofile.ReadUserProfiles
import org.solyton.solawi.bid.module.user.data.transform.toDomainType
import org.solyton.solawi.bid.module.user.data.user
import org.solyton.solawi.bid.module.user.service.user.userIdFromToken
import org.solyton.solawi.bid.module.values.UserId

const val READ_PERSONAL_USER_PROFILE = "READ_PERSONAL_USER_PROFILE"

@Markup
fun readPersonalUserProfile(userId: UserId, nameSuffix: String = "", ): Action<Application, ReadUserProfiles, ApiUserProfiles> = Action(
    name = READ_PERSONAL_USER_PROFILE.suffixed(nameSuffix),
    reader = {_: Application ->
        ReadUserProfiles(listOf(userId.value))
    },
    endPoint = ReadUserProfiles::class,
    writer = user * Writer { profiles: ApiUserProfiles ->
        { current ->
            if (current.userIdFromToken() != userId.value) current else current.copy(
                profile = profiles.all.firstOrNull()?.toDomainType(),
                personalProfileLoadedForUser = userId.value,
                personalProfileReadErrorForUser = null,
                personalProfileRequired = profiles.personalProfileRequired
            )
        }
    },
    onError = user * Writer { _: Pair<HttpStatusCode, String> ->
        { current ->
            if (current.userIdFromToken() != userId.value) current
            else current.copy(personalProfileReadErrorForUser = userId.value)
        }
    },
    failOnError = false
)
