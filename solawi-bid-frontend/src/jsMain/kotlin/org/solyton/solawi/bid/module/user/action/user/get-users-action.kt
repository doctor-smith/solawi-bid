package org.solyton.solawi.bid.module.user.action.user

import org.evoleq.compose.Markup
import org.evoleq.math.Reader
import org.evoleq.optics.storage.Action
import org.solyton.solawi.bid.module.permissions.data.Permissions
import org.solyton.solawi.bid.module.user.data.Application
import org.solyton.solawi.bid.module.user.data.api.GetUsers
import org.solyton.solawi.bid.module.user.data.api.ReadOrganizationUsers
import org.solyton.solawi.bid.module.user.data.api.Users
import org.solyton.solawi.bid.module.user.data.managed.ManagedUser
import org.solyton.solawi.bid.module.user.data.transform.toDomainType

const val GET_USERS = "GET_USERS"

@Markup
fun getUsers(nameSuffix: String = "") = Action<Application, GetUsers, Users>(
    name = "$GET_USERS.$nameSuffix",
    reader = Reader { _: Application -> GetUsers },
    endPoint = GetUsers::class,
    writer = {users: Users ->
        {app: Application ->
            app.copy(managedUsers = users.all.map{ managedUser ->
                val user = app.managedUsers.firstOrNull{it.id == managedUser.id}
                user ?: ManagedUser(
                    managedUser.id,
                    managedUser.username,
                    "",
                    managedUser.status.toDomainType(),
                    Permissions()
                )
            })}
    }
)

fun readOrganizationUsers(organizationId: String) = Action<Application, ReadOrganizationUsers, Users>(
    name = "READ_ORGANIZATION_USERS",
    reader = { ReadOrganizationUsers(listOf("organization" to organizationId)) },
    endPoint = ReadOrganizationUsers::class,
    writer = { users ->
        { application ->
            val cachedUsers = application.managedUsers.associateBy { it.id }
            val members = users.all.associate { member ->
                val status = member.status.toDomainType()
                val user = cachedUsers[member.id]?.copy(username = member.username, status = status)
                    ?: ManagedUser(member.id, member.username, "", status, Permissions())
                member.id to user
            }
            application.copy(managedUsers = (cachedUsers + members).values.toList())
        }
    }
)
