# SMA-647 · Release Acceptance

Stack after SMA-646. Provision the environment first. Merging this enables a required check. Without the configuration below, new main and hotfix CI runs cannot qualify for release.

## Signed production clone after INT smoke

Enable the repository variable INT_HANDOFF_ENABLED=true only after the
protected snapshot provider and pinned installation package are provisioned.
Staging uses the existing SERVER_USER, SERVER_ADDRESS and SERVER_KEY.
Set Q_ADAPTER_B64 as a Staging secret and Q_ADAPTER_SHA256 as its digest
variable. The main deploy installs the adapter before capture. The installer
prints only the producer public key and its fingerprint on success. The main deploy
uses the verified SSH host key in Q_KNOWN_HOSTS and calls the installed
application backup adapter synchronously before replacing containers. Its
failure stops deployment. The existing system backup stays separate.

After smoke, ReleaseAcceptance waits up to 35 minutes for the signed
anonymized PROD export for this exact push run and attempt. The pre-deployment Q backup stays separate for recovery. Configure Q_HOST,
Q_KNOWN_HOSTS and Q_ATTEST_PUBLIC independently of the payload, and the
restricted RELEASE_ACCEPTANCE_Q_SNAPSHOT_READER SSH credential and RELEASE_ACCEPTANCE_Q_SNAPSHOT_IDENTITY age
identity as protected secrets. These keys cannot read or decrypt the source
backup. Pin the approved SQL independently with ANON_PROD_SNAPSHOT_SHA in both repositories.
Ops checks the approval window before signing. Use the preconfigured clone owner.
The signed binding and report are public, so keep secrets out of metadata.
No snapshots are uploaded. A signed handoff failure cannot trigger fallback.

## Acceptance credentials

CI names each secret explicitly in the reusable workflow call. Keep the
caller and workflow_call.secrets declarations in sync. The ReleaseAcceptance
environment still governs access. A same-name environment secret takes
precedence over the repository value, so avoid stale duplicates.

| CI source | Snapshot secrets | Test password |
| --- | --- | --- |
| main, signed production clone | RELEASE_ACCEPTANCE_Q_SNAPSHOT_READER, RELEASE_ACCEPTANCE_Q_SNAPSHOT_IDENTITY | ACCEPTANCE_TEST_PASSWORD |
| hotfix, approved clone | ANON_PROD_SNAPSHOT_URL | ACCEPTANCE_TEST_PASSWORD |

Candidate download and GHCR login use the automatic GitHub token with
Actions and Packages read permissions. Manual dispatch selects credentials
by source. For main the job checks for ACCEPTANCE_TEST_USER and ACCEPTANCE_TEST_PASSWORD
before waiting for the snapshot. A missing credential blocks acceptance.

## Production clone provisioning

Use a protected ReleaseAcceptance environment limited to main and reviewed hotfix branches. Use fresh hosted Linux runners. Never expose a live DB, real credentials or raw dumps to Actions. A trusted upstream process must create anonymized, credential-rotated single-schema MySQL dumps, remove external jobs, replace access tokens, and provide a non-production owner account with a completed profile. Confirm the snapshot is current before testing and rotate URL and digest together. Do not use the test pipeline to anonymize production. Snapshot generation and verification of anonymization are external prerequisites.

