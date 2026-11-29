package org.solyton.solawi.bid.module.shares.repository

import org.evoleq.uuid.UUID_ZERO
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.DatabaseConfig
import org.jetbrains.exposed.sql.transactions.transaction
import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.solyton.solawi.bid.module.banking.repository.createFiscalYear
import org.solyton.solawi.bid.module.distribution.repository.createDistributionPoint
import org.solyton.solawi.bid.module.permission.schema.ContextEntity
import org.solyton.solawi.bid.module.shares.data.internal.ChangedBy
import org.solyton.solawi.bid.module.shares.data.internal.ShareStatus
import org.solyton.solawi.bid.module.shares.exception.ShareException
import org.solyton.solawi.bid.module.shares.schema.PricingType
import org.solyton.solawi.bid.module.shares.schema.ShareOfferEntity
import org.solyton.solawi.bid.module.shares.schema.ShareStatusEntity
import org.solyton.solawi.bid.module.shares.schema.ShareStatusTable
import org.solyton.solawi.bid.module.shares.schema.ShareSubscriptionEntity
import org.solyton.solawi.bid.module.shares.service.ShareToImport
import org.solyton.solawi.bid.module.shares.service.importShareSubscriptions
import org.solyton.solawi.bid.module.user.schema.OrganizationEntity
import org.solyton.solawi.bid.module.user.schema.UserEntity
import org.solyton.solawi.bid.module.user.schema.UserProfileEntity
import org.solyton.solawi.bid.module.user.schema.UserStatus
import java.sql.Connection
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

@Tag("mysqlConcurrency")
class ShareOfferMySqlConcurrencyTest {
    private val database = Database.connect(
        url = requireNotNull(System.getenv("SMA596_CONCURRENCY_MYSQL_URL")) {
            "SMA596_CONCURRENCY_MYSQL_URL must identify an isolated test database"
        }.also {
            require(it.matches(Regex("jdbc:mariadb://127\\.0\\.0\\.1:13306/sma596_concurrency_[a-zA-Z0-9_]+")))
        },
        driver = "org.mariadb.jdbc.Driver",
        user = "root",
        password = "",
        databaseConfig = DatabaseConfig {
            defaultIsolationLevel = Connection.TRANSACTION_READ_COMMITTED
            defaultRepetitionAttempts = 1
        }
    )

