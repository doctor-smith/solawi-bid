package org.solyton.solawi.bid.module.bid.action.db

import io.ktor.util.*
import kotlinx.datetime.LocalDateTime
import org.evoleq.exposedx.joda.toJoda
import org.evoleq.exposedx.transaction.resultTransaction
import org.evoleq.ktorx.Contextual
import org.evoleq.ktorx.DbAction
import org.evoleq.ktorx.KlAction
import org.evoleq.ktorx.map
import org.evoleq.ktorx.result.Result
import org.evoleq.ktorx.result.bindSuspend
import org.evoleq.math.MathDsl
import org.evoleq.math.x
import org.evoleq.uuid.UUID_ZERO
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.joda.time.DateTime
import org.solyton.solawi.bid.module.application.exception.ApplicationException
import org.solyton.solawi.bid.module.application.schema.ApplicationEntity
import org.solyton.solawi.bid.module.application.schema.ApplicationsTable
import org.solyton.solawi.bid.module.application.schema.OrganizationApplicationContextEntity
import org.solyton.solawi.bid.module.application.schema.OrganizationApplicationContextsTable
import org.solyton.solawi.bid.module.bid.data.api.*
import org.solyton.solawi.bid.module.bid.data.toApiType
import org.solyton.solawi.bid.module.bid.exception.BidRoundException
import org.solyton.solawi.bid.module.bid.schema.*
import org.solyton.solawi.bid.module.bid.schema.Auctions
import org.solyton.solawi.bid.module.bid.service.addUserAsOwnerToContext
import org.solyton.solawi.bid.module.bid.service.cloneDefaultAuctionContext
import org.solyton.solawi.bid.module.permission.PermissionException
import org.solyton.solawi.bid.module.permission.action.db.isGranted
import org.solyton.solawi.bid.module.permission.exception.ContextException
import org.solyton.solawi.bid.module.permission.repository.getUserRightContexts
import org.solyton.solawi.bid.module.permission.schema.*
import org.solyton.solawi.bid.module.user.exception.OrganizationException
import org.solyton.solawi.bid.module.user.schema.OrganizationEntity
import org.solyton.solawi.bid.module.user.schema.OrganizationsTable
import java.util.*
import org.solyton.solawi.bid.module.bid.data.api.Auctions as ApiAuctions

@MathDsl
val CreateAuction = KlAction<Result<Contextual<CreateAuction>>, Result<ApiAuction>> {
    auction: Result<Contextual<CreateAuction>> -> DbAction {
        database -> auction bindSuspend  { contextual -> resultTransaction(database) {
            val auctionContextId = UUID.fromString(contextual.data.contextId)
            val actorId = contextual.userId
            val bookings = OrganizationApplicationContextEntity.find {
                OrganizationApplicationContextsTable.contextId eq auctionContextId
            }.limit(2).toList()
            val mayCreateInTarget = isGranted(actorId, auctionContextId, "CREATE_AUCTION")
            if (bookings.isEmpty()) {
                if (!mayCreateInTarget && !isGranted(actorId, UUID.fromString(contextual.context), "CREATE_AUCTION")) {
                    throw PermissionException.AccessDenied
                }
                cloneDefaultAuctionContext(actorId, auctionContextId)
                addUserAsOwnerToContext(actorId, auctionContextId)
            } else {
                val booking = bookings.singleOrNull() ?: throw PermissionException.AccessDenied
                val organization = OrganizationEntity.findById(booking.organizationId) ?: throw PermissionException.AccessDenied
                if (booking.application.name != "AUCTIONS" || !mayCreateInTarget || organization.members.none { it.id.value == actorId }) {
                    throw PermissionException.AccessDenied
                }
            }

            createAuction(
                name = contextual.data.name,
                date = contextual.data.date,
                contextId = auctionContextId
            ).toApiType()
        } }  x database
    }
}

