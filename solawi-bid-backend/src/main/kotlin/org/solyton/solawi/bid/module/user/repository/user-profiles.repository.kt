package org.solyton.solawi.bid.module.user.repository

import org.jetbrains.exposed.sql.Transaction
import org.jetbrains.exposed.sql.and
import org.joda.time.DateTime
import org.solyton.solawi.bid.module.permission.PermissionException
import org.solyton.solawi.bid.module.user.data.api.userprofile.CreateUserProfile
import org.solyton.solawi.bid.module.user.data.api.userprofile.UpdateUserProfile
import org.solyton.solawi.bid.module.user.exception.UserManagementException
import org.solyton.solawi.bid.module.user.schema.UserProfileEntity
import org.solyton.solawi.bid.module.user.schema.UserProfilesTable
import org.solyton.solawi.bid.module.user.service.validateUserExists
import org.solyton.solawil.bid.module.bid.data.api.toUUID
import java.util.*

fun Transaction.createUserProfile(
    data: CreateUserProfile,
    creatorId: UUID
): UserProfileEntity {
    val user = validateUserExists(data.userId.toUUID())
    val profile = UserProfileEntity.new {
        createdBy = creatorId
        this.user = user
        firstName = data.firstname.value
        lastName = data.lastname.value
        title = data.title?.value
        phoneNumber = data.phoneNumber?.value
        phoneNumber1 = data.phoneNumber1?.value ?: phoneNumber1
    }

    val address = createAddress(
        recipientName = data.lastname.value,
        organizationName = data.address.organizationName,
        addressLine1 = data.address.addressLine1,
        addressLine2 = data.address.addressLine2,
        city = data.address.city,
        stateOrProvince = data.address.stateOrProvince,
        postalCode = data.address.postalCode,
        countryCode = data.address.countryCode,
        creator = creatorId
    )
    address.userProfile = profile

    return profile
}

fun Transaction.updateUserProfile(
    data: UpdateUserProfile,
    modifierId: UUID
): UserProfileEntity {
    val userProfile = UserProfileEntity.find {
        (UserProfilesTable.id eq data.userProfileId.toUUID()) and (UserProfilesTable.userId eq data.userId.toUUID())
    }.firstOrNull() ?: throw PermissionException.AccessDenied

    val addresses = data.addresses.map { UUID.fromString(it.id) to it }
    val profileAddressIds = userProfile.addresses.map { it.id.value }.toSet()
    if (addresses.any { (id, _) -> id !in profileAddressIds }) throw PermissionException.AccessDenied
    if (data.newAddress != null && profileAddressIds.isNotEmpty()) throw PermissionException.AccessDenied

    val changes = booleanArrayOf(
        data.title?.value != userProfile.title,
        data.phoneNumber?.value != userProfile.phoneNumber,
        data.phoneNumber1?.value != userProfile.phoneNumber1,
        data.firstname.value != userProfile.firstName,
        data.lastname.value != userProfile.lastName,
        data.newAddress != null
    )

    addresses.forEach { (addressId, address) -> updateAddress(
        addressId,
        address.recipientName,
        address.organizationName,
        address.addressLine1,
        address.addressLine2,
        address.city,
        address.stateOrProvince,
        address.postalCode,
        address.countryCode,
        modifierId
    )}

    data.newAddress?.let { address ->
        createAddress(
            recipientName = address.recipientName,
            organizationName = address.organizationName,
            addressLine1 = address.addressLine1,
            addressLine2 = address.addressLine2,
            city = address.city,
            stateOrProvince = address.stateOrProvince,
            postalCode = address.postalCode,
            countryCode = address.countryCode,
            creator = modifierId
        ).userProfile = userProfile
    }

    return userProfile.apply {
        title = data.title?.value ?: title
        phoneNumber = data.phoneNumber?.value ?: phoneNumber
        phoneNumber1 = data.phoneNumber1?.value ?: phoneNumber1
        firstName = data.firstname.value
        lastName = data.lastname.value
        if(changes.any { it }) {
            modifiedBy = modifierId
            modifiedAt = DateTime.now()
        }
    }
}

@Suppress("UNUSED_PARAMETER")
fun Transaction.deleteUserProfile(profile: UserProfileEntity) {
    TODO("implement")
}

fun Transaction.validatedUserProfile(userProfileId: UUID): UserProfileEntity = UserProfileEntity.find {
    UserProfilesTable.id eq userProfileId
}.firstOrNull() ?: throw UserManagementException.NoSuchUserProfile("$userProfileId")
