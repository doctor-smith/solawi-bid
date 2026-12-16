# SMA-646 · Production

Before rollout configure GitHub Production with required reviewers, disable administrator bypass, restrict deployment to protected release tags and keep production credentials in that environment. Require independent review of workflow changes and restrict tag creation. A check in a candidate workflow cannot protect against a different workflow shipped by an old tag. Audit existing deployment history and the current live SHA first. The gate stops on missing evidence.

A normal tag must point to the current tested main tip. For a hotfix, branch from the verified live tag. Backport the main fix and review the complete diff, including CI compatibility changes. For older lines first port the release gate and compatible image build/publish actions. Do not tag an old pipeline. A hotfix branch runs builds and E2E without replacing Develop. After green CI, set the maintainer-controlled repository variable HOTFIX_CANDIDATE for the exact release, for example

    {"tag":"v1.0.9.66","branch":"hotfix/SMA-626-v1.0.9.66","base":"v1.0.9.65","sha":"<40 hex>","main_fix":"<40 hex>"}

Keep the branch until deployment completes. The manifest attests the reviewed backport. Git ancestry alone does not prove semantic equivalence. Use a new protected tag (vX.Y.Z or vX.Y.Z.N). Check the diff and digest summary before approval. The Production job verifies the candidate again and deploys pinned images. Remove the variable after success. If the last deployment failed reconcile the actual live state and deployment records before continuing. Missing artifacts require a new verified branch build. Never bypass by retagging an earlier workflow.

## Deployment tags and milestone releases (SMA-656)

Each PROD deployment starts with the push of one new annotated Git tag.
Use the full commit SHA from the accepted main run or the verified hotfix
candidate above. Set `TAG`, `SHA` and `SUMMARY` in your shell first.

```bash
git fetch origin --tags
git tag -a "${TAG:?}" "${SHA:?}" -m "${SUMMARY:?}"
git show --no-patch "refs/tags/$TAG"
```

Check the version, message and commit before pushing only that tag.
The following command starts the PROD workflow, including the existing gates.

```bash
git push --no-follow-tags origin "refs/tags/${TAG:?}:refs/tags/$TAG"
```

For a milestone, publish release notes in GitHub **Releases** after deployment.
Select the existing deployment tag. Creating another tag would trigger another
deployment. Leave existing tags in place.

PROD takes its version from the pushed tag. INT uses `git describe --tags --abbrev=0`
on main, and DEV uses it on the merge base with main. When multiple tags point
to one commit, Git prefers annotated tags over lightweight tags, even if the
lightweight tag has a higher version number.

Run offline tests with python3 -B -m unittest discover script/release. Exercise approval, rejection, a stale base, and the registry paths in a disposable repository before enabling production. No live deployment is part of this test.

## Deferred task · Production rollback

Design and rehearse recovery after a failed Production deployment or failed
post-deployment smoke test. Record the last working frontend and backend
image digests, configuration and migration state before rollout. Establish
how to verify backward compatibility before reverting application images,
how to handle a partial deployment, and how to preserve writes made since
the backup. Define separate approval and recovery procedures for database
changes. Verify the recovered state with smoke tests and reconcile deployment
records. Scope is Production only. The acceptance gate does not perform rollback.