    @Test
    fun `subscription committed first prevents offer year change`() {
        val fixture = fixture()
        val firstReady = CountDownLatch(1)
        val finishFirst = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val first = pool.submit {
                transaction(database) {
                    createShareSubscription(fixture.offer, fixture.profile, fixture.point, fixture.year, 1, null, null, UUID_ZERO)
                    firstReady.countDown()
                    check(finishFirst.await(20, TimeUnit.SECONDS))
                }
            }
            assertTrue(firstReady.await(20, TimeUnit.SECONDS))
            val second = pool.submit {
                secondStarted.countDown()
                transaction(database) {
                    updateShareOffer(fixture.offer, fixture.type, fixture.nextYear, 20.0, PricingType.FIXED, false, UUID_ZERO)
                }
            }
            assertTrue(secondStarted.await(20, TimeUnit.SECONDS))
            assertFailsWith<TimeoutException> { second.get(500, TimeUnit.MILLISECONDS) }
            finishFirst.countDown()
            first.get(20, TimeUnit.SECONDS)
            assertIs<ShareException.CannotChangeFiscalYearOfSubscribedOffer>(
                assertFailsWith<ExecutionException> { second.get(20, TimeUnit.SECONDS) }.cause
            )
            transaction(database) {
                val offer = requireNotNull(ShareOfferEntity.findById(fixture.offer))
                assertEquals(fixture.year, offer.fiscalYear.id.value)
                assertEquals(listOf(fixture.year), offer.shareSubscriptions.map { it.fiscalYear.id.value })
            }
        } finally {
            finishFirst.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `offer change committed first rejects stale subscription year`() {
        val fixture = fixture()
        val firstReady = CountDownLatch(1)
        val finishFirst = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val first = pool.submit {
                transaction(database) {
                    updateShareOffer(fixture.offer, fixture.type, fixture.nextYear, 20.0, PricingType.FIXED, false, UUID_ZERO)
                    firstReady.countDown()
                    check(finishFirst.await(20, TimeUnit.SECONDS))
                }
            }
            assertTrue(firstReady.await(20, TimeUnit.SECONDS))
            val second = pool.submit {
                secondStarted.countDown()
                transaction(database) {
                    createShareSubscription(fixture.offer, fixture.profile, fixture.point, fixture.year, 1, null, null, UUID_ZERO)
                }
            }
            assertTrue(secondStarted.await(20, TimeUnit.SECONDS))
            assertFailsWith<TimeoutException> { second.get(500, TimeUnit.MILLISECONDS) }
            finishFirst.countDown()
            first.get(20, TimeUnit.SECONDS)
            assertIs<ShareException.FiscalYearMismatch>(
                assertFailsWith<ExecutionException> { second.get(20, TimeUnit.SECONDS) }.cause
            )
            transaction(database) {
                val offer = requireNotNull(ShareOfferEntity.findById(fixture.offer))
                assertEquals(fixture.nextYear, offer.fiscalYear.id.value)
                assertFalse(offer.shareSubscriptions.any())
            }
        } finally {
            finishFirst.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `subscription reassignment committed first prevents offer year change`() {
        val fixture = fixture()
        val subscription = existingSubscription(fixture)
        val firstReady = CountDownLatch(1)
        val finishFirst = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val first = pool.submit {
                transaction(database) {
                    reassign(subscription, fixture)
                    firstReady.countDown()
                    check(finishFirst.await(20, TimeUnit.SECONDS))
                }
            }
            assertTrue(firstReady.await(20, TimeUnit.SECONDS))
            val second = pool.submit {
                secondStarted.countDown()
                transaction(database) {
                    updateShareOffer(fixture.offer, fixture.type, fixture.nextYear, 20.0, PricingType.FIXED, false, UUID_ZERO)
                }
            }
            assertTrue(secondStarted.await(20, TimeUnit.SECONDS))
            assertFailsWith<TimeoutException> { second.get(500, TimeUnit.MILLISECONDS) }
            finishFirst.countDown()
            first.get(20, TimeUnit.SECONDS)
            assertIs<ShareException.CannotChangeFiscalYearOfSubscribedOffer>(
                assertFailsWith<ExecutionException> { second.get(20, TimeUnit.SECONDS) }.cause
            )
            transaction(database) {
                val offer = requireNotNull(ShareOfferEntity.findById(fixture.offer))
                assertEquals(fixture.year, offer.fiscalYear.id.value)
                assertEquals(listOf(fixture.year), offer.shareSubscriptions.map { it.fiscalYear.id.value })
            }
        } finally {
            finishFirst.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `offer change committed first rejects reassignment with old year`() {
        val fixture = fixture()
        val subscription = existingSubscription(fixture)
        val firstReady = CountDownLatch(1)
        val finishFirst = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val first = pool.submit {
                transaction(database) {
                    updateShareOffer(fixture.offer, fixture.type, fixture.nextYear, 20.0, PricingType.FIXED, false, UUID_ZERO)
                    firstReady.countDown()
                    check(finishFirst.await(20, TimeUnit.SECONDS))
                }
            }
            assertTrue(firstReady.await(20, TimeUnit.SECONDS))
            val second = pool.submit {
                secondStarted.countDown()
                transaction(database) { reassign(subscription, fixture) }
            }
            assertTrue(secondStarted.await(20, TimeUnit.SECONDS))
            assertFailsWith<TimeoutException> { second.get(500, TimeUnit.MILLISECONDS) }
            finishFirst.countDown()
            first.get(20, TimeUnit.SECONDS)
            assertIs<ShareException.FiscalYearMismatch>(
                assertFailsWith<ExecutionException> { second.get(20, TimeUnit.SECONDS) }.cause
            )
            transaction(database) {
                val offer = requireNotNull(ShareOfferEntity.findById(fixture.offer))
                assertEquals(fixture.nextYear, offer.fiscalYear.id.value)
                assertFalse(offer.shareSubscriptions.any())
            }
        } finally {
            finishFirst.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `offer change committed first rejects import with old year`() {
        val fixture = fixture()
        val firstReady = CountDownLatch(1)
        val finishFirst = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val first = pool.submit {
                transaction(database) {
                    updateShareOffer(fixture.offer, fixture.type, fixture.nextYear, 20.0, PricingType.FIXED, false, UUID_ZERO)
                    firstReady.countDown()
                    check(finishFirst.await(20, TimeUnit.SECONDS))
                }
            }
            assertTrue(firstReady.await(20, TimeUnit.SECONDS))
            val second = pool.submit {
                secondStarted.countDown()
                transaction(database) {
                    importShareSubscriptions(
                        false, fixture.provider, fixture.year,
                        listOf(ShareToImport(fixture.offer, fixture.profile, fixture.point, 1, null, null, ShareStatus.PendingActivation, emptyList())),
                        UUID_ZERO
                    )
                }
            }
            assertTrue(secondStarted.await(20, TimeUnit.SECONDS))
            assertFailsWith<TimeoutException> { second.get(500, TimeUnit.MILLISECONDS) }
            finishFirst.countDown()
            first.get(20, TimeUnit.SECONDS)
            assertIs<ShareException.FiscalYearMismatch>(
                assertFailsWith<ExecutionException> { second.get(20, TimeUnit.SECONDS) }.cause
            )
            transaction(database) {
                val offer = requireNotNull(ShareOfferEntity.findById(fixture.offer))
                assertEquals(fixture.nextYear, offer.fiscalYear.id.value)
                assertFalse(offer.shareSubscriptions.any())
            }
        } finally {
            finishFirst.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `import committed first prevents offer year change`() {
        val fixture = fixture()
        val firstReady = CountDownLatch(1)
        val finishFirst = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val first = pool.submit {
                transaction(database) {
                    importShareSubscriptions(
                        false, fixture.provider, fixture.year,
                        listOf(ShareToImport(fixture.offer, fixture.profile, fixture.point, 1, null, null, ShareStatus.PendingActivation, emptyList())),
                        UUID_ZERO
                    )
                    firstReady.countDown()
                    check(finishFirst.await(20, TimeUnit.SECONDS))
                }
            }
            assertTrue(firstReady.await(20, TimeUnit.SECONDS))
            val second = pool.submit {
                secondStarted.countDown()
                transaction(database) {
                    updateShareOffer(fixture.offer, fixture.type, fixture.nextYear, 20.0, PricingType.FIXED, false, UUID_ZERO)
                }
            }
            assertTrue(secondStarted.await(20, TimeUnit.SECONDS))
            assertFailsWith<TimeoutException> { second.get(500, TimeUnit.MILLISECONDS) }
            finishFirst.countDown()
            first.get(20, TimeUnit.SECONDS)
            assertIs<ShareException.CannotChangeFiscalYearOfSubscribedOffer>(
                assertFailsWith<ExecutionException> { second.get(20, TimeUnit.SECONDS) }.cause
            )
            transaction(database) {
                val offer = requireNotNull(ShareOfferEntity.findById(fixture.offer))
                assertEquals(fixture.year, offer.fiscalYear.id.value)
                assertEquals(listOf(fixture.year), offer.shareSubscriptions.map { it.fiscalYear.id.value })
            }
        } finally {
            finishFirst.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `rollover uses the offer year committed before it`() {
        val fixture = fixture()
        val subscription = rolloverSource(fixture)
        val firstReady = CountDownLatch(1)
        val finishFirst = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val first = pool.submit {
                transaction(database) {
                    updateShareOffer(fixture.offer, fixture.type, fixture.nextYear, 20.0, PricingType.FIXED, false, UUID_ZERO)
                    firstReady.countDown()
                    check(finishFirst.await(20, TimeUnit.SECONDS))
                }
            }
            assertTrue(firstReady.await(20, TimeUnit.SECONDS))
            val second = pool.submit {
                secondStarted.countDown()
                transaction(database) { rollover(subscription, fixture.offer, ChangedBy.PROVIDER, UUID_ZERO) }
            }
            assertTrue(secondStarted.await(20, TimeUnit.SECONDS))
            assertFailsWith<TimeoutException> { second.get(500, TimeUnit.MILLISECONDS) }
            finishFirst.countDown()
            first.get(20, TimeUnit.SECONDS)
            second.get(20, TimeUnit.SECONDS)
            transaction(database) {
                val offer = requireNotNull(ShareOfferEntity.findById(fixture.offer))
                assertEquals(fixture.nextYear, offer.fiscalYear.id.value)
                assertEquals(listOf(fixture.nextYear), offer.shareSubscriptions.map { it.fiscalYear.id.value })
                assertEquals(ShareStatus.RollingOver, ShareStatus.from(requireNotNull(ShareSubscriptionEntity.findById(subscription)).status.name))
            }
        } finally {
            finishFirst.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `rollover committed first prevents offer year change`() {
        val fixture = fixture()
        val subscription = rolloverSource(fixture)
        val firstReady = CountDownLatch(1)
        val finishFirst = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val first = pool.submit {
                transaction(database) {
                    rollover(subscription, fixture.offer, ChangedBy.PROVIDER, UUID_ZERO)
                    firstReady.countDown()
                    check(finishFirst.await(20, TimeUnit.SECONDS))
                }
            }
            assertTrue(firstReady.await(20, TimeUnit.SECONDS))
            val second = pool.submit {
                secondStarted.countDown()
                transaction(database) {
                    updateShareOffer(fixture.offer, fixture.type, fixture.nextYear, 20.0, PricingType.FIXED, false, UUID_ZERO)
                }
            }
            assertTrue(secondStarted.await(20, TimeUnit.SECONDS))
            assertFailsWith<TimeoutException> { second.get(500, TimeUnit.MILLISECONDS) }
            finishFirst.countDown()
            first.get(20, TimeUnit.SECONDS)
            assertIs<ShareException.CannotChangeFiscalYearOfSubscribedOffer>(
                assertFailsWith<ExecutionException> { second.get(20, TimeUnit.SECONDS) }.cause
            )
            transaction(database) {
                val offer = requireNotNull(ShareOfferEntity.findById(fixture.offer))
                assertEquals(fixture.year, offer.fiscalYear.id.value)
                assertEquals(listOf(fixture.year), offer.shareSubscriptions.map { it.fiscalYear.id.value })
                assertEquals(ShareStatus.RollingOver, ShareStatus.from(requireNotNull(ShareSubscriptionEntity.findById(subscription)).status.name))
            }
        } finally {
            finishFirst.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS))
        }
    }

    private fun org.jetbrains.exposed.sql.Transaction.reassign(subscription: UUID, fixture: Fixture) =
        updateShareSubscription(
            subscription, fixture.offer, fixture.profile, ShareStatus.PendingActivation, fixture.point,
            fixture.year, 1, 20.0, null, emptyList(), UUID_ZERO
        )

    private fun existingSubscription(fixture: Fixture): UUID = transaction(database) {
        val target = requireNotNull(ShareOfferEntity.findById(fixture.offer))
        val sourceType = createShareType(target.shareType.providerId, "Source", "source", "Source", UUID_ZERO)
        val sourceOffer = createShareOffer(sourceType.id.value, fixture.year, 20.0, PricingType.FIXED, false, UUID_ZERO)
        createShareSubscription(sourceOffer.id.value, fixture.profile, fixture.point, fixture.year, 1, null, null, UUID_ZERO).id.value
    }

    private fun rolloverSource(fixture: Fixture): UUID = transaction(database) {
        val start = DateTime(2025, 1, 1, 0, 0, DateTimeZone.UTC)
        val previousYear = createFiscalYear(fixture.provider, start, start.plusYears(1).minusDays(1), UUID_ZERO)
        val sourceType = createShareType(fixture.provider, "Source", "source", "Source", UUID_ZERO)
        val sourceOffer = createShareOffer(sourceType.id.value, previousYear.id.value, 20.0, PricingType.FIXED, false, UUID_ZERO)
        val subscription = createShareSubscription(
            sourceOffer.id.value, fixture.profile, fixture.point, previousYear.id.value, 1, null, null, UUID_ZERO
        )
        subscription.status = statusEntity(ShareStatus.Subscribed)
        subscription.id.value
    }

    private fun fixture(): Fixture = transaction(database) {
        listOf(ShareStatus.PendingActivation, ShareStatus.External, ShareStatus.Subscribed, ShareStatus.RollingOver).forEach { status ->
            if (ShareStatusEntity.find { ShareStatusTable.name eq status.toString() }.empty()) {
                createTestShareStatus(status)
            }
        }
        val context = ContextEntity.new {
            name = "test-${UUID.randomUUID()}"
            createdBy = UUID_ZERO
        }
        val provider = OrganizationEntity.new {
            name = "test-${UUID.randomUUID()}"
            this.context = context
            createdBy = UUID_ZERO
        }.id.value
        val user = UserEntity.new {
            username = "${UUID.randomUUID()}@example.invalid"
            password = "test-password"
            status = UserStatus.ACTIVE
            createdBy = UUID_ZERO
        }
        val profile = UserProfileEntity.new {
            this.user = user
            firstName = "Test"
            lastName = "Subscriber"
            createdBy = UUID_ZERO
        }
        val start = DateTime(2026, 1, 1, 0, 0, DateTimeZone.UTC)
        val year = createFiscalYear(provider, start, start.plusYears(1).minusDays(1), UUID_ZERO)
        val nextYear = createFiscalYear(provider, start.plusYears(1), start.plusYears(2).minusDays(1), UUID_ZERO)
        val type = createShareType(provider, "Test", "test", "Test", UUID_ZERO)
        val offer = createShareOffer(type.id.value, year.id.value, 20.0, PricingType.FIXED, false, UUID_ZERO)
        val point = createDistributionPoint("Test", null, provider, UUID_ZERO)
        Fixture(provider, type.id.value, offer.id.value, year.id.value, nextYear.id.value, profile.id.value, point.id.value)
    }

    private data class Fixture(
        val provider: UUID,
        val type: UUID,
        val offer: UUID,
        val year: UUID,
        val nextYear: UUID,
        val profile: UUID,
        val point: UUID
    )
}
