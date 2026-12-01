---
Last updated: 2026-12-01
Phase: Phase 3 complete; Rule 3b PageObject and TestComponent abstraction mandate fully implemented and verified.
Phase 3 (remaining workflows): B1, B2, B3, B4, B6, C2, D1, D2, E1 (ownership transfer), and PageObject / TestComponent abstractions all pass end-to-end and are verified.
---

# Share Management E2E — Progress & Audit

## Shares accordion / SMA-596 — 2026-11-29

- Reproduced on task branch `bbaf9169` using `./script/e2e-local.sh filterTest '*PaymentMandateAuthorizationWorkflowTest' --reset-db=true -PignoreFailuresInTests=false --rerun`: 0 passed, 1 failed. The isolated E2E database was reset; the development database was not touched. The workflow stopped at `SharesPage.createShareType` before creating a share type.
- The new failure diagnostics report one visible Share Types component and toggle, `opened=false`, and no create button. The browser-error log is empty. The network log records HTTP 403 for `/users/profiles/read-by-ids` and `/users/query`, HTTP 404 for `/banking/legal-entities/personal` (three occurrences), plus one unlabeled 404.
- The request log has no timestamps or request context, so it does not establish that these responses caused the closed accordion or that they are cross-tenant security failures. The missing Legal Entity may be a normal not-yet-created state, but that is not proven for each request. Preserve these as unresolved frontend/authorization findings, not as confirmed vulnerabilities or fixes.
- Source inspection confirms the accordion is visible and its chevron callback only updates local `opened` state; there is no permission check in that toggle. The accordion runtime cause is not yet established, and the test did not complete the mandate workflow.
- Environment before the run had about 11 GiB available RAM and 265 MiB free swap; `vmstat` showed no sustained swapping. No heap error occurred. The isolated services were recreated by the database reset and remain available for the requested manual UI check.
- The user confirmed looking in the historical report directory, where the generated credentials are no longer saved. Metadata inspection confirms a non-empty `user.log` with mode `0600` in `e2e/build/private-e2e-runs/PaymentMandateAuthorizationWorkflowTest/admin-actions/run-8845400137411353245/`; its contents were not read. The separate private directory prevents credentials being included in report artifacts.
- Manual check: the user reported an empty Shares page, supplied a screenshot of `No such legal entity: id = …`, and confirmed the page remains empty after dismissing it. The Shares page passed the provider organization ID to `readFiscalYears`, while the endpoint validates a legal-entity ID. The screenshot alone does not identify the request or establish that it caused the accordion failure. The bank-account endpoint uses the supplied ID as an organization/accessor ID despite its naming; it was not changed.
- Implemented the confirmed fiscal-year ID correction in `page.share-management-for-organizations.kt`: fetch the entity for the provider and load fiscal years only when its party ID matches and its entity ID is non-nil. `./gradlew --no-daemon :solawi-bid-frontend:compileKotlinJs` succeeded, as did `git diff --check`. Browser regression verification remains outstanding. Compose reported an existing warning about dependency compiler versions. No database or application data was changed in this step.
- The user approved rebuilding the isolated frontend and requested that existing tests only be changed when absolutely necessary. The temporary changes to the E2E PageObject and workflows were fully reverted; no existing test is changed.
- `./script/e2e-local.sh build-frontend` completed and recreated a healthy frontend container without resetting the database. An early Gradle attempt inside the Docker build could not resolve a plugin and was suppressed by the Dockerfile; the final Gradle build succeeded. The image-build version metadata names `bbaf9169`, while the image also includes the local uncommitted frontend correction.
- After the image build, available RAM was about 11 GiB but free swap fell from approximately 276 MiB to 9.8 MiB. No heap error occurred. The browser test was not started because memory pressure increased; consult the user before continuing. The newly built frontend and the other isolated services remain running.
- After the user's screenshot and a short `vmstat` sample showing no ongoing swap activity, `./script/e2e-local.sh filterTest '*PaymentMandateAuthorizationWorkflowTest' --reset-db=false -PignoreFailuresInTests=false --rerun` completed with 0 passed and 1 failed. The unchanged test again failed at `SharesPage.createShareType`: the chevron remained `opened=false`. The isolated database was not reset; free swap remained approximately 11 MiB, with about 11 GiB available RAM. No heap error was reported.
- Latest diagnostic files are under `e2e/build/reports/tests/screenshots/PaymentMandateAuthorizationWorkflowTest/user-actions/run-de0fad0e-c927-4d7b-a8dd-8d9a70f7c027/`: one Share Types component and toggle, `opened=false`, no create button, no browser errors; responses include profile/query 403 and legal-entity 404. They contain no request timing or organization context and do not establish cause. The previous observed fiscal-years 404 is absent from both coarse failure logs, so absence alone does not verify the correction.
- The user manually confirmed two paths produce different symptoms: the Shares dashboard tile leads to an empty page, while navigating via the Organizations tile displays all accordions but none can be opened manually. Thus the failure is not specific to Playwright or to the Share Types accordion.
- The user subsequently supplied identical destination URLs for both paths and confirmed that the Share Types accordion opens on the organization path; the path through `/app/management/organizations/with/shares` does not display the Shares page. This is a later observation than the prior report that the accordion did not open.
- Both URLs render the same Shares component. The Organizations-with-Shares list sets the `APPLICATION` context before navigation; the organization detail page sets the selected organization's application context when entering the application and also loads additional organization/user data. The Shares component returns without rendering when the selected organization is missing or `managedUsers` is empty. These code differences are plausible explanations of path-dependent behavior, not a confirmed runtime cause; do not weaken authorization checks or existing tests.
- Inspection: all Shares accordions use `CardChevrons` and local `remember` state; the page also returns early when the selected organization is missing or `managedUsers` is empty. Commit `3102fed8` introduced a permission-dependent organization-member load while retaining that empty-users return; this can suppress rendering, but no runtime evidence yet establishes the cause of the two navigation symptoms or the unresponsive clicks. Do not remove the authorization checks.
- The existing mandate workflow navigates through the Shares list. `readOrganizationUsers` populates `managedUsers` only when the page's organization-scoped `MANAGE_USERS` check succeeds; the organization detail page separately invokes `getUsers`. It is not yet known whether the member request is made or succeeds in the observed empty-page case.
- The user observed `Serializer of class ReadOrganizationUsers must not be null!` on the empty Shares path. The frontend registry omitted this type; its API action requires the serializer before the request can execute. Added `ReadOrganizationUsers.serializer()` to both frontend and backend registries, as requested by the user. The current backend endpoint receives the query parameter as `String` rather than deserializing this request type. No existing tests or permission checks were modified.
- After the user's approval, `./script/e2e-local.sh build-frontend` succeeded and recreated the healthy isolated frontend with the serializer fix. An initial plugin-resolution attempt failed inside the Docker build but a later Gradle run succeeded. Free swap decreased from approximately 13 MiB to 2 MiB; available RAM is approximately 10 GiB. No database reset or heap error occurred. The backend image was not rebuilt. Browser verification and the unchanged mandate test remain outstanding; the fix is not yet proven to resolve the accordion failure.
- The user requested logs for user actions and the user's full name. `TestUserContext.withFailureDiagnostics` now creates a local private `user-actions` run log for `StdTestUser`, with network/browser failure diagnostics in that same private directory; `CreateProfileWorkflow` appends the first and last names returned by the saved profile. Existing report diagnostics and the admin log remain.
- After the user confirmed the memory situation, `./script/e2e-local.sh filterTest '*LocalTestDiagnosticsTest' --reset-db=false -PignoreFailuresInTests=false --rerun` passed (1 test, 0 failures), including disabled logging, path validation, run isolation, permissions and name logging. The command compiled the backend and E2E test code; it did not rebuild the backend image.
- `./script/e2e-local.sh filterTest '*PaymentMandateAuthorizationWorkflowTest' --reset-db=false -PignoreFailuresInTests=false --rerun` passed (1 test, 0 failures), with the existing workflow unchanged. A private `user-actions` log exists at `e2e/build/private-e2e-runs/PaymentMandateAuthorizationWorkflowTest/user-actions/run-12608490923495549303/user.log` with mode `0600`; its contents were not displayed. The successful workflow included profile creation, exercising name logging. No reset or heap error occurred; free swap was about 3.6 MiB afterwards. `git diff --check` passed.
- `./script/e2e-local.sh filterTest '*TransferSubscriptionOwnershipWorkflowTest' --reset-db=false -PignoreFailuresInTests=false --rerun` passed (1 test, 0 failures, 0 skipped); the existing workflow was unchanged. No database reset or heap error occurred. The isolated backend image predates the backend serializer registration, while the frontend image includes the serializer and fiscal-year fixes. Free swap remained about 4 MiB with 9.7 GiB available RAM; a short `vmstat` sample showed no active swapping.
- Saved three separate local commits on request: `a219e033` serializer registration, `091e7e0e` organization Shares fiscal-year ID, `22914805` local user-action diagnostics. Each commit hook completed successfully; no push or deployment was performed. The frontend and backend images in the successful browser runs did not both include the final committed backend serializer registration.
- The personal Shares page independently passes provider IDs as legal-entity IDs to the fiscal-year route. The route also checks Banking rights for each legal entity, so correcting the ID alone does not establish a safe personal-user authorization path. The current inventory records this and the unresolved distribution/profile/query observations without assuming a specific request caused a logged error.
- Personal share offers already include fiscal-year objects. The backend validates matching years when creating/updating subscriptions, but `updateShareOffer` can change the offer's year without updating or validating existing subscriptions; consequently the offer's current year cannot safely be assumed to match every existing subscription. The personal edit modal requires the subscription's exact year. Ask the user whether changing an offer's year while subscriptions exist is intended before deciding how to obtain the year; no fix has been implemented for the personal page. The profile gate applies to the UI and selected server-side booking actions, not every API route; a subsequent failed refresh can leave a prior successful frontend profile state in use. These limits are recorded in the inventory and are not claimed fixed.
- After the user closed programs, available RAM increased to approximately 13 GiB and free swap to 210 MiB; a short `vmstat` sample showed no active swapping. No further build, browser test, database reset, push or deployment was performed.
- The user confirmed that an offer's fiscal year must not change once any subscription exists. A focused H2 API reproducer initially failed as expected (`200 OK` instead of `409 Conflict`). A local, uncommitted repository check now rejects such a change before mutation, preserves other updates, and maps the error to `409`. The existing cross-context authorization test required an unsubscribed offer as fixture to preserve its positive case and all security assertions. Its first revised fixture reused a unique key and failed; after correcting the key, both focused tests passed with `./gradlew --no-daemon :solawi-bid-backend:apiTest --tests '*SharesTenantRoutingTests.shareOfferFiscalYearCannotChangeWhenSubscriptionsExist' --tests '*SharesTenantRoutingTests.shareOfferUpdateChecksTheCurrentAndDestinationShareTypes' -PignoreFailuresInTests=false`.
- The new check is not atomic against concurrent subscription creation, import, rollover or reassignment. All five write paths would need a coordinated locking strategy, and MySQL/InnoDB behavior would require isolated concurrency tests; H2 sequential tests do not establish that behavior. Authorization for offer/subscription changes is also resolved in a separate transaction from mutation, leaving a separate potential time-of-check/time-of-use security risk when resource associations change concurrently; exploitation and actual impact are not established. Existing mismatched historical rows are not repaired. Do not rely on the current offer year for every existing subscription or claim the invariant fully enforced. No personal-page change has been made.
- The user confirmed that concurrency protection should be implemented now. The running isolated E2E database reports MySQL `9.7.0`, default engine `InnoDB` and server default isolation `REPEATABLE-READ`; the application configures its own `READ_COMMITTED` transactions. A realistic concurrency test must explicitly use the application isolation level. No database changes were made while checking these settings.
- The user approved creating and later deleting a separate temporary database in the isolated E2E MySQL container for concurrency tests; the existing E2E and development databases must remain untouched. The coordinated write-path protection is being prepared; no new database has been created yet.
- The user requested WebSocket-based locking of records being edited, following the functional guidelines in the CSA draft at `https://github.com/doctor-smith/compositional-software-architecture`, as a separate task **after** SMA-596 acceptance. SSH read access to its repository was confirmed at `a1efbdb585b5070ae94679ab27537a7511e0d87d`; HTTPS access failed. The draft must be read before designing that later feature. WebSocket communication does not replace transactional protection.
- Created the approved separate schema `sma596_concurrency_20261129_1430` on the isolated E2E MySQL container, copied schema only (no existing user data), and ran `SMA596_CONCURRENCY_MYSQL_URL=jdbc:mariadb://127.0.0.1:13306/sma596_concurrency_20261129_1430 ./gradlew --no-daemon :solawi-bid-backend:mysqlConcurrencyTest --tests '*ShareOfferMySqlConcurrencyTest' -PignoreFailuresInTests=false --rerun`. The application-configured `READ_COMMITTED` isolation is explicit; six tests passed. The first strict tests reproduced failures prior to their fixes. An initial run silently ignored failures due to the global Gradle property; the dedicated task was changed to always fail on test failures before the strict reproductions.
- Separate local commits `5f5f90ee`, `268226c5`, `8b8c7d8b`, and `d6b02d2f` protect, respectively, new subscriptions, reassignment, import, and rollover via the target offer row lock. `./gradlew --no-daemon :solawi-bid-backend:apiTest --tests '*SharesTenantRoutingTests' -PignoreFailuresInTests=false --rerun` passed 7 tests; `:solawi-bid-backend:dbFunctionalTest --tests '*ShareSubscriptionImportServiceTest' ...` passed 28 and `--tests '*ShareStatusRolloverTests' ...` passed 6. Commit hooks including Detekt succeeded. No push or E2E database reset occurred.
- `docs/share-concurrency-and-editing.md` explains database locking and the later CSA-based WebSocket feature. The MySQL test was expanded and rerun successfully: eight tests cover both orderings for creation, reassignment, import and rollover; rollover now uses a genuinely earlier source year. Import override and multiple simultaneous imports remain unverified. Previously inconsistent data is not repaired; separate authorization TOCTOU concerns are not resolved. The temporary MySQL schema still exists and must be removed after the testing task is finished, using only the explicitly approved schema name.
- `./script/e2e-local.sh build-backend` built image `v1.0.9.65` from `380d97f`; `./script/e2e-local.sh up` started healthy isolated services. The existing `PaymentMandateAuthorizationWorkflowTest` and `TransferSubscriptionOwnershipWorkflowTest` each passed with `filterTest`, `--reset-db=false`, `-PignoreFailuresInTests=false` and `--rerun` against the updated backend. An early ignored plugin-resolution step reported an error, but the final image build succeeded.
- Full strict backend command `./gradlew --no-daemon :solawi-bid-backend:unitTest :solawi-bid-backend:schemaTest :solawi-bid-backend:migrationTest :solawi-bid-backend:dbFunctionalTest :solawi-bid-backend:apiTest :solawi-bid-backend:testFrameworkTest -PignoreFailuresInTests=false --rerun` passed: 120 unit, 3 schema, 1 migration, 717 DB functional, 141 API and 6 test-framework tests, with no failures or skips. This does not resolve the open security findings.
- The approved temporary MySQL schema `sma596_concurrency_20261129_1430` was dropped and its absence verified; only that schema was explicitly removed. `./script/e2e-local.sh test --reset-db=true -PignoreFailuresInTests=false --rerun` reset the isolated E2E database and ran with four workers: 31 passed, 5 failed, none skipped. Failures: `CreateAuctionWorkflowTest` and `AddMemberToOrganizationWorkflowTest` could not find the organization-management dashboard card; `CancellationAfterActivationWorkflowTest` and `RolloverWorkflowTest` timed out during Banking setup because another element intercepted pointer events; `ShareSubscriptionApprovalWorkflowTest` failed initialization with HTTP 401. The detailed cause of each remains open; no tests were weakened.
- The two missing-card cases fail before organization creation; the locator matches the frontend. The dashboard renders no cards when its application context is missing, but the report does not establish whether that was the cause. The approval workflow's 401 is for its shared administrator login before the test body; other tests logged in successfully, and the precise 401 cause is unknown. The two Banking failures have no captured browser errors and report 403 profile/query and 404 personal legal-entity requests, but the logs have no timing and cannot identify the intercepting element. The existing provider credentials for the cancellation run are in `e2e/build/private-e2e-runs/CancellationAfterActivationWorkflowTest/user-actions/run-2762267051825653404/user.log`; do not publish them.
- At the user's request the five failures were rerun without resetting the E2E database: `./script/e2e-local.sh filterTest '*CreateAuctionWorkflowTest' --reset-db=false -PignoreFailuresInTests=false --rerun --tests '*AddMemberToOrganizationWorkflowTest' --tests '*CancellationAfterActivationWorkflowTest' --tests '*RolloverWorkflowTest' --tests '*ShareSubscriptionApprovalWorkflowTest'`. Cancellation, rollover and approval passed; organization-member and auction tests again failed at the missing dashboard card. The user's observation that the provider profile was missing matches the test code: these two workflows created accounts but never created their now-required personal profiles, unlike the Shares setup.
- Both affected tests were minimally updated to run the existing `CreateProfileWorkflow` before organization creation, preserving their assertions and using the existing PageObjects. `./script/e2e-local.sh filterTest '*CreateAuctionWorkflowTest' --reset-db=false -PignoreFailuresInTests=false --rerun --tests '*AddMemberToOrganizationWorkflowTest'` passed both tests. The test changes are locally committed as `f397254e`; the commit hook succeeded. This targeted result does not replace a successful full-suite run; the first-run 401 and overlay causes remain unproven.
- After explicit user approval, `HEADLESS=true ./script/e2e-local.sh test --reset-db=true -PignoreFailuresInTests=false --rerun` completed successfully: 36 passed, 0 failed, 0 skipped. The reset affected the isolated E2E database only. The earlier 401 and intercepted clicks did not recur; their individual causes are not proven by this successful run.
- The user specified that the later WebSocket-based editing locks need a database table and migration. Neither exists yet; implement and design them in the separate post-SMA-596 task. The current short-lived MySQL row locks use existing tables and do not require a separate lock table.
- Next: assess existing mismatched data and authorization boundaries; do not treat green E2E and backend suites as resolution of those security findings. AI Command, PRs and Jira remain to be updated; no integration approval has been requested.