fun Transaction.createAuction(
    name: String,
    date: LocalDateTime,
    type: String = "SOLAWI_TUEBINGEN",
    contextId: UUID
): AuctionEntity {
    val auctionType = AuctionType.find { AuctionTypes.type eq type.toUpperCasePreservingASCIIRules() }.firstOrNull()
        ?: throw BidRoundException.NoSuchAuctionType(type)

    val context = ContextEntity.find { ContextsTable.id eq contextId }.firstOrNull()
        ?: throw ContextException.NoSuchContext(contextId.toString())

    val application = ApplicationEntity.find { ApplicationsTable.name eq "AUCTIONS" }.firstOrNull()
        ?: throw  ApplicationException.NoSuchApplication("AUCTIONS")

    val auction = AuctionEntity.new {
        this.name = name
        this.date = date.toJoda()
        this.type = auctionType
        createdBy = UUID_ZERO
        this.context = context
    }

    // eventually connect auction with an organization
    eventuallyConnectAuctionWithOrganization(
        applicationId = application.id.value,
        auctionId = auction.id.value,
        contextId = contextId
    )

    // eventually connect auction with other stuff

    return auction
}

fun Transaction.eventuallyConnectAuctionWithOrganization(
    applicationId: UUID,
    auctionId: UUID,
    contextId: UUID
) {
    val organizationApplicationContext = OrganizationApplicationContextEntity.find {
        OrganizationApplicationContextsTable.applicationId eq applicationId and
                (OrganizationApplicationContextsTable.contextId eq contextId)
    }.firstOrNull()

    val organization = if(organizationApplicationContext != null) {
        OrganizationEntity.find {
            OrganizationsTable.id eq organizationApplicationContext.organizationId
        }.firstOrNull()
    } else {
        null
    }
    if(organization != null) {
        OrganizationAuctionsTable.insert {
            it[OrganizationAuctions.auctionId] = auctionId
            it[organizationId] = organization.id.value
        }
    }
}

@MathDsl
val ReadAllAuctions = KlAction<Result<Contextual<GetAuctions>>, Result<ApiAuctions>> {
    result -> DbAction { database -> result bindSuspend {contextual ->  resultTransaction(database) {
        val contextIds = getUserRightContexts(contextual.userId, listOf("READ_AUCTION"))

        val auctions = readAuctions(contextIds).map {
            it.toApiType().copy(
                bidderInfo = getBidderDetails(it).map { det -> det.toBidderInfo() },
                auctionDetails = getAuctionDetails(it)
            )
        }
        ApiAuctions(auctions)

    }
    // TODO(use identifier to return all auction which are accessible as identified person)
    } x database }
}

fun Transaction.getAuctionDetailsById(auctionId: UUID): AuctionDetails {
    val auction = AuctionEntity.find { AuctionsTable.id eq auctionId }.firstOrNull()
    return if(auction != null) {
        getAuctionDetails(auction)
    } else {
        AuctionDetails.Empty
    }
}

fun Transaction.getAuctionDetails(auction: AuctionEntity): AuctionDetails {
    val tue = AuctionDetailsSolawiTuebingen.find { AuctionDetailsSolawiTuebingenTable.auctionId eq auction.id.value }.firstOrNull()
    return if(tue != null) {
        AuctionDetails.SolawiTuebingen(
            tue.minimalBid,
            tue.benchmark,
            tue.targetAmount,
            tue.solidarityContribution
        )
    } else {
        AuctionDetails.Empty
    }
}

fun Transaction.readAuctions(allowedContexts: List<UUID>): List<AuctionEntity> = with(AuctionEntity.find{
    AuctionsTable.contextId inList allowedContexts
}.map{it
}) {
   try {
       toList()
   } catch(exception: Exception)
   {
       listOf()
   }
}

@MathDsl
val ReadAuction = KlAction<Result<UUID>, Result<ApiAuction>> {
    auction -> DbAction {
        database ->  auction bindSuspend { resultTransaction(database) {
                readAuction(it).toApiType()

                // TODO(use identifier to return all auction which are accessible as identified person)
            }
        }  x database
    }}



fun Transaction.readAuction(auctionId: UUID): AuctionEntity {
    val auction = AuctionEntity.find { Auctions.id eq auctionId }.firstOrNull()
        ?: throw BidRoundException.NoSuchAuction

    return auction
}



@MathDsl
val DeleteAuctions = KlAction<Result<Contextual<DeleteAuctions>>, Result<Contextual<GetAuctions>>> {
    auctions -> DbAction {
        database -> auctions bindSuspend {
            contextual -> resultTransaction(database){
                deleteAuctions(contextual.data.auctionIds.map { UUID.fromString(it) })
                contextual map { GetAuctions }
        } }  x database
    }
}