- The Ops environment secret ANON_PROD_SNAPSHOT_URL (application environment for hotfixes) supplies a short-lived HTTPS link to approved SQL exports. No redirects.
- Environment variable ANON_PROD_SNAPSHOT_SHA contains the trusted lowercase SHA-256 value for the exact uncompressed SQL. Use ACCEPTANCE_TEST_USER and ACCEPTANCE_TEST_PASSWORD for both paths. Set ACCEPTANCE_CONFIG_ID in Ops for main and here for hotfixes. Change the latter whenever configuration, fixtures or feature flags change.
- Compose uses the existing E2E service names, isolated network and loopback ports. No persistent runner. Setup through Kotlin workflows occurs after startup migrations. Every pre-existing table must retain its row count. This deliberately blocks legitimate count changes for review and cannot detect all content changes.
- On main the automatic job follows successful Staging smoke tests. On hotfix branches it follows successful image publication without updating Develop. Manual dispatch selects the same branch and a push run ID with its candidate artifact. A standalone run never grants production approval.
- The full tagged suite always runs. RA-001 compares the visible member lists of two separately created organizations using different providers. RA-002 checks persistence after a fresh login. This is initial coverage only. No claim of complete authorization or migration coverage.
- Use one test class per matching filename and the existing annotation layout for report discovery. Unrecognized or missing results block. Reports contain metadata and outcomes only. Do not upload logs, XML or screenshots from a clone to the public repository.
- Shadow Mode uses the previous Actions report on this branch and the full source SHA as a conservative dependency boundary. Even documentation changes invalidate predictions. Missing artifacts, changed fingerprints or failed results cause full execution. P0 and forceFullRun are mandatory. There is no actual skipping. The first implementation uses Actions artifacts with their configured retention instead of a moving registry tag. A later dependency graph or GHCR index requires a separate review.
- For local checks run python3 -B -m unittest discover script/release. Verify the isolated setup, migration invariants, all tagged tests, report downloads and cleanup on a disposable dataset before enabling this in main. Do not point e2e-local reset commands at INT.

## Coverage on a restored clone

The 36 ordinary E2E cases include framework tests. This mapping counts only observed checks. The share import method currently has its @Test commented out. Contracts here mean share subscriptions.

| ID | Ordinary E2E coverage | Additional acceptance assertion |
| --- | --- | --- |
| RA-001 | AddMemberToOrganizationWorkflowTest | Two providers see only their own new members. |
| RA-002 | AddMemberToOrganizationWorkflowTest | A new member remains visible after a fresh login. |
| RA-003 | UserManagementTest and AddMemberToOrganizationWorkflowTest | Existing usernames, profiles and organization memberships survive startup. |
| RA-004 | LoginTest and AuthenticationBoundaryTest (401 for anonymous mandate access) | Existing user-role-context and role-right-context assignments retain their IDs and mappings. |
| RA-005 | ShareSubscriptionApprovalWorkflowTest and TransferSubscriptionOwnershipWorkflowTest | Owners, offers, share quantities, distribution points and prices are preserved. |
| RA-006 | CreateAuctionWorkflowTest and AuctionClearanceWorkflowTest | Existing rounds, bidders and bid amounts remain associated with the same auction. |
| RA-007 | Rollover, activation, cancellation and payment failure recovery workflows | Existing subscription status, fiscal year, authorization and mandate references remain unchanged. |
| RA-008 | PaymentMandateAuthorizationWorkflowTest prepares accounts and checks a mandate entry | Existing accounts, holders, IBANs, collection and debtor references are preserved. |
| RA-009 | FailedAuthorizationWorkflowTest checks subscription state | Payment amounts, dates, status, message IDs and predecessor/successor edges survive startup. No bank submission. |

For a rehearsal, two ordinary Playwright workflows populate the disposable source. Synthetic SQL adds a bid and linked payments only in that source. The runner compares selected fields before export, after restore and after backend startup. For an approved external export the trusted file checksum and the post-restore snapshot are the starting point. No fixture SQL runs on a protected snapshot.

The read-only projections in domains.py encode fields separately, distinguish NULL from empty and hash rows in ID order. Only aggregate fingerprints, relationship error counts and data availability flags exist in the runner's private temporary directory. They are deleted during cleanup. No field values or hashes go in report.json. The JUnit tests compare the snapshots captured before browser changes. Missing representative data (including bids or linked payments) blocks acceptance. Intentional migration changes require explicit review of these projections. These tests do not exercise a live auction, issue payment instructions or prove every API authorization path.

JUnit discovers @ReleaseAcceptance only through :e2e:releaseAcceptanceTest. Every other Test task excludes the release-acceptance tag. The synthetic preparation uses :e2e:test with two explicit ordinary workflow filters. It never invokes a release case in that task.

## INT retries

For a verified main push, acceptance walks the CI job history backwards to
the latest Deploy Application job. That deployment and the latest Smoke Tests
at or after it must have succeeded. Retrying acceptance alone keeps the
deployment attempt. A full rerun binds a new snapshot. Never fall back to
older snapshots on download or verification failure. Keep the two job names
in sync with int_attempt.py.
