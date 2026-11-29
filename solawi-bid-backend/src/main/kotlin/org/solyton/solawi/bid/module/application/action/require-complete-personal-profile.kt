package org.solyton.solawi.bid.module.application.action

import org.evoleq.exposedx.transaction.resultTransaction
import org.evoleq.ktorx.Contextual
import org.evoleq.ktorx.DbAction
import org.evoleq.ktorx.KlAction
import org.evoleq.ktorx.result.Result
import org.evoleq.ktorx.result.bindSuspend
import org.evoleq.math.MathDsl
import org.evoleq.math.x
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.Transaction
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import org.solyton.solawi.bid.module.permission.PermissionException
import org.solyton.solawi.bid.module.permission.schema.ContextEntity
import org.solyton.solawi.bid.module.permission.schema.ContextsTable
import org.solyton.solawi.bid.module.permission.schema.RoleEntity
import org.solyton.solawi.bid.module.permission.schema.RolesTable
import org.solyton.solawi.bid.module.permission.schema.UserRoleContext
import org.solyton.solawi.bid.module.user.data.api.userprofile.isComplete
import org.solyton.solawi.bid.module.user.data.toApiType
import org.solyton.solawi.bid.module.user.schema.UserProfileEntity
import org.solyton.solawi.bid.module.user.schema.UserProfilesTable
import java.util.UUID

private const val PLATFORM_APPLICATION_ROOT = "APPLICATION"

internal fun Transaction.isPlatformOwner(userId: UUID): Boolean {
    val applicationRoot = ContextEntity.find {
        (ContextsTable.name eq PLATFORM_APPLICATION_ROOT) and (ContextsTable.rootId eq null)
    }.firstOrNull()
    val ownerRole = RoleEntity.find { RolesTable.name eq "OWNER" }.firstOrNull()
    if (applicationRoot == null || ownerRole == null) return false

    return !UserRoleContext.selectAll().where {
        (UserRoleContext.userId eq userId) and
            (UserRoleContext.roleId eq ownerRole.id) and
            (UserRoleContext.contextId eq applicationRoot.id)
    }.empty()
}

internal fun Transaction.isPersonalProfileRequirementSatisfied(userId: UUID): Boolean {
    if (isPlatformOwner(userId)) return true

    val profile = UserProfileEntity.find { UserProfilesTable.userId eq userId }.firstOrNull()
    return profile?.toApiType(this)?.isComplete() == true
}

@MathDsl
@Suppress("FunctionName")
fun <T> RequireCompletePersonalProfile(): KlAction<Result<Contextual<T>>, Result<Contextual<T>>> = KlAction { result ->
    DbAction { database ->
        result bindSuspend { contextual ->
            resultTransaction(database) {
                if (!isPersonalProfileRequirementSatisfied(contextual.userId)) throw PermissionException.AccessDenied
                contextual
            }
        } x database
    }
}
