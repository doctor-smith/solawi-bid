# Solawi Auction Application
[![Kotlin](https://img.shields.io/badge/kotlin-2.1.0.-blue.svg?logo=kotlin)](http://kotlinlang.org)
[![GNU AGPL v3 only](https://img.shields.io/badge/license-AGPL--3.0--only-blue.svg)](./LICENSE)

## Licensing

Copyright 2024 Dr. Florian Schmidt

This release of Solawi Bid as a combined program is licensed under the
[GNU Affero General Public License, version 3 only](LICENSE), without warranty
to the extent permitted by law. Commercial use, including paid hosting, is
permitted under these terms. No separate commercial licence is required.
See [Attribution](ATTRIBUTION.md) for the limited section 7(b) term and
[Component licences](COMPONENTS.md) for retained Apache portions and third-party material.
AGPLv3-only is the default for new original project work in every directory,
including tests, workflows, scripts and infrastructure, unless expressly licensed otherwise.
Rights already granted for earlier versions remain in force on their terms.

If you modify the program and your version supports remote network interaction,
section 13 requires a prominent offer to all users interacting with it remotely
to obtain the Corresponding Source of your running version from a network server
at no charge by customary means of copying software. Include your modifications
and required build and installation scripts. A link to an unrelated upstream
revision is insufficient.

### Source link in the web interface

The app links to the public GitHub tree of the complete commit reported by
the frontend (/version.json) and backend (/api/version). Different builds
get separate links. The original project link alone is not a source offer.
When deploying a fork, change the source repository in source-links.kt to
your public fork and keep the original attribution. Before release, check
that both revisions are available without signing in and include all
modifications, build and installation scripts and applicable notices.
If a revision is unavailable or incomplete, provide an equivalent complete
source offer before deployment.

### Docker images and browser builds

When conveying covered code, including images or browser bundles, comply with
sections 4–6 as applicable, including licence, modification notices and source
requirements. Preserve applicable third-party notices and licence copies.
The network obligation above also applies without distribution of an image.

Licensing and distribution guidance revised 2026-12-12.

## Running the project
### Setup Docker
First, install Docker on your system. 

### Start Project locally
Make sure that the environment variables are set:
```SMTP_PASSWORD in .env``` under ```solawi-bid-backend``` 

Make shure 

Open a terminal, move to the root folder of the project and run the command
```shell
docker compose -f docker-compose.yml up -d
```
This command will start the database and the backend container. There are now two options to start the frontend:
1. Webpack dev server:
Use one of the gradle tasks:
   - ``` jsBrowserRun --continuous```
   - ``` jsBrowserDevelopmentRun --continuous```
   - ``` jsBrowserProductinRun --continuous```
2. Frontend Container:
   Adding the option ``` --profile fe up``` the frontend container will be started as well.
   ```shell
   docker compose -f docker-compose.yml up -d --profile fe up
   ```


Stop it using command
```shell
docker compose down --remove-orphans
```


Access the frontend on
```
localhost:8080
```
Access the backend on
```
localhost:8081
```

### Run the backend separately
Use the command line to run the backend:
```shell
./gradlew runFatJar
```
Access the backend on 
```
localhost:8081
```

### Run the Frontend separately
Use the command line to run the frontend:

```shell 
./gradlew jsBrowserRun
```
Access the frontend on
```
localhost:8080
```
in your browser.


Hint: 
Instead of manually compiling and executing a Kotlin/JS project every time you want to see the changes you made, you can use the continuous compilation mode:
```shell
./gradlew jsBrowserRun --continuous
```

## Tests

[Interactive UI pilot 001](docs/breed-ui-pilot-001.md) describes the proposed component preview and its acceptance checks.

### Run E2E-Tests locally
Running the e2e-tests against your regular local development environment is
not safe, since the tests write to the database. Instead, use the dedicated,
constant local E2E environment described in [e2e/README.md](./e2e/README.md),
which can be managed with the `script/e2e-local.sh` helper script and reset
to a known state before every test run.

To run the e2e-tests for the web app on a local machine, one has to
 - set the env vars TEST_USER and TEST_USER_PASSWORD in ```local.properties```
   ```
      # E2E tests
      TEST_USER=<youruser>
      TEST_USER_PASSWORD=<yourpassword>
   ```
 - start the dedicated E2E environment, reset its database and run the tests
   against it, e.g.
   ```shell
   ./script/e2e-local.sh build
   ./script/e2e-local.sh up
   ./script/e2e-local.sh reset-db
   ./script/e2e-local.sh test
   ```
   (the script points the tests to the dedicated environment automatically;
   running the gradle task ```e2e:test``` directly tests against the regular
   local development environment instead)

## Useful links 

- [Compose Multiplatform](https://github.com/JetBrains/compose-jb)

- [Kotlin Compatibility](https://www.jetbrains.com/help/kotlin-multiplatform-dev/compose-compatibility-and-versioning.html)

- [Ktor Docs](https://ktor.io/docs/welcome.html)



# solawi-bid
- [Frontend Notes](./solawi-bid-frontend/Notes.md)

# CICD

## Provisioning a Server

to provision a server, you can use the install-server github action.
the following inputs are required:

- vars.SERVER_ADDRESS: the address of the server, e.g. `solyton.org`
- vars.SERVER_USER: the user to connect to the server, e.g. `root` **This User needs passwordless sudo acess for ansible to work**
- secrets.SERVER_KEY: the ssh key to connect to the server

## Continuous Deployment

on every push the project is built and deployed to the server.
with the following rules:

normal push: published to d.solyton.org
push to main: published to q.solyton.org
push to release/tag: published to solyton.org

the following inputs are required:

- vars.SERVER_ADDRESS: the address of the server, e.g. `solyton.org`
- vars.SERVER_USER: the user to connect to the server, e.g. `root` **This User needs passwordless sudo acess for ansible to work**
- secrets.APPLICATION_OWNER_PASSWORD_D
- secrets.APPLICATION_OWNER_PASSWORD_P
- secrets.APPLICATION_OWNER_PASSWORD_Q
- secrets.JWT_SECRET_D
- secrets.JWT_SECRET_P
- secrets.JWT_SECRET_Q
- secrets.MYSQL_PASSWORD_D
- secrets.MYSQL_PASSWORD_P
- secrets.MYSQL_PASSWORD_Q
- secrets.SERVER_KEY

# Troubleshooting

## Connecting to the traefik dashboard

Because the traefik dashboard is not secured, it is only accessible over an ssh tunnel.

```shell
ssh <user>@solyton.org -L 8080:localhost:8080
```

Then you can access the dashboard at `http://localhost:8080/dashborad` in your browser.

## Accessing the MySQL databases

For the same reason as the traefik dashboard, the MySQL databases are only accessible over an ssh tunnel.
Because we have three databases, docker maps the databases to different random ports.
To find out which port is mapped to which database, you can use the following command after logging into the server:

```shell
docker ps --filter "name=solawi-bid_database" --format "table {{.Names}}\t{{.Ports}}"
```

Then you can create an ssh tunnel for the database you want to access:

```shell
ssh <user>@solyton.org -L 3306:localhost:<port>
```
Then you can access the database with your favorite MySQL client e.g. DBeaver on `localhost:3306`.

## (Local) Build Reports
See [Build Reports](build-reports/HOWTO.md)