package org.solyton.solawi.bid.module.application.application

import com.typesafe.config.ConfigFactory
import io.ktor.server.application.*
import io.ktor.server.application.Application
import io.ktor.server.auth.*
import io.ktor.server.config.HoconApplicationConfig
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.testing.ApplicationTestBuilder
import org.evoleq.exposedx.data.Database
import org.evoleq.ktorx.headers.Header
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction
import org.solyton.solawi.bid.application.environment.Environment
import org.solyton.solawi.bid.application.environment.MailService
import org.solyton.solawi.bid.application.environment.Smtp
import org.solyton.solawi.bid.application.environment.User
import org.solyton.solawi.bid.application.pipeline.*
import org.solyton.solawi.bid.module.application.migrations.applicationMigrations
import org.solyton.solawi.bid.module.application.routing.application
import org.solyton.solawi.bid.module.application.schema.*
import org.solyton.solawi.bid.module.authentication.environment.JWT
import org.solyton.solawi.bid.module.authentication.migrations.authenticationMigrations
import org.solyton.solawi.bid.module.authentication.routing.authentication
import org.solyton.solawi.bid.module.banking.routing.banking
import org.solyton.solawi.bid.module.distribution.routing.distributionPoints
import org.solyton.solawi.bid.module.permission.data.api.ApiContext
import org.solyton.solawi.bid.module.permission.exception.ContextException
import org.solyton.solawi.bid.module.permission.schema.ContextEntity
import org.solyton.solawi.bid.module.permission.schema.ContextsTable
import org.solyton.solawi.bid.module.shares.routing.shares
import org.solyton.solawi.bid.module.testFramework.appendDbNameSuffix
import org.solyton.solawi.bid.module.testFramework.provideUserTokens
import org.solyton.solawi.bid.module.testFramework.testContexts
import org.solyton.solawi.bid.module.user.data.api.ApiUser
import org.solyton.solawi.bid.module.user.data.api.ApiUsers
import org.solyton.solawi.bid.module.user.data.toApiType
import org.solyton.solawi.bid.module.user.routing.user
import org.solyton.solawi.bid.module.user.schema.OrganizationEntity
import org.solyton.solawi.bid.module.user.schema.UserEntity
import org.solyton.solawi.bid.module.user.schema.UserOrganization
import org.solyton.solawi.bid.module.user.schema.UsersTable
import java.io.File
import java.util.*
import org.jetbrains.exposed.sql.Database as SqlDatabase