## Profile onboarding / SMA-596 — 2026-11-29

- Current workflow: require a complete personal profile before an authenticated user uses the application or books an application. Managed users are not required to have complete profiles. User confirmed first name, last name and address as required.
- Changed the shared profile API completeness rule; backend personal application and module mutation routes and profile address update repository; frontend application routing, personal profile page and profile actions; API-data and backend application/profile tests and test fixtures. Existing unrelated local changes remain in the IDE checkout.
- Verified: `./gradlew --no-daemon :solawi-bid-backend:apiTest --tests 'org.solyton.solawi.bid.module.application.routing.ApplicationApiTests.registrationRequiresCompletePersonalProfile' -PignoreFailuresInTests=false` passed. Registration was forbidden without a profile and accepted after creating one.
- Verified: `./gradlew --no-daemon :solawi-bid-frontend:compileKotlinJs :solawi-bid-api-data:jvmTest :solawi-bid-backend:apiTest --tests 'org.solyton.solawi.bid.module.application.routing.ApplicationApiTests' --tests 'org.solyton.solawi.bid.module.application.routing.ApplicationOrganizationTests' --tests 'org.solyton.solawi.bid.module.bid.routing.BidApplicationRoutingTest' -PignoreFailuresInTests=false` passed.
- Verified: `./gradlew --no-daemon :solawi-bid-backend:apiTest --tests 'org.solyton.solawi.bid.module.usermanagement.routing.ProfileAuthorizationRoutingTests' -PignoreFailuresInTests=false` passed, including adding an address to a previously addressless profile.
- The user approved rebuilding and resetting the isolated E2E environment, then confirmed it was acceptable to try after closing some programs. Added `ProfileOnboardingWorkflowTest`, `ProfileOnboardingPage`, and adjusted `PersonalDataPage` for the initially opened profile section.
- `./script/e2e-local.sh build` completed with exit 0 and built both images. An initial backend dependency-preload step reported plugin resolution failure but is explicitly permitted to fail in the Dockerfile; subsequent build stages completed. No heap error was reported.
- After the build, swap usage increased from approximately 1.1 GiB to 2.0 GiB of 2.0 GiB (12 KiB free). After user intervention and the test, swap was approximately 1.3 GiB used, 751 MiB free, with 11 GiB available RAM. No heap error was reported.
- `./script/e2e-local.sh up` recreated frontend and backend with the new images. `./script/e2e-local.sh filterTest '*ProfileOnboardingWorkflowTest' -PignoreFailuresInTests=false` reset the isolated DB but failed compiling the new test due to incorrect `kotlin.test` imports. Fixed imports to JUnit.
- `./script/e2e-local.sh filterTest '*ProfileOnboardingWorkflowTest' --reset-db=false -PignoreFailuresInTests=false`: 0 passed, 1 failed. The onboarding dialog appeared and navigation to the profile page succeeded, but `private-data.page.profile.create` did not appear after the PageObject's accordion click. Whether the test user already has an incomplete profile or the accordion closed because of a race is not established. The E2E services remain running.
- 2026-11-29: `CreateTestUserWorkflow` now checks the onboarding screen and creates a missing administrator profile through `PersonalDataPage`; an existing incomplete profile is not overwritten. `CreateProfileWorkflow` uses the onboarding dialog for a new user, and the profile PageObject waits for the create/edit state instead of blindly toggling the accordion. Files changed: `workflow/admin/create-test-user.kt`, `workflow/user/create-profile.kt`, `pageobjects/module/user/PersonalDataPage.kt`, `pageobjects/module/user/ProfileOnboardingPage.kt`.
- `./script/e2e-local.sh filterTest '*PaymentMandateAuthorizationWorkflowTest' --reset-db=false -PignoreFailuresInTests=false`: compiled; 0 passed, 1 failed. Test-user creation and its profile setup completed; execution reached `SharesPage.createShareType`, where the share-type chevron remained `opened=false`. This is not a successful mandate workflow; the administrator's create-profile branch is not independently demonstrated by this run.
- Local credential recording reached its write path and reported `e2e/build/private-e2e-runs/PaymentMandateAuthorizationWorkflowTest/admin-actions/run-6465454177095281624/user.log`; the run directory is mode `0700`. Do not publish this file. Existing `admin-actions` report directories remain present, including separate failure runs. No database reset was performed. After the run 11 GiB RAM and 754 MiB swap were available; no heap error was reported.
- 2026-11-29: Implemented the confirmed platform-owner exception. Only a user assigned `OWNER` in the exact root context `APPLICATION` bypasses the personal-profile requirement; an `OWNER` in a customer/tenant context remains subject to it. The own-profile response now carries `personalProfileRequired`, and the frontend uses that value after a successful profile read. The E2E profile scenario now expects the platform administrator to access the dashboard without being forced to create a profile.
- Added `PlatformOwnerBootstrapTests.profileRequirementExemptsOnlyTheApplicationRootOwner`; it checks the requirement predicate for a provisioned platform owner and a tenant owner with no profiles. Existing `ApplicationApiTests.registrationRequiresCompletePersonalProfile` still checks that a normal user is denied without a complete profile and allowed after completing it.
- Verification: `./gradlew :solawi-bid-backend:dbFunctionalTest :solawi-bid-backend:apiTest --tests '*PlatformOwnerBootstrapTests.profileRequirementExemptsOnlyTheApplicationRootOwner' --tests '*ApplicationApiTests.registrationRequiresCompletePersonalProfile'` completed successfully. The DB-functional task ran its full tagged group (all reports show zero failures); the API report contains the selected registration test with zero failures.
- Verification: `./gradlew :solawi-bid-frontend:compileKotlinJs` and `./gradlew :e2e:compileTestKotlin` completed successfully. The E2E browser workflow was not run and the isolated database was not reset. An initial invocation through the untagged `:solawi-bid-backend:test` task found no tagged tests and exited 1; the project-specific tagged tasks above are the correct targets.
- 2026-11-29: In preparation for the requested `ProfileOnboardingWorkflowTest`, `./script/e2e-local.sh build-backend` and `./script/e2e-local.sh build-frontend` both completed successfully and recreated their respective healthy E2E containers. No database reset or browser test was performed. Both image builds initially reported a plugin resolution failure before a later Gradle invocation succeeded.
- Resource pressure: available swap decreased from 755 MiB before the builds to 219 MiB afterward, with about 10 GiB RAM available and no active swap-out in a short `vmstat` sample. At the user's suggestion, two idle Gradle daemons were stopped; their Kotlin daemon also exited, increasing available RAM to about 16 GiB. No heap error occurred.
- Browser verification: `./script/e2e-local.sh filterTest '*ProfileOnboardingWorkflowTest' --reset-db=false -PignoreFailuresInTests=false` completed successfully: 1 passed, 0 failed, 0 skipped. The platform owner reached the dashboard without the onboarding dialog. Because the existing database was not reset and the owner's profile state was not established, this run does not independently prove the profile-free case. The test's new Gradle daemon was stopped afterward; isolated services remain running and about 228 MiB swap remained free.
- 2026-11-29: `ProfileOnboardingPage.openDashboardAndReadProfile()` now waits for the personal-profile API response while opening the dashboard. `ProfileOnboardingWorkflowTest` asserts that `all` is empty and `personalProfileRequired` is false before asserting the dashboard is accessible without the onboarding dialog.
- Verification: `./script/e2e-local.sh filterTest '*ProfileOnboardingWorkflowTest' --reset-db=false -PignoreFailuresInTests=false --rerun` completed successfully: 1 passed, 0 failed, 0 skipped. No database reset was performed. An initial run failed compilation because the PageObject lacked imports for `waitForApi` and `decodeBodyTo`; those imports were added before the successful run. No browser test ran during the failed compile attempt.
- The passing test confirms the configured E2E platform-owner account had no personal profile in the current isolated database at the time of the run and received the owner exemption. The test did not create or alter profile data. The isolated services remain running.
- 2026-11-29: `./script/e2e-local.sh filterTest '*ProfileOnboardingWorkflowTest' --reset-db=true -PignoreFailuresInTests=false --rerun` passed: 1 test, 0 failures. The isolated E2E database was reset; the test explicitly verifies that the platform owner has no personal profile and can reach the dashboard without the onboarding dialog. The development database was not reset.
- The Solyton task branch was committed and pushed at `6c061f0e`; its CI and deployment results have not been checked here. The corrected [manual backup run](https://github.com/doctor-smith/solawi-bid/actions/runs/46255995103/job/141324604570) succeeded, and the user confirmed selecting environment D.
- Next: keep normal-user profile-required coverage separate, and continue the outstanding Share Management workflows and tenant 403 / legal-entity 404 investigations as prioritized. Do not reset the E2E database without checking its current state. The AI Command handover has been updated separately.

## Current Phase / Workflow

**Phase 1 (Audit)** is complete (see matrix below). **Phase 2 is now complete and
verified**: `ShareSubscriptionApprovalWorkflowTest.kt` (the `@Develop @Workflow`-tagged
test, workflow B1) builds a fully isolated fixture organization from scratch —
organization creation, booking Banking/Distribution/Share Management, granting every
role on each application context, legal-entity + creditor-ID creation (as a two-step
create-then-edit flow, confirmed by the user to be the only supported production flow),
fiscal-year creation, share type/offer creation, distribution-point creation, member
subscription creation, and the final provider approval via Bulk-Edit — and **the whole
chain now passes in a real local run** (confirmed independently, see "Environment /
Build State"). This was a joint effort: the user fixed several issues directly in the
IDE (role-assignment, missing form fields, navigation stability, the `FY-1` year-0
default bug, a modal-identity/storage fix) while this session fixed the
legal-entity/creditor-identifier context-id mismatch (`CTX-1`/`CTX-2` below) and
updated the test to match the confirmed two-step legal-entity flow. See the Known
Issues Register for the full list.

## Files Inspected

- `.junie/plans/share-management-e2e-workflows.md` (Phase-1 planning doc, narrative source)
- `.junie/plans/shares-module-e2e-workflow-tests.md` (Phase-2 planning doc, claims Step 2 done, Steps 3-7 not done)
- `docs/share-management-workflows.md` (authoritative narrative reference, 320 lines)
- `solawi-bid-api-data/.../module/shares/data/internal/share-status-transitions.kt` (state machine, 203 lines)
- `solawi-bid-api-data/.../module/shares/data/internal/share-status.change-reason.kt` (ChangeReason/ChangedBy enums)
- `e2e/src/test/kotlin/**` (full listing — no shares tests exist)
- `e2e/src/test/kotlin/org/solyton/solawi/bid/module/user/UserManagementTest.kt` (reference pattern: `adminContext()`, `dismissStrayErrorDialogIfPresent`, unique-fixture naming)
- `solawi-bid-frontend/.../application/ui/page/shares/page.share-management-for-organizations.kt` (1790 lines — provider-facing shares page)
- `solawi-bid-frontend/.../module/shares/component/modal/modal.share-subscriptions.bulk-edit.kt` (638 lines — the *only* way to change subscription status from the provider UI)
- `solawi-bid-frontend/.../module/shares/component/dropdown/sharestatus.dropdown.kt` (defined but **not used** anywhere in the page)
- `solawi-bid-frontend/.../module/shares/component/list/share-subscriptions.personal.list.kt` (member/"USER"-facing subscription list — no status actions, no data-ids)
- `e2e/build.gradle.kts`, `gradle.properties`, `script/e2e-local.sh` (build/JVM/test-command audit)
- `git status` (working tree check)

## Files Changed

- Phase 1: created this progress file. No other files changed.
- Phase 2 (this and prior sessions): additive `data-id` instrumentation across several
  application/banking/organization-module UI files (see "Frontend `data-id`
  instrumentation added so far" below for the full list with exact strings).
- `e2e/src/test/kotlin/org/solyton/solawi/bid/module/shares/ShareSubscriptionApprovalWorkflowTest.kt`
  (new) — the fixture-building workflow test itself (see "Tests Implemented").
- `e2e/src/test/kotlin/util.kt` (modified by the user) — `clickOn`/`waitForLoadingToFinish`
  switched from one-shot Playwright `waitFor` to auto-retrying `assertThat(locator)...`
  assertions, to stabilize flaky test runs.
- **2026-10-22 (page-object extraction)**: `util.kt` gained four more shared `Page`
  extension functions (`dismissStrayErrorDialogIfPresent`, `clickIfPresent`,
  `navigateToOrganizationApplicationPage`, `withFailureDiagnostics`), moved out of the
  test class so any e2e test can reuse them. Six new page-object classes were added
  under `e2e/src/test/kotlin/org/solyton/solawi/bid/pageobjects/`:
  `OrganizationManagementPage`, `PrivateApplicationManagementPage`, `PersonalDataPage`,
  `BankingPage`, `DistributionPage`, `SharesPage` — each wrapping the UI actions for one
  admin page/module, reusable by future e2e tests across modules. See "Test
  Architecture" below for the rationale and conventions.
- `.junie/progress/share-managemet-e2e-progress-user.md` (new, added by the user) — the
  user's own working notes; kept as-is, untouched, and consolidated (not duplicated)
  into the "Known Issues Register" below.
- **2026-10-22 (B2 implementation)**: eight additive `data-id`s added across
  `page.banking-application-for-organizations.kt` (two bank-account `PlusButton`s +
  their `CardChevrons`), `form.banking.bank-account.kt` (account-type and is-active
  dropdowns), `form.sepa.upsert-sepa-collection.kt` (creditor-bank-account dropdown),
  and `form.update-sepa-mandate.kt` (SEPA-collection and status dropdowns) - all
  following the same no-business-logic-change pattern as every prior instrumentation
  change. New file `e2e/src/test/kotlin/org/solyton/solawi/bid/module/shares/PaymentMandateAuthorizationWorkflowTest.kt`
  (workflow B2), plus new methods on the `BankingPage`/`SharesPage` page objects.
- **2026-10-31 (VersionInfoTest enhancement)**: Updated `e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/VersionInfoTest.kt` to thoroughly test Environment ("DEV"), Username, FRONTEND/BACKEND sections, Version rows, and Commit rows in the Version Info overlay. Robust URL determination and safe JSON parsing were added to prevent HTML fallback decoding exceptions across CI and local E2E environments.
- **2026-10-27 (B4, B6, C2, D2 implementation & status transition refactoring)**: Added `AuctionClearanceWorkflowTest.kt` (workflow B4), `CancellationBeforeActivationWorkflowTest.kt` (workflow B6), `CancellationAfterActivationWorkflowTest.kt` (workflow C2), and `RolloverActivationWorkflowTest.kt` (workflow D2). Refactored status transitions and bulk status update handling in `page.share-management-for-organizations.kt` and `SharesPage.kt`.
- **2026-10-31 (E1 Ownership Transfer & Organization Member Modal integration)**: Added `addMember` method to `OrganizationManagementPage.kt` and created `AddMemberToOrganizationWorkflow.kt` to allow adding new members to an organization via the Organization Page modal. Updated `TransferSubscriptionOwnershipWorkflow.kt` and `TransferSubscriptionOwnershipWorkflowTest.kt` to invoke the `AddMemberToOrganizationWorkflow` step before transferring subscription ownership. All components compiled and verified with zero errors.
- **2026-10-31 (Rule 3b PageObject and TestComponent Abstraction Mandate)**: Updated operating rules in `.junie/rules/share-management-e2e.md` adding Section 3b requiring all UI interactions and modal handling to go strictly through PageObjects and typed `TestModal` / `TestComponent` abstractions. Created typed `TestModal` classes (`UpsertShareTypeModal`, `UpsertShareOfferModal`, `TransferOwnershipModal`, `UpsertShareSubscriptionModal`, `AttachOrUpsertSepaMandateModal`, `AttachSepaCollectionModal`, `ConfirmationModal`, `CreateOrganizationModal`, `ManageUserPermissionsModal`, `AddMemberModal`, `CreateUserModal`, `ConnectApplicationModal`) and `MembersCard` accordion across `SharesPage.kt`, `OrganizationManagementPage.kt`, `PrivateApplicationManagementPage.kt`, `UserManagementPage.kt`, and refactored workflows and workflow tests (`TransferSubscriptionOwnershipWorkflow.kt`, `TransferSubscriptionOwnershipWorkflowTest.kt`, `AddMemberToOrganizationWorkflowTest.kt`, `ShareSubscriptionApprovalWorkflowTest.kt`, `AuctionClearanceWorkflowTest.kt`, `CancellationAfterActivationWorkflowTest.kt`, `CancellationBeforeActivationWorkflowTest.kt`, `FailedAuthorizationWorkflowTest.kt`, `PaymentMandateAuthorizationWorkflowTest.kt`, `RolloverWorkflowTest.kt`, `RolloverActivationWorkflowTest.kt`) to eliminate raw Playwright locators on `page`. Added `assertThat(locator: Locator)` overload in `framework.kt`. Verified build and ran `TransferSubscriptionOwnershipWorkflowTest` (100% pass).

## Tests Implemented

- `ShareSubscriptionApprovalWorkflowTest` (`@Workflow`) — covers workflow B1
  (`PendingActivation` →(PROVIDER, NO_PAYMENT_MANDATE_REQUIRED)→ `Subscribed`), building
  its own fixture organization from scratch. **Implementation complete AND verification
  complete** — the full test passes end-to-end in a real local run (see "Environment /
  Build State" for the exact run). This is the first shares e2e test to go green. The
  `@Develop` tag was removed once the test stabilized, since it now runs as part of the
  regular `@Workflow` suite.
- The test now also creates a personal user profile (name/contact/address) as its first
  fixture step, via the new `PersonalDataPage` page object, and applies status/AHC
  filters on the Share Subscriptions list before asserting row visibility (more robust
  against unrelated rows from other test data).
- As of 2026-10-22, the test's UI-interaction logic was extracted into reusable page
  objects (see "Files Changed" and "Test Architecture" below); the test itself is now a
  thin orchestration of page-object calls.
- `PaymentMandateAuthorizationWorkflowTest` (`@Develop`, `@Workflow`) - covers
  workflow B2 (`PendingActivation` -> ... -> `Subscribed` via a SEPA payment-mandate
  authorization). **Implementation complete AND verification complete** - the user
  confirmed on 2026-10-23 that it passes end-to-end ("der zweite Testcase läuft jetzt
  auch"). Reuses `BankingPage`/`SharesPage` methods added for B2
  (`createCreditorBankAccount`, `createDebtorBankAccount`,
  `createShareOffer(..., ahcAuthorizationRequired = true)`, `attachSepaCollectionToOffer`,
  `attachSepaMandateToSubscription`). The user substantially reworked the test on top of
  this (see "Test Architecture" for the new per-test isolated-user pattern and
  page-object package restructuring) and changed the final assertion from a bulk-edit
  `SUBSCRIBED` check to confirming the attached SEPA mandate's collection
  key/reference-prefix is visible in the subscription list - a TODO comment in the test
  notes richer assertions (SEPA collection active, mandate visible on the Banking page)
  are still open for a future pass.
- `AuctionClearanceWorkflowTest` (`@Workflow`) — covers workflow B4
  (`PendingActivation` →(PROVIDER, SUBSCRIPTION_APPROVED)→ `ClearedForAuction` →(PROVIDER, SUBSCRIPTION_APPROVED)→ `Subscribed`).
  **Implementation complete AND verification complete** — full test passes end-to-end.
- `CancellationBeforeActivationWorkflowTest` (`@Workflow`) — covers workflow B6
  (`PendingActivation` →(PROVIDER, PROVIDER_CANCELLED_BEFORE_ACTIVATION)→ `Cancelled`).
  **Implementation complete AND verification complete** — full test passes end-to-end.
- `CancellationAfterActivationWorkflowTest` (`@Workflow`) — covers workflow C2
  (`Subscribed` →(PROVIDER, USER_CANCEL)→ `Cancelled`).
  **Implementation complete AND verification complete** — full test passes end-to-end.
- `RolloverActivationWorkflowTest` (`@Workflow`) — covers workflow D2
  (Shadow `PendingActivation` → `Subscribed` in FY2, triggering automatic companion transition of original subscription from `RollingOver` to `RolledOver` in FY1).
  **Implementation complete AND verification complete** — full test passes end-to-end.
- `TransferSubscriptionOwnershipWorkflowTest` (`@Workflow`) — covers workflow E1
  (Ownership Transfer: provider transfers an existing share subscription to another organization member).
  **Implementation complete AND verification complete** — full test passes end-to-end.

## Test Architecture

Page objects live under `e2e/src/test/kotlin/org/solyton/solawi/bid/pageobjects/`
(plain Kotlin classes, no `build.gradle` changes needed - see rationale below). The
original flat layout (`OrganizationManagementPage`, `PrivateApplicationManagementPage`,
`PersonalDataPage`, `BankingPage`, `DistributionPage`, `SharesPage` directly under
`pageobjects/`) is being evolved by the user into a nested structure mirroring the
app's own module layout, e.g. `pageobjects.application.dashboard.DashboardPage`,
`pageobjects.module.authentication.LoginPage`, `pageobjects.module.user.UserManagementPage`,
`pageobjects.shared.NavBar`. Both layouts currently coexist (imported via a mix of
`import org.solyton.solawi.bid.pageobjects.*` and explicit nested imports) as the
restructuring is still in progress. Each page object wraps a `Page` instance and
exposes one method per user action (e.g. `BankingPage.createFiscalYear(start, end)`),
using the same `data-id`-based locators as before.

This stays **in the test source set, not `main`**: the `e2e` module's
`build.gradle.kts` only declares Playwright/JUnit as `testImplementation`, no other
Gradle module depends on `:e2e`, and Page Objects are test infrastructure by
convention (same reasoning Gradle's own `java-test-fixtures` plugin exists for - that
plugin would only be needed if another *module* needed to depend on these page objects
from its own tests; today nothing does). Any class under `e2e/src/test/kotlin/**` can
already use any other class in that same source set without further wiring, exactly
like the pre-existing `util.kt` helpers.

**New since B2 (2026-10-23): per-test isolated user + `withUser`/`context.use`
helpers.** Rather than running every fixture step as `TEST_USER`,
`PaymentMandateAuthorizationWorkflowTest` now has an admin phase (logged in as
`TEST_USER`, using `UserManagementPage.createUserViaAdminUi` to create a disposable
e2e-only user, then logging out) followed by a user phase that logs in as that new
user (`withUser(testUser on browser) { ... }`) to run the rest of the fixture and the
actual workflow. `context.use { ... }` wraps a `BrowserContext` for
auto-closing/diagnostics scoping. `withFailureDiagnostics` was also extended to accept
a `reportDirectory: String` parameter, so admin-phase and user-phase diagnostics are
written to separate subfolders (e.g. `.../PaymentMandateAuthorizationWorkflowTest/admin-actions/`,
`.../user-actions/`) instead of overwriting one shared set of files. A code comment in
the test flags a known gap: there is currently no UI link to reach
`UserManagementPage` as a normal admin flow (missing rights/roles for `TEST_USER`),
so the test navigates there directly via `.load()`; the user's TODO is to grant the
right rights via a migration so this can go through a real navigation click instead -
tracked as `E2E-6` below.

**Known regression and fix during the page-object extraction (2026-10-22)**: a
`dismiss: Boolean = false` parameter had been added to `dismissStrayErrorDialogIfPresent`
shortly before that session (effectively disabling it, since every call site relies on
the default), which caused one flaky `TimeoutError` failure right after extraction. The
user fixed this by changing the default back to `dismiss: Boolean = true` in `util.kt`;
re-run confirmed the test passes again. No other behavior changed during the extraction.

**New framework in progress (2026-10-23): `framework.kt` + `StdTestUser.kt`.** Two new
files under `e2e/src/test/kotlin/org/solyton/solawi/bid/` introduce a lighter
Page-Object/user-session DSL: `TestPage` (base class for pages with a fixed URL,
exposing `load()`), `TestComponent`/`TestLink`/`TestDropdown` (typed wrappers around a
`Locator`, plus a `TestComponent`-aware `assertThat` overload), and `TestUser`
(`StdTestUser` for a freshly created, not-yet-logged-in user vs. `AdminTestUser` for the
existing `TEST_USER`), with `infix fun TestUser.on(browser): TestUserContext` building
the right kind of browser context for each, and `TestUserContext : AutoCloseable` so
`withUser(user on browser) { ... }` replaces manual `try/finally { context.close() }`.
`DashboardPage` already adopted the `TestComponent`/`TestLink` pattern for its cards
(`PrivateDataCard`, `OrganizationCard`, etc.). This session additionally: migrated
`PersonalDataPage` to extend `TestPage` (the only other page object with a fixed URL),
added four `TestLink` methods to `DashboardPage` for links previously read via raw
`page.getByDataId(...)`, and removed an unused `withUser` overload. The remaining
M1-era page objects (`BankingPage`, `SharesPage`, `DistributionPage`,
`OrganizationManagementPage`, `PrivateApplicationManagementPage`) still use the older
raw-`Locator`/`getByDataId` style and have **not** been migrated yet - this was a
deliberately small, scoped step, not a full rewrite.

## Exact Test Commands & E2E Local Environment (`e2e-local.sh`)

**Mandatory Rule:** Always use `./script/e2e-local.sh` to run E2E tests. Never run Gradle commands like `:e2e:test` directly, as running them directly targets the active development database and will affect or corrupt development data.

- Local docker E2E environment lifecycle: `./script/e2e-local.sh build|up|down|test`.
- Ad-hoc single-test iteration: `./script/e2e-local.sh filterTest "<gradle-test-pattern>"`.
- Tag-filtered runs: `./script/e2e-local.sh workflowTest` (whole `@Workflow` suite) or `./script/e2e-local.sh devTest` (just `@Develop`-tagged tests) — both automatically reset the E2E database beforehand.
- Frontend rebuild for E2E: `./script/e2e-local.sh build-frontend`.
- Direct Gradle execution (`./gradlew :e2e:test ...`): **Not recommended / strictly avoided** for E2E runs to prevent database state collision with local development.

## Environment / Build State

- `org.gradle.jvmargs=-Xmx2048m` in root `gradle.properties`; **no** per-module (`e2e`) JVM heap override in `e2e/build.gradle.kts`. No heap errors encountered in any run so far.
- **Update 2026-10-21**: the local E2E docker-compose environment *has* since been built and started (`./script/e2e-local.sh build` + `up`), and the `developmentTest` Gradle task (filters by the new `@Develop` tag, see `e2e/build.gradle.kts:167-178` and `script/e2e-local.sh:182-188,210`) was actually run against it:
  - Command: `./script/e2e-local.sh devTest` (resets the e2e DB first, then runs only `@Develop`-tagged tests).
  - Result: 2026-10-20 20:18, runtime ~80s, **1 test, 1 failure** —
    `org.solyton.solawi.bid.module.shares.ShareSubscriptionApprovalWorkflowTest` >
    "provider approves pending subscription without payment mandate (develop)".
  - Failure point: `ShareSubscriptionApprovalWorkflowTest.kt:323`, inside
    `createFiscalYearViaAdminUi` — `Locator expected not to be visible, waiting for
    locator("[data-id='banking.upsert-fiscal-years.modal']")` ... `unexpected value
    "visible"`, i.e. the fiscal-year modal's submit button does not close the modal.
    Root cause: `FY-1` in the Known Issues Register below.
  - Everything before that point — organization creation, booking
    Banking/Distribution/Share Management, granting every role on each application
    context, and legal-entity + creditor-ID creation — **passed**.
  - Raw results: `e2e/build/test-results/developmentTest/TEST-org.solyton.solawi.bid.module.shares.ShareSubscriptionApprovalWorkflowTest.xml`;
    diagnostics: `e2e/build/reports/tests/screenshots/{failure.png,failure-console.log,failure-network.log,failure.html}`.
- `git status --porcelain` additionally shows (beyond the pre-existing untracked files noted previously): `e2e/src/test/kotlin/org/solyton/solawi/bid/module/shares/ShareSubscriptionApprovalWorkflowTest.kt` (new), `e2e/src/test/kotlin/util.kt` (modified — `clickOn`/`waitForLoadingToFinish` now use `assertThat(locator)...` instead of one-shot `waitFor`), and `.junie/progress/share-managemet-e2e-progress-user.md` (new, the user's own working notes — kept as-is, untouched). These are all tracked as part of this effort, not stray files.
- **Update 2026-10-21, later in the same session**: after fixing `FY-1`, rebuilt the frontend
  image (`./script/e2e-local.sh build-frontend`, `BUILD SUCCESSFUL`) and re-ran
  `./script/e2e-local.sh devTest` once more:
  - Result: 2026-10-21 08:20 UTC, runtime 80.6s, **1 test, 1 failure** — same test, same
    assertion line (`ShareSubscriptionApprovalWorkflowTest.kt:323`), but a **different
    underlying symptom**: the `AssertionFailedError` itself still reports the
    `banking.upsert-fiscal-years.modal` locator resolving to **9** elements (matching the
    very first failure seen before any fix), yet the HTML page snapshot saved moments
    later by the test's own failure-diagnostics code shows only **1** matching element,
    fully rendered and visible, with no stray/overlapping error dialog. See `FY-2` in the
    Known Issues Register.
  - Confirms `FY-1` (the year-0 default) is a real, fixed bug, but it was **not** the
    (or not the only) cause of the modal failing to close — a second, deeper issue
    remains open and needs live diagnosis before it can be fixed.
- **Update 2026-10-22 (fully passing run)**: between sessions, the user fixed `FY-2`
  directly (a modal-identity fix — giving each rendered modal a stable Compose `key`
  based on its own id, plus separating the `modals` list out of the main `Application`
  state in `storage.kt` so a modal-list change doesn't require a full-state write), and
  this session fixed a related context-id mismatch in legal-entity/creditor-identifier
  handling (see `CTX-1`/`CTX-2` below) plus updated the test's legal-entity fixture step
  to match the only supported production flow (create legal entity first, then edit it
  to add the creditor id). Re-ran `./script/e2e-local.sh devTest`:
  - Result: 2026-10-22 08:07 UTC, runtime **95.6s**, **1 test, 0 failures, 0 errors —
    fully passing**.
  - The full fixture chain now completes successfully end-to-end: organization
    creation → booking Banking/Distribution/Share Management → granting roles →
    legal-entity + creditor-ID creation (two-step) → fiscal-year creation → share
    type/offer creation → distribution-point creation → member subscription creation
    (starts `PENDING_ACTIVATION`) → Bulk-Edit approval → subscription becomes
    `SUBSCRIBED`.
  - Three pre-existing, already-deferred background errors (`FE-1`/`FE-2`/`FE-3`,
    403/404/404 on `bank-accounts/all`, `legal-entities/personal`,
    `creditors/identifiers/by-legal-entity`) still appear in `failure-network.log`-style
    diagnostics but do **not** block the test — confirmed benign/cosmetic for a
    freshly created organization with no legal entity yet at the time those specific
    calls fire.
  - Raw results: `e2e/build/test-results/developmentTest/TEST-org.solyton.solawi.bid.module.shares.ShareSubscriptionApprovalWorkflowTest.xml`
    (`tests="1" failures="0" errors="0" time="95.645"`).

## Coverage Matrix

| # | Workflow | Expected transition | Existing test coverage | Verification status | Blockers | Next action |
|---|---|---|---|---|---|---|
| A1 | Share type creation | n/a (setup) | `ShareSubscriptionApprovalWorkflowTest.kt` (`createShareTypeViaAdminUi`) | **Verified** — passes as part of the full B1 run | None | Covered as a fixture helper; a dedicated standalone test is not planned |
| A2 | FY-specific share offer creation | n/a (setup) | `ShareSubscriptionApprovalWorkflowTest.kt` (`createShareOfferViaAdminUi`) | **Verified** — passes as part of the full B1 run | None | Covered as a fixture helper |
| A3 | Member subscribes to offer | → `PendingActivation` | `ShareSubscriptionApprovalWorkflowTest.kt` (`createShareSubscriptionViaAdminUi`) | **Verified** — passes as part of the full B1 run, subscription confirmed `PENDING_ACTIVATION` | None | Covered as a fixture helper |
| B1 | FY1 approval, no mandate | `PendingActivation` →(PROVIDER, NO_PAYMENT_MANDATE_REQUIRED)→ `Subscribed` | `ShareSubscriptionApprovalWorkflowTest.kt` | **Implementation complete AND verification complete** — full test passes (0 failures, 95.6s, 2026-10-22) | None | **Done.** Next: pick the next-highest-value workflow (e.g. B2 payment-mandate authorization, or D1 rollover) reusing this fixture chain |
| B2 | Payment-mandate authorization | `PendingActivation`→`AwaitingAhcAuthorization`→`Subscribed` | `PaymentMandateAuthorizationWorkflowTest.kt` | **Implementation complete AND verification complete** - confirmed passing by the user on 2026-10-23, via a SEPA-collection-attached + SEPA-mandate-attached fixture on top of B1's chain | None | **Done.** Note: final assertion checks the attached mandate's collection key/reference prefix rather than a direct `SUBSCRIBED` check; richer assertions (SEPA collection active, mandate visible on Banking page) are a noted TODO for a future pass |
| B3 | Failed authorization | `AwaitingAhcAuthorization`→(PROVIDER/SYSTEM, AUTHORIZATION_FAILED)→`Suspended` | `FailedAuthorizationWorkflowTest.kt` | **Implementation complete AND verification complete** — full test passes end-to-end | None | **Done.** |
| B4 | Auction clearance + final approval | `PendingActivation`→`ClearedForAuction`→`Subscribed` | `AuctionClearanceWorkflowTest.kt` | **Implementation complete AND verification complete** — full test passes end-to-end | None | **Done.** |
| B5 | Activation rejected → resubmission | `PendingActivation`→(PROVIDER, REQUIREMENTS_NOT_MET)→`ActivationRejected`; `ActivationRejected`→(**USER**, NEW_REQUIREMENTS)→`PendingActivation` | None | Not verified | **Second hop has no PROVIDER-permitted reason.** The only UI control for status changes (Bulk-Edit dropdown) hardcodes `ChangedBy.PROVIDER` and does `permissions[ChangedBy.PROVIDER]!!` — selecting `PendingActivation` as target here will throw `NullPointerException` client-side. See "Blockers" below. | **STOP — ask user** |
| B6 | Cancellation before activation (both actors) | `PendingActivation`→`Cancelled` (PROVIDER or USER reason) | `CancellationBeforeActivationWorkflowTest.kt` | **Implementation complete AND verification complete** (PROVIDER variant) — full test passes end-to-end | USER-actor status transitions blocked by actor hardcoding in UI | **Done** (provider variant). USER variant remains blocked. |
| C1 | Pause / resume | `Subscribed`→(**USER**, USER_PAUSED)→`Paused`; `Paused`→(**USER**, RESUME)→`Subscribed` | None | Not verified | **Both hops are USER-only — no PROVIDER permission at all.** No reachable, `data-id`-instrumented UI control exists for either hop (Bulk-Edit hardcodes PROVIDER → crashes; the member-facing `share-subscriptions.personal.list.kt` has no pause/resume action and no `data-id`s at all). | **STOP — ask user** |
| C2 | Cancel after activation | `Subscribed`→(USER/PROVIDER, USER_CANCEL)→`Cancelled` | `CancellationAfterActivationWorkflowTest.kt` | **Implementation complete AND verification complete** — full test passes end-to-end | None | **Done.** |
| C3 | Payment failure / recovery | `Subscribed`→`PaymentFailed`→`Subscribed`/`Suspended`/`Cancelled` | None | Not verified | All reasons here have PROVIDER/SYSTEM permission | Implementable |
| C4 | Suspension & resolution | `Subscribed`→`Suspended`→`Subscribed`/`ClearedForAuction`/`Cancelled` | None | Not verified | All PROVIDER/SYSTEM-permitted | Implementable |
| C5 | Invalid actions from terminal/incompatible states | e.g. rollover from `Cancelled` | None | Not verified | `Cancelled`/`RolledOver` have `emptySet()` transitions — worth checking whether the UI disables/rejects these or whether the Bulk-Edit dropdown blindly offers them (same crash class as B5/C1) | Needs UI inspection during implementation |
| D1 | Rollover: Subscribed → RollingOver, shadow created | `Subscribed`→(PROVIDER/SYSTEM, NEW_PERIOD)→`RollingOver` + shadow `PendingActivation` on FY2 offer | `RolloverWorkflowTest.kt` | **Implementation complete AND verification complete** — full test passes end-to-end | None | **Done.** |
| D2 | Shadow activation → original `RolledOver` | shadow `PendingActivation`→`Subscribed`; original `RollingOver`→(PROVIDER/SYSTEM, ROLLED_OVER)→`RolledOver` | `RolloverActivationWorkflowTest.kt` | **Implementation complete AND verification complete** — full test passes end-to-end | None | **Done.** |
| D3 | Missing next-year offer | rollover attempted with no FY2 offer | None | Not verified | Need to confirm in UI whether Bulk-Edit's offer dropdown for rollover simply has no FY2 entries (safe) or allows an invalid selection | Needs UI inspection |
| D4 | Ineligible source status (e.g. `Cancelled`) | no `RollingOver` transition defined | None | Not verified | Same class of question as C5/D3 | Needs UI inspection |
| D5 | Shadow cancellation → orphaned rollover | shadow `PendingActivation`→`Cancelled` (USER reason) while original stays `RollingOver` | None | Not verified | Shadow cancel-before-activation also has a PROVIDER reason (`PROVIDER_CANCELLED_BEFORE_ACTIVATION`), so provider-driven variant is testable | Implementable (provider variant) |
| E1 | Ownership transfer | `Subscribed`/`PendingActivation`→`Transfer`→`PendingActivation`/`Subscribed` | `TransferSubscriptionOwnershipWorkflowTest.kt` | **Implementation complete AND verification complete** — full test passes end-to-end | None | **Done.** |
| E2 | New owner's activation | depends on E1 | None | Not verified | Same as B1/B2 depending on path chosen | Implementable after E1 |
| E3 | Mandate mapping / authorization reset | implicit (no dedicated status) | None | Not verified | Needs to confirm if/how mandate-mapping removal is observable in the UI (no dedicated `ShareStatus`) | Needs UI inspection |
| E4 | SEPA mandate re-attach/update | implicit (no dedicated status) | None | Not verified | `modal.share-subscriptions.attach-or-upsert-sepa-mandate.kt` has `data-id`s | Implementable, same SEPA precondition as B2 |
| F1 | FY2→FY3 rollover (repeat) | same as D1/D2 against a separate FY3 offer | None | Not verified | Same as D1/D2 | Implementable after D1/D2 pattern proven |
| F2 | Paused/suspended source not rolled over | `Paused`/`Suspended` have no `RollingOver` transition | None | Not verified | Depends on resolving C1 (Paused is USER-only to reach in the first place) | Blocked transitively by C1 |
| F3 | Updated offer price effect on shadow | data-level, no status transition | None | Not verified | Implementable via offer edit + shadow inspection | Implementable |
| F4 | Unresolved rollover recovery | manual intervention, no SYSTEM transition out of `RollingOver` other than `ROLLED_OVER` | None | Not verified | Documentation-only scenario per docs §6 | Likely a documented-not-tested case |
| G1 | External import | `External`→(PROVIDER, IMPORT)→any internal status | None | Not verified | `shares.page.share-subscription.import-button` + `modal.share-subscriptions.import-share-data.kt` have `data-id`s | Implementable |
| G2 | Expired → PendingActivation | `Expired`→(**USER**, NEW_PERIOD)→`PendingActivation` | None | Not verified | USER-only, same actor-hardcoding issue as B5/C1 | **STOP — ask user** |

**Not e2e-testable without time manipulation** (confirmed consistent between docs and state machine, explicitly out of scope per existing plan and user guidelines): `ActivationRejected→Expired` (REJECTION_NOT_RESOLVED), `Paused→Expired` (PERIOD_END), `Suspended→Expired` (UNRESOLVED_PERIOD_END), `Subscribed→Expired` when driven by SYSTEM (SUBSCRIPTION_END, though a PROVIDER-driven variant of this same transition *is* reachable and in scope, see C-group).

## Known Issues Register

Consolidates `share-managemet-e2e-progress-user.md` (the user's own working notes, kept
as-is, untouched) with this session's own findings. Priority follows the triage done
this session: **P0** = actively blocking current progress, high-confidence root cause;
**P1** = real friction, safe to address now; **P2** = deferred by the user ("next
sprint"); **P3** = needs more live-environment diagnosis before any fix.

| ID | Area | Description | Priority | Status | Next action |
|---|---|---|---|---|---|
| FY-1 | Frontend (source code) | `UpsertFiscalYearsModal` silently defaulted the untouched start/end date field to `FiscalYear.default` (year 0/1, `fiscal-year.kt:16`) | P0 | **Fixed** — both `onInput` handlers now fall back to `guessedNextFiscalYear` instead of `FiscalYear.default`; also fixed a related display bug where the End field's placeholder incorrectly showed `guessedNextFiscalYear.start` (`banking.upsert-fiscal-years-modal.kt:109-146`) | Done; see `FY-2` for the real remaining blocker uncovered by re-running after this fix |
| FY-2 | Frontend (source code) | Even after `FY-1`, the fiscal-year modal (and other modals) could stay open after a successful submit, or fail to open at all, due to two compounding issues: (1) rendered modals in `ModalLayer`'s `roots().forEach { ... }` had no stable Compose identity across recompositions, and (2) the `modals` list lived inside the single monolithic `Application` state in `storage.kt`, so changing it required a full-state `write()`, racing with other in-flight recompositions | P0 | **Fixed by user** — (1) `evoleq/.../org/evoleq/compose/modal/modal.kt`: wrapped each root modal's `component()` call in `key(root.id) { ... }`; (2) `storage.kt`: pulled `modals` out into its own `remember { mutableStateOf(...) }`, read/written independently of the rest of `Application` (reference-identity check: `newApplication.modals !== modals`) | Done — confirmed fixed by the fully-passing 2026-10-22 run |
| CTX-1 | Frontend (source code) | `createCreditorIdentifier`/`updateCreditorIdentifier` dispatches in `page.banking-application-for-organizations.kt`'s `LegalEntity` composable passed `legalEntityState.legalEntityId` (the legal-entity row's own database id) as the permission-context key, but Banking's permission contexts are keyed by the **organization/provider id** everywhere else in the same file (e.g. `createFiscalYear(providerId.value, ...)`) — causing the backend to reject these calls with "No such context" for any freshly created organization | P0 | **Fixed this session** — both dispatches now also pass `providerId` alongside the real `legalEntityId` (backend/frontend action signatures extended to carry both ids: one for context resolution, one for the actual DB lookup), implemented jointly with the user | Done — confirmed fixed by the fully-passing 2026-10-22 run |
| CTX-2 | Frontend (source code) | The `GET /banking/creditors/identifiers/by-legal-entity` read route derived its permission context directly from the `legal_entity` query parameter, which (after `CTX-1`'s partial fix) could be the real legal-entity id rather than the organization id, still causing "No such context" 500s on this one read endpoint | P0 | **Fixed by user** — the route/action now also accepts the `provider` id and uses it for context derivation, matching the create/update routes | Done — confirmed fixed by the fully-passing 2026-10-22 run |
| LE-1 | E2E test code / confirmed production flow | The "create legal entity" dialog lets the user type a creditor id into the same form, but its `onOk` handler never dispatched creating it (only the separate "edit" dialog does) — attempting to fix this naively would require a legal-entity id that isn't known client-side until the create call completes | P1 | **Resolved by decision, not a code fix** — the user confirmed creditor-id entry is only ever supported via a later "edit" step, never combined with initial creation; `createLegalEntityWithCreditorIdViaAdminUi` in the test was updated to a two-step create-then-edit flow to match | Done |
| E2E-1 | E2E test code | Role assignment via the "manage permissions" modal did not work at all | P0 | **Fixed by user** — `grantOwnerPermissionViaAdminUi` now only checks *unchecked* boxes via `input[type='checkbox'][data-id^='manage-user-permissions.modal.role.']`, with a sanity check that at least one exists | None — monitor in future runs |
| E2E-2 | E2E test code | Some form fields were not filled in at all in certain flows (notably the legal-entity address form) | P0 | **Fixed by user** — `createLegalEntityWithCreditorIdViaAdminUi` now fills `#recipientName`/`#organizationName`/`#addressLine1`/`#addressLine2`/`#postalCode`/city | None — monitor in future runs |
| E2E-3 | E2E test code | No ad-hoc test-name/class filtering in `./script/e2e-local.sh` (only whole-tag commands like `devTest`/`workflowTest`) | P1 | **Fixed** — new `filterTest <pattern>` command added, forwarding to `./gradlew :e2e:test --tests "<pattern>"` with the same env vars as the other commands | Done |
| E2E-4 | E2E test code | `failure-network.log` entries capture the failing request's own URL but not the page URL the test was on when it failed | P1 | **Fixed** — `withFailureDiagnostics` now appends a `source-page-url: ${page.url()}` line to each logged entry | Done |
| E2E-5 | E2E test code | User selection in `UpsertShareSubscriptionModal` is unreliable in Playwright — the click sometimes doesn't register | P3 | Partially mitigated — `assertThat(selectedUser).hasValue(username)` moved right after the click | Keep monitoring; no further change until observed failing live |
| E2E-6 | E2E test code / possibly source code | No UI link lets `TEST_USER` reach `UserManagementPage` via a normal navigation click (missing rights/roles) — `PaymentMandateAuthorizationWorkflowTest` works around this with a direct `.load()` navigation (code comment left in place by the user) | P2 | Open — documented workaround in place, not blocking | User's own TODO: grant the right rights/roles to `TEST_USER` via a migration so the real navigation link becomes usable, then switch the test back to click-driven navigation |
| MDL-1 | Frontend (component design) | Some modals lack proper `data-id` attributes on form inputs or inner elements, requiring PageObjects to access form inputs via `locator.page()` instead of scoped modal locators. Additionally, generic `confirmationDialog` (rendering as `null.modal`) is reused for custom content instead of dedicated modal components. | P1 | Open (Frontend TODO) | Refactor inline confirmation dialog usages to dedicated modal components with proper root and input `data-id` attributes so PageObjects can scope all interactions strictly within their modal root `locator`. |
| FE-1 | Frontend (deferred) | `GET banking/bank-accounts/all` → 403 Access denied | P2 | Deferred to next sprint (per user) | Permission check fix, out of scope here |
| FE-2 | Frontend (deferred) | `GET banking/legal-entities/personal` → 404 No such legal entity party | P2 | Deferred to next sprint (per user) | Permission check fix, out of scope here |
| FE-3 | Frontend (deferred) | `GET banking/creditors/identifiers/by-legal-entity` → 500 "No such context" | P2 | Deferred to next sprint (per user) | Render-guard so the page only renders once a context entity is stored, out of scope here |
| UNK-1 | Unclear blame | General e2e flakiness: tests fail intermittently on fine production code; removing debug screenshots made failures *more* frequent (timing/race sensitivity, not a deterministic bug) | P3 | Open, needs live reruns to correlate | Continue the `assertThat(...)` auto-retry migration already underway; do not blindly re-add screenshots or arbitrary waits |
| UNK-2 | Unclear blame | Compose-for-Web form rerendering causes Playwright race conditions not seen in production | P3 | Open | No blanket fix proposed; same direction as UNK-1 |
| CLARIFY-1 | Needs clarification | "Page Reload does not really work on all pages" — data missing after full refresh vs. present when navigating by clicking | P3 | Needs clarification | Needs a concrete reproducing page/scenario from the user before any fix is attempted |
| CLARIFY-2 | Needs clarification | Using the dedicated Application card (Banking/Shares/Distribution) to reach the org-application page leads to an incomplete store "in some cases" | P3 | Needs clarification (user says "clarify which") | Needs the user to specify a concrete repro before any fix is attempted |

## Decisions Confirmed by User

1. USER-actor status transitions (pause/resume, activation-rejected resubmission, etc.):
   user will point out specific alternate Modifier Groups/actors in the Bulk-Edit modal
   "when explicitly needed" rather than answering exhaustively up front. Proceeding with
   clearly PROVIDER-driven workflows first; will come back to USER-only transitions
   individually as they're reached.
2. Local E2E docker environment: wait until the first test is fully implemented before
   starting `script/e2e-local.sh build`/`up` (confirmed by user).
3. `TEST_USER`'s organization does not have Share Management booked, and no existing
   organization accessible to `TEST_USER` has Banking + a fiscal year set up either
   (confirmed by user: "build from scratch").
4. User approved adding minimal, additive `data-id` test hooks to application-module
   production UI code (outside the shares module) where needed to automate the
   organization-setup admin flow, rather than having the user book applications
   manually each time.

## Frontend `data-id` instrumentation added so far (Phase 2)

- `solawi-bid-frontend/.../application/ui/page/application/private/private-application-management.kt`:
  added `dataId = "private-application-management.page.application.${application.name}.connect-button"`
  to the `ShareNodesButton` that opens the "connect application to organization" modal.
- `solawi-bid-frontend/.../module/application/component/modal/connect-application-to-organization-modal.kt`:
  added `dataId = "connect-application-to-organization.modal.organization-dropdown"` to the
  organization-picker `Dropdown` (options become `"...organization-dropdown.option.<key>"`).
- Confirmed (no change needed): `/app/management/organizations` already has
  `data-id="organization-management-page.button.create-organization"` on its "create
  organization" button; the resulting modal's name input has a plain HTML
  `id="organization-name"` (usable via `page.locator("#organization-name")`); and the
  generic `Modal` component's confirm button resolves to `"null.modal.submit-button"`
  when no custom `dataId` is passed to `Modal(...)` (confirmed by reading
  `solawi-bid-frontend/.../org/evoleq/compose/modal/modal-impl.kt`), which covers both
  this modal and the connect-application-to-organization modal.
- The `/app/management/organizations/with/shares` list page renders plain `<a>` links
  with the organization's name as link text (no `data-id` needed; a test can locate by
  link text) that navigate straight to `/app/management/organizations/{id}/share_management`.

## Fixture prerequisite chain for the first workflow test (B1) — fully mapped

Since no existing organization accessible to `TEST_USER` has Banking/Share
Management/Distribution booked, the fixture for every shares test needs, in order:
1. Create a brand-new organization with a unique name
   (`/app/management/organizations`, `organization-management-page.button.create-organization`
   + `#organization-name` + `null.modal.submit-button`). **Confirmed via backend code**
   (`createRootOrganization` in `solawi-bid-backend/.../module/user/schema/repository/organization.kt`):
   the creator (`TEST_USER`) is automatically inserted into `UserOrganization`, which is
   the exact table backing the `members` field (`val members by UserEntity via
   UserOrganization` in `user-management.organisation.kt`) — so `TEST_USER` is
   automatically eligible to be the "member" subscribing to a share offer in this new
   org, no separate member-management step needed.
2. Book the Banking application (`BANKING_APPLICATION_NAME = "BANKING"`) to it via the
   same `/app/management/private` connect-button + organization-dropdown + submit flow
   already used for Share Management.
3. Expand the "Fiscal Years" section on `/app/management/organizations/{id}/banking`
   (now `dataId="banking.page.fiscal-years.chevron"`, added by us) and create one via
   `dataId="banking.page.fiscal-years.create-button"` (added by us) + existing
   `upsert-fiscal-year.form.input.date.start`/`.end` (`type="date"` inputs, already had
   `data-id`s) + `null.modal.submit-button`.
4. Book the Share Management application the same way (connect-button
   `private-application-management.page.application.SHARE_MANAGEMENT.connect-button`).
5. Navigate to `/app/management/organizations/with/shares`, click the link matching the
   fixture's unique organization name (plain `<a>` text, no `data-id` needed) to land on
   `ShareManagementForOrganizationsPage`.
6. Create a share type: `shares.page.share-type.create-button` +
   `shares.modal.upsert-share-type.name-input`/`.key-input`/`.description-input` +
   `shares.modal.upsert-share-type.modal.submit-button`.
7. Create a fiscal-year-scoped share offer: `shares.page.share-offer.create-button` +
   `shares.modal.upsert-share-offer.fiscal-year-dropdown`/`.share-type-dropdown`/
   `.pricing-type-dropdown`/`.price-input` (FIXED pricing only)/
   `.ahc-authorization-required-dropdown` + `shares.modal.upsert-share-offer.modal.submit-button`.
8. **New blocker found**: creating a member subscription
   (`shares.page.share-subscription.create-button` →
   `modal.share-subscriptions.upsert.kt`, `dataId="shares.modal.upsert-share-subscription"`)
   also requires selecting a `DistributionPoint`
   (`shares.modal.upsert-share-subscription.distribution-point-dropdown`) — this field is
   mandatory in `validate()`/`update()` (`change.distributionPoint.new!!.distributionPointId`,
   would NPE on submit if never set) and distribution points only exist once the
   **Distribution** application (`DISTRIBUTION_APPLICATION_NAME`, a *fifth* module
   alongside Organizations/Banking/Users/Share-Management) is booked for the
   organization and at least one is created via
   `solawi-bid-frontend/.../application/ui/page/distribution/page.distribution-management-for-organizations.kt`
   (`createDistributionPoint` dispatch found there; exact button/input `data-id`s not
   yet verified). Once a distribution point exists, the subscription's "member" is
   picked via `shares.modal.upsert-share-subscription.user.<username>.select-button`
   (here: `TEST_USER`'s own username, since it's automatically a member — see point 1),
   fiscal year and share offer dropdowns, then
   `shares.modal.upsert-share-subscription.modal.submit-button`.
9. For B1 specifically: open Bulk-Edit on the new subscription, select target status
   `Subscribed` in the status dropdown (exact `data-id` not yet re-verified this
   session, approximately `shares.modal.bulk-edit.status-dropdown` per Phase-1 audit) —
   this picks `NO_PAYMENT_MANDATE_REQUIRED` automatically since it hardcodes
   `ChangedBy.PROVIDER` and takes the *first* `PROVIDER`-permitted reason for
   `PendingActivation`→`Subscribed`, which is `NO_PAYMENT_MANDATE_REQUIRED` (confirmed
   order in `share-status-transitions.kt` during Phase 1).

A dedicated `general_purpose` subagent (`banking-fiscal-year-flow-explorer`, handle
`agent-1`) confirmed the Banking application name/URL segment, the organization
dropdown's option-key format, the share-type/share-offer `data-id`s, and the
fiscal-year creation flow/`data-id`s (folded into the list above). The additive
`data-id` changes for fiscal-year creation (`CardChevrons` gaining an optional
`dataId` parameter threaded through `chevrons.kt`, plus the two banking-page call
sites) were implemented and the frontend was recompiled successfully
(`./gradlew :solawi-bid-frontend:compileKotlinJs` → `BUILD SUCCESSFUL`, no heap
issues, ~26s).

## Blockers & Unresolved Questions

1. **Actor-hardcoding bug in the Bulk-Edit status dropdown** (`modal.share-subscriptions.bulk-edit.kt`, the "Change status" section, ~lines 172-213): the dropdown lists **every** `ShareStatus` as a potential target (it iterates all keys of `shareStatusTransitionsWithPermissions`, not just the valid transitions from the current source status), and on selection does:
   ```
   targetStatusPermissions?.first { it.shareStatus == value }?.permissions[ChangedBy.PROVIDER]?.first()!!
   ```
   This hardcodes the actor to `PROVIDER` and non-null-asserts the result. For any transition where the state machine only grants the reason to `USER` (e.g. `Subscribed→Paused`, `Paused→Subscribed`, `ActivationRejected→PendingActivation`, `RollingOver→PendingActivation`, `Expired→PendingActivation`, `AwaitingAhcAuthorization→Cancelled` by USER, `Paused→Cancelled` by USER), selecting that target status in the UI will throw a client-side `NullPointerException` instead of performing the transition. Separately, selecting a target status that isn't a valid transition from the current source status at all (`.first {...}` finds nothing) would throw `NoSuchElementException`.
   - This blocks the **pause/resume workflow (C1)**, the **activation-rejected resubmission workflow (B5's second hop)**, the **rollover "member requests a change" workflow (D-group's USER_EVENTUAL_CHANGE hop)**, and **Expired→PendingActivation (G2)** from being e2e-testable through the provider UI as currently implemented.
   - The member-facing page (`share-subscriptions.personal.list.kt`) does not offer an alternative path either: it has no `data-id`s and its only action is a generic "Edit" button (enabled only in `PendingActivation`) that performs a plain field update, not a status-machine transition.
   - **Question for the user:** Is there another UI entry point for these USER-actor transitions that I haven't found (e.g. a different page, a notification/approval widget, or a workflow reachable only after certain preconditions)? If not, should these transitions be (a) documented as out-of-scope/blocked due to a frontend gap, (b) treated as a bug report to be filed separately without fixing production code in this E2E effort, or (c) fixed as a minimal, additive frontend change (make the actor selectable, or default to the first available actor for the chosen target) so they become testable — the last option would mean touching production logic, which these rules ask me to confirm with you first.

2. **Starting the local E2E environment**: `docker-compose.e2e.local.yml` is not currently running, and no shares tests exist yet to run. Before I can execute even the narrowest test command, `script/e2e-local.sh build` (docker image builds) and `up` are needed, which is a non-trivial, potentially slow operation. I have not started this yet and will only do so once the first test (see below) is implemented, to avoid idle/expensive environment time — flagging here in case you'd rather I start it now in parallel.

## Highest-Value Next Action

**Update 2026-10-27**: Workflows B1, B2, B3, B4, B6 (provider variant), D1, and D2 are implemented and verified. The remaining gaps to assess next are:
- **C2 (cancel after activation)**, **C3 (payment failure / recovery)**, and **C4 (suspension and resolution)**.
- **E1 (ownership transfer)** and **E4 (SEPA mandate update/re-attach)**.

## Session Log

One dated entry per work session, newest first, so future sessions don't have to
re-derive history from git diffs alone.

### 2026-11-01 (Documentation of Modal Data-ID Limitations & Confirmation Dialog Usage)

- Documented open TODO `MDL-1` in `.junie/rules/share-management-e2e.md` (Section 3b) and Known Issues Register (`.junie/progress/share-management-e2e-progress.md`).
- Noted that several frontend modals lack granular `data-id` attributes on form inputs or inner elements, requiring PageObjects to access form inputs via `locator.page()`.
- Noted that generic `confirmationDialog` (rendering as `null.modal`) is frequently reused for custom content instead of dedicated modal components with proper `data-id` roots.
- Refactored `TestWorkflow.runWith` implementations to return typed domain data objects (e.g. `Organization`, `UserProfile`, `ApiShareSubscriptions`, `ShareEnvironmentSetupResult`, `ApiShareSubscription`) instead of locators.
- Updated all E2E test status assertions to compare directly against `ShareStatus` data objects (e.g., `ShareStatus.Subscribed`, `ShareStatus.ClearedForAuction`, `ShareStatus.Cancelled`, `ShareStatus.Suspended`, `ShareStatus.AwaitingAhcAuthorization`).

### 2026-10-31 (Rule 3b: Mandatory PageObjects & Modal Component Refactoring)

- Updated Operating Rules (`.junie/rules/share-management-e2e.md`) to add Section 3b ("Mandatory PageObjects and TestComponent Abstractions"), prohibiting direct page/modal locator calls in workflow tests.
- Extracted and added typed `TestModal` classes in `SharesPage.kt`: `UpsertShareTypeModal`, `UpsertShareOfferModal`, `TransferOwnershipModal`, `UpsertShareSubscriptionModal`, and `AttachOrUpsertSepaMandateModal`.
- Extracted `AddMemberModal` class in `OrganizationManagementPage.kt`.
- Refactored `TransferSubscriptionOwnershipWorkflow.kt`, `SharesPage.kt` helper methods, and `OrganizationManagementPage.kt` to encapsulate modal interactions via typed component classes.
- Verified compilation and executed `TransferSubscriptionOwnershipWorkflowTest` via `./script/e2e-local.sh filterTest` — test PASSED end-to-end.

### 2026-10-31 (E1 Ownership Transfer & Organization Member Modal integration)

- Documented completed workflow E1 (`TransferSubscriptionOwnershipWorkflowTest.kt`).
- Updated progress tracking, Coverage Matrix (row E1), and implemented test list.
- Verified integration of `AddMemberToOrganizationWorkflow.kt` and `OrganizationManagementPage.kt` modal helper.
- All components compiled and verified with zero errors.

### 2026-10-28 (Enhanced Test Logging & Output Formatting)

- Enhanced Gradle test logging in `e2e/build.gradle.kts` and fixed `script/e2e-local.sh`:
  - Added custom Gradle `TestListener` to `tasks.withType<Test>().configureEach`.
  - Added colorized status badges (`✔ PASSED`, `✘ FAILED`, `⊘ SKIPPED`), execution duration per test (e.g. `[100.54s]`), class and method display names.
  - Added a formatted Test Results Summary block at the end of each test task with total count, pass/fail/skip totals, execution time, and failed test details.
  - Restored `reset_db()` function in `script/e2e-local.sh`.

### 2026-10-28 (E2E Local Environment documentation update)

- Updated progress tracking document to emphasize mandatory usage of `./script/e2e-local.sh` for E2E tests to prevent development database contamination.
- Added comprehensive section on `e2e-local.sh` lifecycle commands (`build`, `up`, `down`, `test`, `devTest`, `workflowTest`, `filterTest`, `build-frontend`).

### 2026-10-27 (B4, B6, D2 implementation & status transition refactoring)

- Verified implementation and coverage of additional Share Management E2E workflow tests:
  - `AuctionClearanceWorkflowTest.kt` (B4): PASSED.
  - `CancellationBeforeActivationWorkflowTest.kt` (B6, provider-driven cancellation): PASSED.
  - `RolloverActivationWorkflowTest.kt` (D2, shadow activation + automatic companion rollover transition): PASSED.
- Updated progress documentation, file lists, and coverage matrix.
- **Next action**: Evaluate and prioritize remaining C-group (C2 cancel after activation, C3 payment failure, C4 suspension) and E-group (E1 ownership transfer, E4 SEPA mandate re-attach) workflows.

### 2026-10-26 (B3 and D1 verification)

- Re-verified all four implemented Share Management E2E workflow tests against local docker environment (`./script/e2e-local.sh filterTest`):
  - `ShareSubscriptionApprovalWorkflowTest.kt` (B1): PASSED.
  - `PaymentMandateAuthorizationWorkflowTest.kt` (B2): PASSED.
  - `FailedAuthorizationWorkflowTest.kt` (B3): PASSED.
  - `RolloverWorkflowTest.kt` (D1): PASSED.
- Updated progress documentation and coverage matrix accordingly.
- **Next action**: Pick up workflow B4 (Auction clearance + final approval) or B6 (Provider-driven cancellation before activation).

### 2026-10-23 (later, framework review and cleanup)

- User asked for an assessment of two new framework files they wrote:
  `framework.kt` (`TestPage`/`TestComponent`/`TestLink`/`TestDropdown` base classes plus
  a `TestComponent`-aware `assertThat` overload) and `StdTestUser.kt` (`TestUser` sealed
  interface with `StdTestUser`/`AdminTestUser`, an `AutoCloseable` `TestUserContext`,
  `withUser`, and `infix on` functions for building a fresh-vs-pre-authenticated browser
  context depending on user type). Assessment: solid, idiomatic direction - the
  `AutoCloseable` context plus `.use{}` removes manual `try/finally { context.close() }`
  boilerplate, and the `AdminTestUser`/`StdTestUser` split cleanly models the two actual
  login paths needed.
- Applied three small, explicitly scoped ("sparsam") follow-ups with the user's
  approval, each verified via `:e2e:compileTestKotlin`:
  1. Unified `PaymentMandateAuthorizationWorkflowTest`'s admin phase to use
     `withUser(adminUser on browser) { ... }` (previously a manual
     `context.use { ... }` + removed `adminContext()` helper), matching the user
     phase's existing style; removed the now-unused `Files`/`BrowserContext` imports.
  2. Migrated `PersonalDataPage` to extend the new `TestPage(page, "app/private/data")`
     base class (the only existing page object with a fixed URL - the
     organization-scoped pages take a dynamic org id and can't use `TestPage` as-is).
  3. Added four small `TestLink`-returning methods to `DashboardPage` (`myAppsLink`,
     `bankingOrganizationManagementLink`, `distributionOrganizationManagementLink`,
     `shareManagementOrganizationManagementLink`), replacing four raw
     `page.getByDataId(...)` lookups in the B2 test with named, typed links - matching
     the `Card`/`TestLink` pattern the user had already started in `DashboardPage`.
- Also found and flagged (not fixed, per user's request) an unrelated, transient
  compile error the user introduced concurrently while extending `TestDropdown` in
  `framework.kt` (an incomplete `fun select()` with no body); the user finished it
  themselves and the build was confirmed green again before continuing.
- Removed the unused `withUser(user: TestUser, block: TestUser.() -> T)` overload from
  `StdTestUser.kt` (confirmed via a repo-wide search that it had no call sites) at the
  user's request, along with its leftover `// fun withUser` placeholder comment.
- **Next action**: resume with the next workflow (B3/B4/D1) on top of the now-cleaner
  framework, or continue the `TestPage`/`TestComponent` migration further if the user
  wants more page objects converted later.

### 2026-10-23 (B2 confirmed passing + user reworked the test)

- User confirmed `PaymentMandateAuthorizationWorkflowTest` (workflow B2) now passes
  end-to-end ("der zweite Testcase läuft jetzt auch").
- Between sessions, the user substantially reworked the test on top of the B2
  implementation from the previous entry: it now runs an admin phase (as `TEST_USER`)
  that creates a disposable e2e-only user via a new `UserManagementPage` page object,
  logs out, then runs the rest of the fixture and the actual B2 workflow logged in as
  that new user via new `withUser(testUser on browser) { ... }` /
  `context.use { ... }` test-framework helpers. `withFailureDiagnostics` now takes a
  `reportDirectory` parameter so admin-phase and user-phase diagnostics land in
  separate subfolders.
- Page objects are being reorganized into a nested package structure mirroring the
  app's own modules (`pageobjects.application.dashboard.DashboardPage`,
  `pageobjects.module.authentication.LoginPage`,
  `pageobjects.module.user.UserManagementPage`, `pageobjects.shared.NavBar`), alongside
  the original flat `pageobjects.*` classes from B1/B2 (`BankingPage`, `SharesPage`,
  etc.) - both coexist for now.
- The test's final assertion changed from checking the subscription row's status text
  directly to confirming the attached SEPA mandate's collection key/reference prefix is
  visible in the list; a TODO comment in the test flags that richer assertions (SEPA
  collection active, mandate visible on the Banking page) are intentionally deferred.
- New known issue logged (`E2E-6`): no UI link yet lets `TEST_USER` reach
  `UserManagementPage` through a normal click (missing rights/roles) - worked around
  with a direct page-load navigation, with a migration-based fix noted as a TODO.
- Updated this file throughout: "Tests Implemented", "Test Architecture" (new
  per-test-user pattern section), Coverage Matrix row B2 (now fully verified), and the
  Known Issues Register (new `E2E-6`).
- **Next action**: once the user has had a chance to finish the page-object
  restructuring, resume with the next workflow (B3/B4/D1), following whichever of the
  two page-object layouts the user settles on.

### 2026-10-22 (later still, B2 payment-mandate authorization)

- Investigated (via a read-only subagent plus direct source inspection) every UI
  element needed for workflow B2 on top of B1's fixture: creditor/debtor bank-account
  creation, attaching a SEPA collection to a share offer, and attaching/upserting a
  SEPA mandate on a subscription. Confirmed both status hops are PROVIDER-reachable
  (no actor-hardcoding blocker like B5/C1/G2), and that the SEPA collection's
  sequence-type/charge-bearer/is-active fields have safe Kotlin defaults and don't need
  any UI input at all.
- Added eight additive `data-id`s (no business-logic changes) across
  `page.banking-application-for-organizations.kt` (two bank-account `PlusButton`s and
  their `CardChevrons`), `form.banking.bank-account.kt` (account-type/is-active
  dropdowns - also confirmed via source that the account-type defaults to `DEBTOR` and
  `isActive` starts unset, so both dropdowns must be explicitly clicked once even when
  keeping the default value, or the form's internal `!!` validation throws silently and
  the submit button never activates), `form.sepa.upsert-sepa-collection.kt` (bank
  account dropdown), and `form.update-sepa-mandate.kt` (collection/status dropdowns).
  Frontend recompiled cleanly after each change.
- Added `createCreditorBankAccount`/`createDebtorBankAccount` to `BankingPage`, and
  `attachSepaCollectionToOffer`/`attachSepaMandateToSubscription` to `SharesPage`, plus
  an `ahcAuthorizationRequired` parameter on `SharesPage.createShareOffer` (defaults to
  `false`, preserving B1's behavior).
- Wrote `PaymentMandateAuthorizationWorkflowTest.kt`, reusing all six existing page
  objects. `:e2e:compileTestKotlin` succeeds.
- User took over live debugging/iteration themselves and re-added the `@Develop` tag
  for fast single-test iteration (same convention B1 used before it stabilized); also
  switched the page-object imports to a wildcard (`import
  org.solyton.solawi.bid.pageobjects.*`) for convenience.
- **Next action**: wait for the user's live-run findings on B2 before making further
  changes; once it passes, remove the `@Develop` tag (matching B1's precedent) and move
  on to the next workflow (B3/B4/D1).

### 2026-10-22 (later, page-object extraction)

- User asked to extract the test's UI-interaction helper functions into reusable page
  objects, so other e2e tests/modules can reuse them, and asked whether `main` vs. the
  test source set is the right place for this (common Playwright/Selenium practice).
- Investigated `e2e/build.gradle.kts` and `settings.gradle.kts`: confirmed Playwright is
  `testImplementation`-only and no other module depends on `:e2e`, so the test source
  set already supports full reuse across test classes without any `build.gradle`
  changes - recommended staying there (or `java-test-fixtures` if cross-module reuse is
  ever needed), and the user agreed.
- Moved four generic helpers into `util.kt` as `Page` extension functions
  (`dismissStrayErrorDialogIfPresent`, `clickIfPresent`,
  `navigateToOrganizationApplicationPage`, `withFailureDiagnostics`) and created six
  page-object classes under `org.solyton.solawi.bid.pageobjects`
  (`OrganizationManagementPage`, `PrivateApplicationManagementPage`,
  `PersonalDataPage`, `BankingPage`, `DistributionPage`, `SharesPage`).
- Discovered the test file had changed substantially in parallel (user's own edits): the
  `@Develop` tag was dropped, a new personal-profile creation step and status/AHC filter
  interactions were added, and a `dismiss: Boolean = false` parameter had quietly
  disabled `dismissStrayErrorDialogIfPresent`. Per the user's explicit instruction,
  carried all of this over as-is into the extraction rather than reverting it.
- Rewired `ShareSubscriptionApprovalWorkflowTest.kt` to use the new page objects;
  `:e2e:compileTestKotlin` succeeded, but the first live re-run failed with a
  `TimeoutError` caused by the disabled dismiss logic. The user fixed this by changing
  the default back to `dismiss: Boolean = true`; a second run passed cleanly
  (`./script/e2e-local.sh filterTest "org.solyton.solawi.bid.module.shares.ShareSubscriptionApprovalWorkflowTest"`).
- **Next action**: pick up the next workflow (B2 payment-mandate authorization, or D1
  rollover) as a new test class, reusing these page objects instead of duplicating UI
  logic.

### 2026-10-22

- User confirmed the first shares e2e test (`ShareSubscriptionApprovalWorkflowTest`,
  workflow B1) is passing completely after further fixes made directly in the IDE,
  including a fix for `FY-2` (giving each modal a stable Compose `key` based on its own
  id in `evoleq/.../modal.kt`, and separating the `modals` list out of the monolithic
  `Application` state in `storage.kt` so modal-list changes don't require a full-state
  write — see `facts.storage.md`).
- This session additionally diagnosed and fixed a context-id mismatch
  (`CTX-1`/`CTX-2`): Banking's `createCreditorIdentifier`/`updateCreditorIdentifier`
  dispatches and the `by-legal-entity` creditor-identifier read route were using the
  legal entity's own database id for permission-context resolution instead of the
  organization/provider id used everywhere else in the Banking module, causing
  "No such context" errors for freshly created organizations — fixed jointly with the
  user by passing both ids explicitly (one for context, one for the DB lookup).
- Confirmed with the user that entering a creditor id together with a brand-new legal
  entity in one combined step is **not** a supported production flow; updated
  `createLegalEntityWithCreditorIdViaAdminUi` in the test to the correct two-step
  create-then-edit flow (logged as `LE-1`, resolved by decision).
- Re-ran `./script/e2e-local.sh devTest` independently to verify: **1 test, 0
  failures, 0 errors, 95.6s** — `ShareSubscriptionApprovalWorkflowTest` now passes
  end-to-end for the first time.
- Updated this file throughout: header/phase summary, "Tests Implemented", "Exact Test
  Commands", "Environment / Build State", Coverage Matrix rows A1-A3/B1, the Known
  Issues Register (`FY-2`/`CTX-1`/`CTX-2`/`LE-1` all marked fixed/resolved), and this
  "Highest-Value Next Action" section.
- **Next action**: pick up workflow **B2** (payment-mandate authorization) as the next
  test, reusing the now-verified fixture chain; confirm the SEPA/bank-account
  precondition in the test environment first (per the existing plan's "Risks" section)
  before implementing.

### 2026-10-21

- Reviewed the working tree and both progress files against the actual latest
  `developmentTest` run artifacts (JUnit XML + `failure-network.log`/`failure.png`,
  dated 2026-10-20 20:18) to confirm what the user had changed/fixed directly in the
  IDE since the last agent session.
- Confirmed: role-assignment fix and missing-form-fields fix (both now **Fixed by
  user**, see `E2E-1`/`E2E-2` in the Known Issues Register), click-driven navigation
  (new `@Develop`-tagged test function), `assertThat(...)`-based stabilization in
  `util.kt`, and the context-header addition to `failure-network.log` are all present
  in the working tree as described by the user.
- New finding this session: identified the root cause of the current blocker (`FY-1`)
  via read-only inspection of `banking.upsert-fiscal-years-modal.kt` and `fiscal-year.kt`
  — the untouched date field silently defaults to a year-0/year-1 value, likely
  triggering a Compose-Web remount race that leaves the fiscal-year modal's submit
  non-functional.
- Triaged all open items (this session's and the user's) into a prioritized table and
  consolidated everything into this file's new "Known Issues Register".
- Updated the Coverage Matrix (rows A2, B1), "Environment / Build State" (recorded the
  actual `developmentTest` run instead of the stale "not yet executed" note), "Files
  Changed" and "Tests Implemented" (both were stale "none yet" placeholders).
- Fixed `FY-1` in `banking.upsert-fiscal-years-modal.kt` (both date fields now fall back
  to `guessedNextFiscalYear` instead of the year-0 `FiscalYear.default`, plus a related
  End-field display bug), confirmed via `:solawi-bid-frontend:compileKotlinJs`.
- Added the `filterTest <pattern>` command to `script/e2e-local.sh` (`E2E-3`, fixed) and
  a `source-page-url` field to every `failure-network.log` entry in
  `ShareSubscriptionApprovalWorkflowTest.kt`'s `withFailureDiagnostics` (`E2E-4`, fixed);
  both verified via `bash -n`/`:e2e:compileTestKotlin`.
- Rebuilt the frontend image and re-ran `./script/e2e-local.sh devTest`: the test still
  fails at the same line (`ShareSubscriptionApprovalWorkflowTest.kt:323`), but the
  symptom changed — `FY-1` is confirmed fixed, yet the fiscal-year modal still doesn't
  close after a correctly filled, successful submit. The failure message itself reports
  9 matching DOM elements at the moment of the timeout, while the HTML snapshot saved
  moments later shows only 1 (visible, no overlapping dialog). Logged as new item `FY-2`.
- **Next action**: `FY-2` needs live, click-by-click diagnosis of the `Modals<Int>`
  storage/removal and recomposition path in `modal-impl.kt`/
  `banking.upsert-fiscal-years-modal.kt` before any further fix is attempted — this is
  beyond safe guessing and should be the first thing picked up next session, ideally
  with the user's input on whether this `Modals<Id>` pattern has caused similar
  "stuck open" symptoms elsewhere in the app.

## Integrated auction result test / SMA-475 — 2026-12-01

- Reworked `sameNamesKeepDistinctResultsAndImportAndExportCanBeRepeated` in
  `solawi-bid-backend/src/test/kotlin/org/solyton/solawi/bid/module/bid/routing/share-auction-routing-tests.kt`
  into named import, bidding, preview, acceptance, export, and persistence-verification
  phases. Typed phase records retain scenario data; `HttpClient` and `Database` are
  carried separately as execution context. The changes follow Chapter 7,
  `Tests as Readable Workflows`, from `doctor-smith/compositional-software-architecture`
  at source commit `50eb3656e849cf266224f9bae482c5d143a00383`, without adding
  `evoleq.toolkit` or a new dependency.
- Existing distinct-subscription mapping, concurrent repeated imports/exports,
  no-write preview, prices, statuses, status-history cardinality, unaffected foreign
  subscription, and persisted re-export assertions were preserved.
- Verification: `./gradlew :solawi-bid-backend:apiTest --tests org.solyton.solawi.bid.module.bid.routing.ShareAuctionRoutingTests -PignoreFailuresInTests=false`
  completed successfully. XML report
  `solawi-bid-backend/build/test-results/apiTest/TEST-org.solyton.solawi.bid.module.bid.routing.ShareAuctionRoutingTests.xml`
  records 4 tests, 0 skipped, 0 failures, and 0 errors. `git diff --check` passed.
- Junie did not run browser E2E tests or touch the shared E2E instance. CSV browser
  download and the integrated-auction browser workflow remain assigned to the review
  agent; API-routing success does not establish those browser behaviors.

## SMA-475 review return handoff 02 — 2026-12-01

- Accepted `SMA-475-REVIEW-UEBERGABE-02` as Junie, Implementor. Review run on
  `977a2772d09a6c134e57ddc9c20b5376f6aaa277` failed at CSV column `Bieter-ID` before
  persisted writeback, status history, and repeated-export assertions were reached.
- Root cause confirmed in
  `solawi-bid-frontend/src/jsMain/kotlin/org/solyton/solawi/bid/module/bid/action/export-bid-round-results-action.kt`:
  its manual API-to-domain conversion dropped `bidderId`, even though the shared
  `ApiBidRoundResults.toDomainType()` mapper preserves it.
- Updated the action writer to call `toDomainType(true)`. Added an action-writer
  regression test in
  `solawi-bid-frontend/src/jsTest/kotlin/org/solyton/solawi/bid/module/bid/service/export-results-tests.kt`:
  same-email results retain separate IDs in CSV, download is requested, and a
  standalone result keeps the original CSV columns without an ID column.
- Test-first evidence, command
  `./gradlew :solawi-bid-frontend:jsBrowserTest --tests org.solyton.solawi.bid.module.bid.service.ExportResultsTests -PignoreFailuresInTests=false`:
  after correcting the test fixture's missing serializer setup, it failed on the exact
  expected/actual CSV difference (expected ID header and values; actual header and
  rows omitted them). After the production fix, the same command passed: 3 tests,
  0 skipped, 0 failures, 0 errors. XML report:
  `solawi-bid-frontend/build/test-results/jsBrowserTest/TEST-org.solyton.solawi.bid.module.bid.service.ExportResultsTests.xml`.
- `git diff --check` passed. No E2E browser rerun was performed; the review instance
  requires coordination and the previous browser run did not verify persisted
  writeback/history/repeated export. Those assertions remain the next review-agent
  check. No database reset or shared-instance modification occurred.

## SMA-475 automatic writeback — 2026-12-01

- Junie posted the implementation plan to Jira comment 11792. Automatic writeback
  and the focused H2 error/recovery tests are implemented; review handoff is in
  Jira comment 11793 (`SMA-475-IMPLEMENTIERUNG-UEBERGABE-05-edc0d429`).
- The pre-existing routing-test assertions check prices, statuses and history immediately
  after acceptance and before export. The prior focused run failed at line 124.
- Changes in `bid-round.kt` and `share-auction.kt` invoke the existing
  validated share writeback with the accepting actor in the acceptance transaction;
  the export path retains recovery for accepted legacy auctions.
- User reported 13 GB free RAM and nearly full swap; `./gradlew --status` reported
  two idle Gradle daemons. No parallel build was launched and no heap setting changed.
- The targeted test after the fix passed (1 test); full focused routing run:
  `./gradlew :solawi-bid-backend:apiTest --tests org.solyton.solawi.bid.module.bid.routing.ShareAuctionRoutingTests -PignoreFailuresInTests=false`
  passed with 6 tests, 0 skipped, 0 failures and 0 errors. XML evidence is
  `solawi-bid-backend/build/test-results/apiTest/TEST-org.solyton.solawi.bid.module.bid.routing.ShareAuctionRoutingTests.xml`.
- H2 tests cover writeback before export, latest bids across rounds, duplicate/missing/
  foreign mappings, invalid state and permissions with rollback, legacy recovery,
  repeated imports/exports and CSV-only. Browser E2E and MySQL verification remain
  open for review; the shared review instance has not been touched.
- The first commit attempt was blocked by Detekt's `ReturnCount` in `exportResults`;
  Junie restructured the return without changing behavior and reran the six routing
  tests successfully before retrying the commit.
- The user clarified that admitted non-bidders must receive benchmark plus solidarity
  contribution and asked about the `Subscribed` status. Both are already handled by
  the acceptance writeback. Added a focused case: one bidder pays 80, one non-bidder
  receives 100 + 25 = 125, both become `Subscribed` before any export, and export
  does not alter their snapshots or history. The same routing command then passed
  with 7 tests, 0 skipped, 0 failures and 0 errors; browser/MySQL proof remains open.
- Fix commit `b35d420319c4930282f7bb006a7c9861f96ea5d2`, review target commit
  `edc0d42910be024aecc953bc65783385d35927d4`. Next: the review agent verifies
  writeback for bidders and non-bidders before export and the CSV-only browser flow;
  coordinate any independent MySQL check and avoid shared-instance interference.

## SMA-475 automatic writeback E2E assertions — 2026-12-01

- Junie updated `IntegratedAuctionWritebackWorkflowTest.kt` using the existing
  setup workflows, auction PageObjects and `ShareSubscriptionReads`. Three uniquely
  identified subscriptions share a display name: two bid 100 and 150, the third
  does not bid and receives benchmark 80 plus solidarity 20.
- After successful acceptance and before explicit completed-round export, the test
  checks each persisted price, `Subscribed` status and provider approval history.
  Both exports check unchanged subscriptions and history; the CSV checks bidder IDs,
  prices and the non-bidder flag. `AuctionPage.kt` waits for the acceptance response.
- `./gradlew :e2e:compileTestKotlin` completed successfully; this is compilation,
  not browser verification. Beforehand Java 21 was available, Gradle daemons were
  idle, RAM available was 9.9 GiB and swap free was 57 MiB; no heap changes were made.
- The review agent must run the updated integrated workflow using the isolated E2E
  script after coordination, verify the assertions before export and repeated exports,
  and also cover the separately pending CSV-only browser flow. Junie did not run E2E,
  reset a database, or touch the shared review instance. MySQL evidence remains open.

## SMA-475 Subscription-ID and integrated browser verification — 2026-12-01

- Junie implemented the user's clarification: integrated results carry the related
  `shareSubscriptionId`, and CSV exports use `Subscription-ID`, not `Bieter-ID`;
  `Email` identifies the user. The internal bidder ID remains available for mapping.
  The automatic transaction on acceptance is independent of CSV export.
- On uncommitted changes based on `74b50f0adb66d98e5796afb71db1b6547c74d368`,
  `./gradlew :solawi-bid-backend:apiTest --tests org.solyton.solawi.bid.module.bid.routing.ShareAuctionRoutingTests -PignoreFailuresInTests=false`
  passed 7 tests; `./gradlew :solawi-bid-frontend:jsBrowserTest --tests org.solyton.solawi.bid.module.bid.service.ExportResultsTests -PignoreFailuresInTests=false`
  passed 3 tests. An earlier JS run failed due to a test expectation for the JS
  representation of `10.0`; its corrected expectation passed. `:e2e:compileTestKotlin`
  and `git diff --check` also passed.
- With the user's permission, Junie rebuilt both E2E service images from the current
  worktree and recreated only frontend and backend in the review environment; the
  MySQL container was not reset. The image revision `worktree-74b50f0a-subscription-id`
  identifies uncommitted changes and is not a commit SHA. The backend image build's
  optional dependency-warming step reported an unresolved plugin and ignored that
  error; the required subsequent image build completed successfully.
- `./script/e2e-local.sh filterTest org.solyton.solawi.bid.test.module.auction.IntegratedAuctionWritebackWorkflowTest --reset-db=false -PignoreFailuresInTests=false`
  passed 1 test, 0 skipped. Against MySQL, it verified import idempotence; prices,
  `Subscribed` status and history for two bidders and one non-bidder immediately
  after acceptance and before explicit export; correct subscription IDs in CSV; and
  unchanged subscriptions and history after both exports. The test created isolated
  test data. Report: `e2e/build/test-results/test/TEST-org.solyton.solawi.bid.test.module.auction.IntegratedAuctionWritebackWorkflowTest.xml`.
- Separate CSV-only browser verification and independent review remain open; the
  backend and frontend tests cover CSV-only behavior without a browser workflow.
  Next: commit the verified work if requested and coordinate the remaining review.

## SMA-475 CSV-only browser check — 2026-12-01

- Junie ran `./script/e2e-local.sh filterTest 'org.solyton.solawi.bid.test.module.auction.CreateAuctionWorkflowTest.provider downloads accepted CSV auction results without Share Management' --reset-db=false -PignoreFailuresInTests=false`
  against the previously approved E2E instance with the uncommitted worktree images
  identified above. It created isolated test data and did not reset the database.
- The stopped-round CSV download returned HTTP 200 and the test validated the two
  bids, 100 and 150. The completed-round download after acceptance was not verified:
  its button remained disabled, so the test failed (1 failure, 0 skipped). The test
  did not assert absence of ID columns or independently prove absence of share write
  permission. Report: `e2e/build/test-results/test/TEST-org.solyton.solawi.bid.test.module.auction.CreateAuctionWorkflowTest.xml`.
- The user suspects a permissions issue, but the cause is unconfirmed, and requested
  investigation outside this ticket. Next: separately investigate the disabled
  completed-round download and obtain the missing CSV-only browser evidence if needed.
