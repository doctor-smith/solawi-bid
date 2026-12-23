# Solawi Bid · Interactive UI pilot 001

**PREPARED / HOLD** · No dispatch, preview, baseline run or implementation authorized. First possible step after explicit start is independent reviewer planning through INITIAL_GATE.

- Mission `solawi-bid-ui-001` · [product parent](https://github.com/doctor-smith/solawi-bid/commit/e44d61a15483673910c5d0af3f4d73ad3cacab18) · preparation branch `docs/breed-ui-pilot-001`.
- Use the pinned [Breed interactive UI template v1](https://github.com/evoleq/breed/blob/c0d4095e2caba792e3be389403a894cf13a2844c/docs/interactive-ui-mission.md) and [CSA policy](https://github.com/evoleq/breed/blob/c0d4095e2caba792e3be389403a894cf13a2844c/docs/csa-policy.md) for all roles. The project owner decides each visual question. The operator preserves decisions and provenance.
- The [root Breed configuration](../build.gradle.kts#L69-L73) identifies SMA-475. Leave it intact. Before dispatch confirm a separate journal, role workspaces, mission ID and candidate verification contract. Stop if the runner would reuse SMA-475. Recheck both pins and report product drift.

## Proposed owner task

As an auction organizer reviewing a completed round, can I recognize the CSV export action without hovering? Compare the current download icon and tooltip (A) with the same icon and a visible “CSV” label (B). Keep spacing outside this control, order, tooltip and surrounding controls fixed. Observe any displacement. The owner can retain A. No decision has been made.

Keep the pilot local to completed rounds. Exclude current-round export, global icon changes, permissions, API, CSV format and redesign of the auction page. No deployment, real accounts, production data or live downloads in preview.

## Reviewer starting points at the product parent

- [Auction page](../solawi-bid-frontend/src/jsMain/kotlin/org/solyton/solawi/bid/application/ui/page/auction/auction-page.kt#L479) supplies the context, round and effect.
- [CompletedRoundExportButton](../solawi-bid-frontend/src/jsMain/kotlin/org/solyton/solawi/bid/module/bid/component/button/export-bid-round-results.kt#L93-L109) reads the existing Evoleq storage projection for EXPORT_RESULTS in the auction context. Preserve this authority and the injected onExport boundary. Never derive permission from presentation.
- [DownloadButton](../solawi-bid-frontend/src/jsMain/kotlin/org/solyton/solawi/bid/module/control/button/button-symbolic.kt) delegates to [IconButton](../solawi-bid-frontend/src/jsMain/kotlin/org/solyton/solawi/bid/module/control/button/button-base.kt#L135-L180). Inspect tooltip, keyboard operation, actual accessible name and disabled styling. Assess existing text-capable controls before adding abstractions.
- [CompletedRoundExportButtonTest](../solawi-bid-frontend/src/jsTest/kotlin/org/solyton/solawi/bid/module/bid/component/button/completed-round-export-button-test.kt) already uses runComposeTest, SimpleTestStorage and a callback recorder. Reuse these semantics. A test fixture alone does not demonstrate a persistent interactive preview.

## Proposed comparison and checks

Use a developer-only Compose Web browser host with the production renderer, actual CSS and locally available icons. First assess a persistent test fixture. If its lifecycle prevents interaction, propose a development-only browser entry point at the gate. No production route or duplicate permission logic. If assets require network access or new dependencies, stop and present alternatives.

| Synthetic round ID | User and auction | Native button | Recorded intents after one click |
| --- | --- | --- | --- |
| allowed | Export right in own context, viewing own | Enabled | Exactly one for allowed |
| foreign | Same user viewing foreign context | Disabled | None |
| denied | User without the right viewing own | Disabled | None |

Use the existing selector `auction:completed-round:$roundId:file-export-button`. Compare each pair at 360 and 1024 CSS px, German, 100% zoom, identical loaded fonts and native application styling. Hold the device source constant within each pair. Confirm supported device mappings before rendering. Busy, success and failure are outside the button's present input contract. Never invent a reason for denial. Verify enabled Tab focus and Enter/Space activation individually, disabled semantics, readable naming beyond a tooltip, clipping, icon loading, adjacent actions and non-colour cues.

## Proposed execution after authorization

1. **INITIAL_GATE** — Reviewer verifies cited source, style loading, reproducible host options, isolation risks and test commands. Owner confirms component, question and host.
2. **PLAN_GATE** — Agree the smallest change and baseline characterization before extraction. Confirm the [frontend test task](../solawi-bid-frontend/build.gradle.kts#L232) and validate the proposed command `./gradlew :solawi-bid-frontend:jsBrowserTest` against the checkout. Set model, effort, quota and time ceiling per role. Propose two implementation rounds and one correction. Stop on exhaustion or ambiguous scope.
3. **Refinement** — Record a working baseline, then show matched A and B with the three cases. Ask “Symbol behalten, CSV ergänzen oder Beschriftung anpassen?” Keep the last accepted anchor. Repeat only the requested change within budget. Check close and reopen. Keep genuine red, green and refactor results separate. No live export or database in this loop.
4. **Integration and FINAL_GATE** — After selection and separate authorization, verify the chosen state on the real auction page. Run the existing [auction CSV scenario](../e2e/src/test/kotlin/org/solyton/solawi/bid/test/module/auction/CreateAuctionWorkflowTest.kt) in the [dedicated disposable E2E environment](../e2e/README.md) only. Check downloaded contents, unchanged current-round behaviour and absence of preview assets in production. No database reset without approval. Bind the independent review, test evidence, host differences and unresolved risks to one candidate before the owner's decision.

## Transfer experiment

Can the owner decide on a real Web component before a full application cycle? Success means a reproducible interactive comparison, explicit choice including retention of A, unchanged intent matrix, verified integration and documented limits. Failure to isolate the component is a reportable result.

Use the template's private records keyed by mission and round. Capture source and fixture hashes, visible frames, owner words and UTC, actual save-to-visible samples, cold starts, corrections, host versus component changes and full integration runs. Record model, effort, input, cached subset, output and coverage separately for operator, reviewer and implementor. Keep raw evidence outside Git. Compare with Breed Lab qualitatively. Its original edit-to-visible timings were unavailable, so no speedup claim is justified.