fun Application.applicationTest() {
    val databaseSuffix = environment.config.propertyOrNull("test.database-suffix")?.getString()
        ?: UUID.randomUUID().toString()
    val environment = setupTestEnvironment(databaseSuffix)
    installDatabase(environment, authenticationMigrations)
    installDatabase(environment, applicationMigrations)
    installAuthentication(environment.jwt)
    installCors()
    installContentNegotiation()
    installSerializers()
    routing {
        authentication(environment)
        application(environment) {
            authenticate("auth-jwt"){ it() }
        }
        user(environment) { authenticate("auth-jwt") { it() } }
        distributionPoints(environment) { authenticate("auth-jwt") { it() } }
        shares(environment) { authenticate("auth-jwt") { it() } }
        banking(environment) { authenticate("auth-jwt") { it() } }
        val database = environment.connectToDatabase()
        provideUserTokens(environment.jwt, database)
        testContexts(database)
        route("setup") {
            get("organization") {
                val name = requireNotNull(call.parameters["name"])
                val owner = requireNotNull(call.parameters["owner"])
                val organizationId = transaction(database) {
                    SchemaUtils.create(UserOrganization)
                    val ownerId = UserEntity.find { UsersTable.username eq owner }.first().id.value
                    val context = ContextEntity.new {
                        this.name = name
                        createdBy = ownerId
                    }
                    val organization = OrganizationEntity.new {
                        this.name = name
                        this.context = context
                        createdBy = ownerId
                    }
                    UserOrganization.insert {
                        it[userId] = ownerId
                        it[organizationId] = organization.id
                    }
                    organization.id.value
                }
                call.respondText(organizationId.toString())
            }
            get("root-context-by-name") {
                val contextName = call.request.headers[Header.CONTEXT]!!
                val contextEntity: ContextEntity = transaction(database) {
                    ContextEntity.find {
                        ContextsTable.name eq contextName and (ContextsTable.rootId eq null)
                    }.firstOrNull() ?: throw ContextException.NoSuchContext(contextName)
                }
                call.respond(
                    ApiContext(
                        id = contextEntity.id.value.toString(),
                        name = contextName,
                        roles = listOf()
                    )
                )
            }
            get("application-context-id") {
                val appName: String = call.parameters["app"]!!
                val application = ApplicationEntity.find { ApplicationsTable.name eq appName }.first()
                val contextId = ApplicationContextsTable
                    .select(ApplicationContextsTable.contextId)
                    .where {
                        ApplicationContextsTable.applicationId eq application.id
                    }.singleOrNull()
                    ?.get(ApplicationContextsTable.contextId)
                call.respondText(
                    "$contextId"
                )
            }
            get("application-module-context-id") {
                val appName: String = call.parameters["app"]!!
                val moduleName: String =  call.parameters["module"]!!
                val contextId = transaction(database) {
                    val application = ApplicationEntity.find { ApplicationsTable.name eq appName }.first()
                    val module = ModuleEntity.find { (ModulesTable.name eq moduleName) and (ModulesTable.applicationId eq application.id) }
                            .first()

                    ModuleContextsTable
                        .select(ModuleContextsTable.contextId)
                        .where { ModuleContextsTable.moduleId eq module.id }
                        .singleOrNull()
                        ?.get(ModuleContextsTable.contextId)
                }
                call.respondText(
                    "$contextId"
                )
            }
            get("dummy-users") {
                val usernames = (0..9).map {index -> "dummy_$index@solyton.org"}
                val users = transaction(database) {
                    UserEntity.find { UsersTable.username inList usernames }
                        .map{
                            ApiUser(
                                id = it.id.value.toString(),
                                username = it.username,
                                status = it.status.toApiType()
                            )
                        }

                }
                call.respond(
                    ApiUsers(users)
                )
            }
            get("registered-app") {
                val applicationId = call.parameters["app-id"]!!
                println("called delete registered app with app-id = $applicationId")
                transaction(database) {
                    UserApplicationsTable.deleteWhere {
                        UserApplicationsTable.applicationId eq UUID.fromString(applicationId)
                    }
                }
            }
        }
    }
}

fun Application.setupTestEnvironment(dbNameSuffix: String): Environment = with(environment.config){
    val database = Database(
        url = with(property("database.url").getString()) url@{
            appendDbNameSuffix(dbNameSuffix)
        },
        driver = property("database.driver").getString(),
        user = property("database.user").getString(),
        password = property("database.password").getString()
    )

    val jwt = JWT(
        domain = property("jwt.domain").getString(),
        audience = property("jwt.audience").getString(),
        realm = property("jwt.realm").getString(),
        secret = property("jwt.secret").getString(),
    )

    val applicationOwner = User(
        username = property("users.owner.username").getString(),
        password = property("users.owner.password").getString()
    )

    val mailService = MailService(
        Smtp(
            property("mail.smtp.host").getString(),
            property("mail.smtp.port").getString().toInt(),
            property("mail.smtp.auth").getString().toBoolean(),
            property("mail.smtp.user").getString(),
            property("mail.smtp.password").getString(),
            property("mail.smtp.startTslEnabled").getString().toBoolean()
        ),
        property("mail.defaultResponseAddress").getString()
    )

    Environment(
        name = Environment.Name.TEST,
        database = database,
        jwt = jwt,
        applicationOwner = applicationOwner,
        mailService = mailService
    )
}

fun ApplicationTestBuilder.useApplicationTestDatabase(): SqlDatabase {
    val suffix = UUID.randomUUID().toString()
    val testConfig = ConfigFactory.parseString("test.database-suffix = \"$suffix\"").withFallback(
        ConfigFactory.parseFile(File("src/test/resources/application.module.api.test.conf"))
    ).resolve()
    environment { config = HoconApplicationConfig(testConfig) }
    return SqlDatabase.connect(
        url = testConfig.getString("database.url").appendDbNameSuffix(suffix),
        driver = testConfig.getString("database.driver"),
        user = testConfig.getString("database.user"),
        password = testConfig.getString("database.password")
    )
}