fun Transaction.deleteAuctions(auctionIds: List<UUID>) {
    // todo:dev validation: There could be accepted auctions in the list -> What to do?; First solu: filter
    val acceptedAuctionIds = AcceptedRoundEntity.find { AcceptedRoundsTable.auctionId inList auctionIds }
        .map { it.auction.id.value }.toSet()
    val auctionsToDelete = auctionIds.filterNot { it in acceptedAuctionIds }
    OrganizationAuctions.deleteWhere { OrganizationAuctions.auctionId inList auctionsToDelete }
    Auctions.deleteWhere { Auctions.id inList auctionsToDelete }
}

@MathDsl
val UpdateAuctions = KlAction<Result<Contextual<UpdateAuctions>>, Result<Contextual<GetAuctions>>> {
    auctions -> DbAction {
        database -> auctions bindSuspend {
            contextual -> resultTransaction(database) {
                updateAuctions(contextual.data.list )
                contextual map {GetAuctions}
            }
        } x database
    }
}


@Suppress("UNUSED_PARAMETER")
fun Transaction.updateAuctions(auctions: List<ApiAuction>) {
    TODO("Function updateAuctions not implemented yet! Do not forget validation! Auctions could be accepted")
}

@MathDsl
val ConfigureAuction = KlAction<Result< Contextual<ConfigureAuction>>, Result<ApiAuction>> {
    auction -> DbAction {
        database -> auction bindSuspend {
            contextual -> resultTransaction(database) {
                configureAuction(contextual.data)
            }
        }  x database
    }
}

fun Transaction.configureAuction(auction: ConfigureAuction): ApiAuction {
    val auctionId = UUID.fromString(auction.id)
    val auctionEntity = lockAuction(auctionId)

    validateAuctionNotAccepted(auctionId)

    val auctionDetails = setAuctionDetails(auctionEntity, auction.auctionDetails)

    val newContext = ContextEntity.find { ContextsTable.id eq UUID.fromString(auction.contextId) }.firstOrNull()
        ?: throw ContextException.NoSuchContext(auction.contextId)

    if(newContext.id != auctionEntity.context.id) {
        if (auctionEntity.shareResultsExported != null) {
            throw BidRoundException.InvalidShareAuction("Cannot move an auction with integrated share bidders")
        }
        // switch organization auction
        val organization = OrganizationEntity.find { OrganizationsTable.contextId eq newContext.id }.firstOrNull()
            ?: throw OrganizationException.NoSuchOrganization("contextId = ${newContext.id}")

        OrganizationAuctionsTable.update(where = { OrganizationAuctionsTable.auctionId eq auctionId }){
            it[organizationId] = organization.id.value
        }
    }

    return with(auctionEntity) {
        name = auction.name
        date = DateTime().withDate(auction.date.year, auction.date.monthNumber, auction.date.dayOfMonth)
        context = newContext
        this
    }.toApiType().copy(
        bidderInfo = getBidderDetails(auctionEntity).map{det -> det.toBidderInfo()},
        auctionDetails = auctionDetails
    )
}

fun Transaction.setAuctionDetails(auction: AuctionEntity, auctionDetails: AuctionDetails): AuctionDetails =
    when(auctionDetails) {
        is AuctionDetails.Empty -> auctionDetails
        is AuctionDetails.SolawiTuebingen -> {
            val detailsEntity = AuctionDetailsSolawiTuebingen.find {
                AuctionDetailsSolawiTuebingenTable.auctionId eq auction.id.value
            }.firstOrNull()
            if(detailsEntity == null) {
                AuctionDetailsSolawiTuebingen.new {
                    this.auction = auction
                    benchmark = auctionDetails.benchmark
                    targetAmount = auctionDetails.targetAmount
                    solidarityContribution = auctionDetails.solidarityContribution
                    minimalBid = auctionDetails.minimalBid
                    createdBy = UUID_ZERO
                }
            } else {
                detailsEntity.benchmark = auctionDetails.benchmark
                detailsEntity.targetAmount = auctionDetails.targetAmount
                detailsEntity.solidarityContribution = auctionDetails.solidarityContribution
                detailsEntity.minimalBid = auctionDetails.minimalBid
            }
            auctionDetails
        }
    }

fun BidderDetails.toBidderInfo(): BidderInfo = when(this) {
    is BidderDetails.SolawiTuebingen -> BidderInfo(bidder.id.value.toString(), numberOfShares)
    // else -> throw Exception("No such BidderDetails")
}
