# UM RainGuard — AI Usage Log

| | |
|---|---|
| **Document ID** | AI-01 — AI usage log (mandatory appendix) |
| **Project** | WIA2007 Mobile App Dev — BudiBytes (`UM RainGuard`) |
| **Policy** | Universiti Malaya AI policy — **Level 2, limited usage, specific tasks only** |
| **Status** | Living document. Append-only. Every commit to this repository adds exactly one entry. |
| **Applies to** | Every person who commits to this repository, and every AI tool they use |

> This file is the appendix required by clause 2 of the UM policy. It is deliberately boring:
> one entry per commit, dated, with the prompts and what was done with the answers. If an entry is
> missing, the change is treated as undisclosed AI use.

---

## 1. What the policy requires

The assignment runs under **Level 2 (limited usage — specific tasks only)**. Generative AI may help
with brainstorming, tone, refactoring and summarising technical material. It may **not** replace the
team's own design, reasoning or debugging. Paraphrased from the policy:

| Clause | Requirement | How this repository satisfies it |
|---|---|---|
| 1 | The core intellectual work — algorithm design, synchronisation strategy, race/deadlock resolution, performance analysis — is the team's own. | Product decisions, module design and acceptance testing stay with the team. See §5 for the boundary in each entry. |
| 2a | Name the AI tool(s) used. | Every entry has a **Tool** field: product, model, interface. |
| 2b | Record the specific prompts or queries. | Every entry quotes its prompts, trimmed only where marked `…`. |
| 2c | Say how the output was used, tested and modified. | Every entry has **Used for**, **Verification** and **Human changes** fields. |
| 3 | An inaccurate or missing log, or passing AI work off as original, is a disciplinary matter. | A missing entry is never an accident here: rule 4 below requires an entry even when no AI was used. |

Appendix 2(b) of the assignment is the standard template. The template in §3 is that template in
Markdown form.

## 2. The rule for every commit

> **No commit without an entry.**

1. **One entry per commit.** Any commit that adds, changes or deletes code, resources, build files,
>   documentation or configuration appends exactly one entry to §5.
2. **Append only.** Never edit or delete an earlier entry. A correction is a new entry that says what
   it corrects.
3. **Say where the AI helped and where it did not.** "Used for" must name files or areas, not just
>   "coding". If an AI tool was not used for a commit, the entry says so — that is still an entry.
4. **The entry ships with the change.** It must be in the same commit, or the commit immediately
>   after it. A pull request without its entry is not merged.
5. **Prompts are quoted.** Trim with `…` where a prompt is long or repeats; never rewrite it to look
>   better than it was.
6. **Verification is stated honestly.** "Compiles" is not "tested". "Not run on a device" is a
>   legitimate entry; claiming a test that did not happen is a violation.
7. **The commit message names the entry**, e.g. a trailing line `AI-2026-11-18-01`.
8. **The author owns the result.** An AI-written line is still the committer's responsibility in
>   review and in the report.

### How to add an entry

1. Copy the template from §3.
2. Give it the next id: `AI-<yyyy-mm-dd>-<nn>`, `nn` counting entries within that day.
3. Fill every field. Leave nothing as "TBD" except **Commit**, which is filled with the short SHA
   right after committing.
4. Append it at the end of §5 and commit it with the change.

## 3. Entry template

```markdown
### AI-YYYY-MM-DD-NN — <one-line description of the change>

| | |
|---|---|
| **Date** | YYYY-MM-DD (Asia/Kuala_Lumpur) |
| **Author** | <name / GitHub handle> |
| **Commit** | `<short sha>` — <subject> |
| **Tool** | <product>, <model>, <interface — e.g. IDE agent, chat> |
| **AI used for** | <files or areas, in one line> |
| **Prompts** | see below |
| **Verification** | <what was actually run/checked, and what was not> |
| **Human changes** | <what the author edited, rejected or decided after the AI output> |

**Prompts**

> 1. "<prompt>"
> 2. "<prompt>"

**What the AI produced**

<files, and one sentence each on what it did>

**How it was checked**

<commands, comparisons, reviews; state explicitly what has not been verified>

**What stayed human**

<the decisions, design and testing that the author did, and any part of the output that was
rejected or rewritten>

**Follow-ups**

<known gaps carried into the next entry>
```

## 4. Scope of this project

* **Human-owned, AI-assisted.** The module specification was written by the team (`@xp`); the Room
  schema and entities in PR #4 were written by Xuan Pei. The entries below record where AI was used
  on top of that work, and the AI does not own the product design.
* **Level 2 boundary in practice.** AI may draft documentation, refactor code and explain an error.
  It may not decide what the app should do, and it may not be the only reader of a change: a device
  run and a teammate review remain the team's responsibility.
* **Tool in use.** DeepSeek Harness (`dsh`) coding agent, model `deepseek-flash`, in the DSH web
  interface. It has no network access of its own beyond the tools it is given, and it cannot run the
  app on a device.

---

## 5. Log

### AI-2026-11-18-01 — Documentation set, PR #4 review, and the migration off the JSON data layer

| | |
|---|---|
| **Date** | 2026-11-18 (Asia/Kuala_Lumpur) |
| **Author** | BudiBytes team (commit author) |
| **Commit** | `3173939` — feat(data): run every screen on Room and move the models out of the database package |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `deepseek-flash`, web interface |
| **AI used for** | `docs/` (conversion, review, usage log), `data/repository/`, 12 Activities, `database/` edits, package relocation |
| **Verification** | Gradle compile and APK build pass; docx-to-Markdown compared character by character; the `INSERT OR REPLACE` failure reproduced in SQLite; Room identity hash compared before and after the move. **Not run on a device.** |
| **Human changes** | The team supplied the specification, the schema (PR #4) and the two decisions (Java, real login); the author reviewed, accepted and committed the output |

**Prompts** (author's messages, trimmed with `…`)

> 1. "review this pr and see whether is it follow the documentation, explain on what the tech stack
>    it use for database, and view the docs/, then translate this modules document into the md format
>    for documentation" — with `UM RainGuard Module Specification (5 Modules).docx` attached.
> 2. "in the Module Specification.md we use java for our programming language, and it have to be
>    real login, change it, then i found out there is a directory
>    app/src/main/java/com/um/rainguard/data, is this package overlap with what the database
>    responsible?"
> 3. "will it able to transfer the data declare from database/ to data/ and then just keep database
>    as to responses on database only"
> 4. "then do both steps start from step 1"
> 5. "alright, write me a commit message, and since we need so define AI usage … add a file in docs/
>    name as AI Usage Log documentation, and set a rules everytime when a commit/changes/make to this
>    repo, then as well for this edition, i need you to append as the first log"

**What the AI produced**

* `docs/module-specification.md` (MS-01) — the Word specification converted to Markdown, figure
  extracted to `docs/assets/report-status-flow.png`, then updated for the two team decisions.
* `docs/database-layer.md` (DB-01) — stack explanation, schema, the 31 module functions mapped to
  the DAOs, findings DB-F-01…14, and §9 recording the follow-up work.
* `docs/README.md` — index and metrics for the two new documents.
* `data/repository/ReportRepository.java` — rewritten over `ReportDao`; `LiveData` for the screens,
  a synchronous snapshot for existing render paths, writes on `databaseExecutor` inside
  `runInTransaction`.
* `data/repository/DemoData.java` — first-run seed of 3 users, 5 reports, 5 `ai_triage` rows and 7
  `verification_logs` rows. Seed content is adapted from the demo data the team had written in the
  deleted JSON repository.
* 12 Activities, `MapSketchView`, `UIUtils`, `BaseActivity` — converted from `ReportItem` to
  `Report`, from direct mutation to repository calls, and from `SharedPreferences` to the `users` row
  for notification preferences.
* `database/ReportDao.java` — `INSERT OR REPLACE` replaced with `@Upsert`; `touch`, `count` and
  `observeById` added. `UserDao`/`VerificationLogDao` gained `observeById`, `count`, `insertAll`.
* 17 model/projection/enum/constant files moved to `com.um.rainguard.data.model`; `ReportItem`,
  `HistoryEntry` and the JSON repository deleted.

**How it was checked**

* `.docx` → Markdown: every `w:t` text node concatenated and compared against the file, whitespace
  and Markdown punctuation stripped — identical (13,764 characters). After the two team decisions
  were applied, the same comparison was re-run and the remaining differences reviewed one by one.
* `:app:compileDebugJavaWithJavac` and `:app:assembleDebug` both pass; APK produced.
* The `INSERT OR REPLACE` → cascade data loss was reproduced against the same schema in SQLite
  (`verification_logs` count went `1 → 0`); Room's generated DDL confirms
  `PRAGMA foreign_keys = ON` and `ON DELETE CASCADE`.
* The package move was checked against Room's schema identity hash: unchanged at
  `2495d47b88651f48784e1474dcf1579b`, so no migration is needed.
* Not verified: no device or emulator run, so screen behaviour, the seed on first install and the
  photo flows are unproven at runtime.

**What stayed human**

* The specification content, the five-module split, the schema and entities (PR #4), and the demo
  narrative are the team's work, not the AI's.
* The two decisions that changed the specification — **Java 11** and **real login** — were the
  author's, not proposals from the AI.
* Acceptance of every output was the author's; the AI's own recommendations (e.g. the order of the
  two migration steps) were explained and then chosen by the author.

**Follow-ups**

* Run the app on a device: first launch seeding, community votes, and the admin verify → assign →
  resolve path are the three flows to exercise.
* Outstanding from DB-01: `pinX`/`pinY` missing from the public projection (DB-F-04), thin Module 2
  and Module 5 queries (DB-F-05, DB-F-06), no `Result<T>` or ViewModel (DB-F-07), destructive
  migration (DB-F-08).
* The sign-in is still the demo one; "real login" is recorded as a decision but not implemented.

### AI-2026-11-18-02 — Root README rewritten as the development guide

| | |
|---|---|
| **Date** | 2026-11-18 (Asia/Kuala_Lumpur) |
| **Author** | BudiBytes team (commit author) |
| **Commit** | `TBD` — `docs: explain how to use docs/ while developing` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `deepseek-flash`, web interface |
| **AI used for** | `README.md` (repository root); two wording corrections in `docs/database-layer.md` |
| **Verification** | Every relative link and every Markdown table in the root README checked by script; `docs/` lint clean. No source file changed, so no build was run. |
| **Human changes** | The author asked for the section, chose what a new teammate needs to know, and reviewed the wording; no code or behaviour changed |

**Prompts**

> 1. "alright, now update the root directory README on how to use the documentation in doc/ when they
>    develop"

**What the AI produced**

* `README.md` — replaces the three-line stub (which also carried the typo recorded as DB-F-14) with a
  development guide: quick start (toolchain, build, demo sign-in, first-launch seed, how to reset),
  *How to use `docs/` while you develop* (which document for which task, a before-you-code checklist,
  a change-to-document table, three rules that keep the docs readable), repository layout, pre-push
  checks, and the AI-01 rule.
* `docs/database-layer.md` — DB-F-14 marked **Fixed**, and "every data-driven screen" replaces the
  count "all twelve".

**How it was checked**

* A script resolved every relative link in the root `README.md` and re-checked the cell count of each
  Markdown table; `docs/` passes the same lint used for the other documents. No broken link, no
  malformed table.
* Nothing under `app/` was touched in this change, so the previous build result still stands and no
  device run was required.

**What stayed human**

* What the guide should teach, which credentials and paths it publishes, and the review of its tone
  were the author's calls. The AI did not decide how the team works.

**Correction**

Entry AI-2026-11-18-01 says that 12 Activities were converted. It is 10 files plus two shared ones:
the ten edited Activity files are `CampusHome`, `Dashboard`, `MyReports`, `Notifications`,
`HazardMap`, `MaintenanceTasks`, `Analytics`, `RiskOverview`, `ReportSubmission` and `ReportDetails`;
`AllReportsActivity` inherits the change from `MyReportsActivity` and was not edited, and
`BaseActivity` and `MapSketchView` are counted separately.

**Follow-ups**

* Run the app on a device: first launch seeding, community votes, and the admin verify → assign →
  resolve path.
* `docs/database-layer.md` still carries the open findings DB-F-04 to DB-F-12.

### AI-2026-11-19-01 — Unblock the CI gate, restore the API-27 theme variant, correct the QA deliverables

| | |
|---|---|
| **Date** | 2026-11-19 (Asia/Kuala_Lumpur) |
| **Author** | BudiBytes team (commit author) |
| **Commit** | `TBD` — `fix: unblock the CI gate and restore API-27 theme inheritance` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `deepseek-flash`, web interface |
| **AI used for** | `.github/workflows/android-ci.yml`, `qa-devops-deliverables/android-ci.yml`, `values/styles.xml`, `values-v27/styles.xml`, `qa-devops-deliverables/upload-and-branch-protection.md`, `test-plan.md`, `performance-test-plan.md`, `test-cases.csv`, `test-data.csv` |
| **Verification** | The workflow fix was proven on the throwaway PR #8: run 44547494014 finished green in 3m19s (lint, JVM unit tests, debug APK, artifact). The theme change was **not** run on a device or emulator. |
| **Human changes** | The author asked for the fix branch; accepting the theme change and the QA corrections is the author's decision. Nothing was merged by the AI. |

**Prompts**

> 1. "so can this CI be merged? just need to know will it functions as it stated"
> 2. "ok now just open another branch call fix/test and dont forget to follow the documentation in docs/"

**What the AI produced**

* `.github/workflows/android-ci.yml`, `qa-devops-deliverables/android-ci.yml` — `android-actions/setup-android@v3` becomes `@v4`, because v3's default `packages` includes the `tools` package that Google removed from the SDK repository, so the action exits 1 before any Gradle task runs. `platforms;android-37` becomes `platforms;android-37.0`, because API 37 platforms are minor-versioned and that is the hash `compileSdk { release(37) }` resolves to.
* `values/styles.xml`, `values-v27/styles.xml` — an `AppTheme.Base` style now owns the parent and the items; the `values-v27` variant inherits it and adds only `android:windowLightNavigationBar`. A resource qualifier replaces rather than merges a style, so the previous bare `AppTheme` in `values-v27` had dropped the parent, the colours, the background and the font on API 27+.
* `upload-and-branch-protection.md` — the required check is `Lint, test, and build debug APK`, not `Lint, test, and build debug APK / build`.
* `test-plan.md`, `performance-test-plan.md` — the report store is Room, not SharedPreferences; SharedPreferences holds only the session role and e-mail.
* `test-cases.csv` — `MAP-002` and `CI-001` re-quoted; both parsed to 11 and 12 fields before.
* `test-data.csv` — demo accounts replaced with the two roles the app actually has (`student@um.edu.my`, `admin@um.edu.my`, shared password `RainGuard123!`).

**How it was checked**

* The two workflow fixes were run for real on PR #8: the unchanged workflow failed at `Set up Android SDK` (`Failed to find package 'tools'`), the fixed one passed every step and uploaded a 5.9 MB `app-debug-apk`.
* `test-cases.csv` re-parsed with a CSV reader: every row now has nine fields.
* The theme change was reasoned about, not executed: the rule that a qualifier entry replaces the base style is the same rule that made the earlier version wrong.

**What stayed human**

* Whether to document demo credentials at all, and whether to keep `AppTheme` on the platform Material parent instead of migrating to Material3, are the author's calls.
* The QA corrections were proposed by the AI; the author accepts or rejects them.

**Follow-ups**

* Run the app on the API 37 emulator: confirm the theme keeps its background, colours and `NoActionBar` parent, and that the navigation bar still renders light.
* `docs/activity-lifecycle-plan.md` still documents the removed `onBackPressed()` override (PR #7 replaced it with `OnBackPressedDispatcher`); that needs its own documentation pass.

### AI-2026-12-06-01 — Add unexpired alert DAO queries and demo alert seeding

| | |
|---|---|
| **Date** | 2026-12-06 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(alerts): add unexpired alert queries and demo alert seed` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `gemini-4-neon`, web interface |
| **AI used for** | `database/AlertDao.java`, `data/repository/DemoData.java`, `docs/database-layer.md` |
| **Prompts** | see below |
| **Verification** | `:app:compileDebugJavaWithJavac` and `:app:lintDebug` passed with JDK 25 (Room verified SQL queries at compile time). **Not run on a device.** |
| **Human changes** | Author requested breaking Module 5 implementation into 5–8 incremental commits with AI usage log entries and owns review/merge of the branch. |

**Prompts**

> 1. "ok nice, now seperate this module into 5-8 part, and now you can include the AI usage log entries, then every part do a commit , remember to follow the commit rules"

**What the AI produced**

* `app/src/main/java/com/um/rainguard/database/AlertDao.java` — switched `upsert` to `@Upsert` and added `observeActiveUnexpired(long)`, `getActiveUnexpired(long)`, and `count()` to exclude expired alerts at query level (DB-F-06).
* `app/src/main/java/com/um/rainguard/data/repository/DemoData.java` — added `seedAlerts` with three sample UM campus alerts (`SEVERE`, `ADVISORY`, `INFO`) seeded when `alerts` is empty.
* `docs/database-layer.md` — updated §4 (`getActiveAlerts`) and §6 (`DB-F-06`) to match the new DAO queries.

**How it was checked**

* Ran `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac :app:lintDebug` with JDK 25: **BUILD SUCCESSFUL**.
* Not verified on a physical device or emulator yet; runtime seeding on first launch remains to be verified on device.

**What stayed human**

* Splitting Module 5 into incremental commits, enforcing the repository's AI-01 commit rules, and approving build verification commands.

**Follow-ups**

* Implement active alert filtering, zone/preference matching, and alert detail lookup in `AlertsRepository` (Part 2).

### AI-2026-12-06-02 — Implement active alert filtering, zone/preference matching, and alert details

| | |
|---|---|
| **Date** | 2026-12-06 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(alerts): implement active alert filtering and alert details lookup` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `gemini-4-neon`, web interface |
| **AI used for** | `alerts/AlertsRepository.java`, `docs/database-layer.md` |
| **Prompts** | see below |
| **Verification** | `:app:compileDebugJavaWithJavac` and `:app:lintDebug` passed with JDK 25. **Not run on a device.** |
| **Human changes** | Author directed the multi-part Module 5 breakdown and owns code review and acceptance testing. |

**Prompts**

> 1. "ok nice, now seperate this module into 5-8 part, and now you can include the AI usage log entries, then every part do a commit , remember to follow the commit rules"

**What the AI produced**

* `app/src/main/java/com/um/rainguard/alerts/AlertsRepository.java` — implemented `getActiveAlerts`, `getActiveAlertsForUser`, `filterActiveAlerts`, `filterActiveAlertsForUser`, `getAlertDetails`, `isAlertExpired`, `matchesSubscribedZones`, and `matchesUserPreferences` per MS-01 Module 5.
* `docs/database-layer.md` — marked DB-F-06 fixed.

**How it was checked**

* Ran `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac :app:lintDebug` with JDK 25: **BUILD SUCCESSFUL**.
* Unit tests for filtering rules will be added in Part 7; not run on a device yet.

**What stayed human**

* Product contract in MS-01 Module 5 (whole-campus empty areas, emergency delivery, preference toggles) and commit review.

**Follow-ups**

* Implement admin `createAlert` and `deactivateAlert` with role and input validation (Part 3).

### AI-2026-12-06-03 — Implement admin alert creation and deactivation with validation

| | |
|---|---|
| **Date** | 2026-12-06 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(alerts): implement admin alert creation and deactivation` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `gemini-4-neon`, web interface |
| **AI used for** | `alerts/AlertsRepository.java` |
| **Prompts** | see below |
| **Verification** | `:app:compileDebugJavaWithJavac` and `:app:lintDebug` passed with JDK 25. **Not run on a device.** |
| **Human changes** | Author requested the staged commit plan and owns code review and device testing. |

**Prompts**

> 1. "ok nice, now seperate this module into 5-8 part, and now you can include the AI usage log entries, then every part do a commit , remember to follow the commit rules"

**What the AI produced**

* `app/src/main/java/com/um/rainguard/alerts/AlertsRepository.java` — implemented `createAlert`, `deactivateAlert`, `areValidZones`, zone canonicalisation against `CampusZones.ALL`, admin role enforcement, required title/message and expiry validation, and push notification trigger/cancellation hooks.

**How it was checked**

* Ran `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac :app:lintDebug` with JDK 25: **BUILD SUCCESSFUL**.
* Unit tests covering admin/non-admin permissions and validation rules will be added in Part 7; not run on a device yet.

**What stayed human**

* Role access rules and validation constraints defined in MS-01 Module 5, plus review and commit approval.

**Follow-ups**

* Implement `getPreferences`, `savePreferences`, and `getRiskOverview` in `AlertsRepository` (Part 4).

### AI-2026-12-06-04 — Implement user alert preferences and campus risk overview

| | |
|---|---|
| **Date** | 2026-12-06 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(alerts): implement notification preferences and sample risk overview` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `gemini-4-neon`, web interface |
| **AI used for** | `alerts/AlertsRepository.java`, `docs/database-layer.md` |
| **Prompts** | see below |
| **Verification** | `:app:compileDebugJavaWithJavac` and `:app:lintDebug` passed with JDK 25. **Not run on a device.** |
| **Human changes** | Author guided the multi-part Module 5 breakdown and owns code review and verification on device. |

**Prompts**

> 1. "ok nice, now seperate this module into 5-8 part, and now you can include the AI usage log entries, then every part do a commit , remember to follow the commit rules"

**What the AI produced**

* `app/src/main/java/com/um/rainguard/alerts/AlertsRepository.java` — implemented `getPreferences`, `savePreferences` (validating zones against `CampusZones.ALL` and persisting to `UserDao`), and `getRiskOverview` (sample UM campus rainfall outlook and hotspot recurrence cards).
* `docs/database-layer.md` — updated §4 `getRiskOverview` entry.

**How it was checked**

* Ran `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac :app:lintDebug` with JDK 25: **BUILD SUCCESSFUL**.
* Unit tests for preferences validation and risk overview will be added in Part 7; not run on a device yet.

**What stayed human**

* Zone list (`CampusZones.ALL`), hotspot sample content from `screen_risk_overview.xml`, and review/commit approval.

**Follow-ups**

* Implement `AlertNotificationDispatcher` push notifications, `POST_NOTIFICATIONS` manifest permission, and `AlertsViewModel` background wiring (Part 5).

### AI-2026-12-07-01 — Implement emergency push notifications and AlertsViewModel async wiring

| | |
|---|---|
| **Date** | 2026-12-07 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(alerts): implement emergency push notifications and AlertsViewModel wiring` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `gemini-4-neon`, web interface |
| **AI used for** | `AndroidManifest.xml`, `alerts/AlertNotificationDispatcher.java`, `alerts/AlertsViewModel.java`, `docs/database-layer.md` |
| **Prompts** | see below |
| **Verification** | `:app:compileDebugJavaWithJavac` and `:app:lintDebug` passed with JDK 25 (including Android 13 `POST_NOTIFICATIONS` lint check). **Not run on a device.** |
| **Human changes** | Author paused and resumed work on 2026-12-07, confirmed the date for log entries, and owns code review and device notification testing. |

**Prompts**

> 1. "ok nice, now seperate this module into 5-8 part, and now you can include the AI usage log entries, then every part do a commit , remember to follow the commit rules"
> 2. "ok sorry to stop you, now you can continue part 5 but a reminder that today is 2026-12-07"

**What the AI produced**

* `app/src/main/AndroidManifest.xml` — declared `android.permission.POST_NOTIFICATIONS` for Android 13+ push notifications.
* `app/src/main/java/com/um/rainguard/alerts/AlertNotificationDispatcher.java` — implemented notification channels (O+), `shouldTriggerPush` (`isActive && EMERGENCY`), deduplicated `dispatchEmergencyNotification` with API 33 permission guard and precautions `BigTextStyle`, and `cancelNotification`.
* `app/src/main/java/com/um/rainguard/alerts/AlertsViewModel.java` — wired `getActiveAlertsForUser`, `loadAlertDetails`, `createAlert`, `deactivateAlert`, `loadPreferences`, `savePreferences`, and `loadRiskOverview` onto `RainGuardDatabase.databaseExecutor` and `LiveData`.
* `docs/database-layer.md` — updated DB-F-07 to record `Result<T>` and Module 5's Repository/ViewModel.

**How it was checked**

* Ran `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac :app:lintDebug` with JDK 25: **BUILD SUCCESSFUL**.
* Push notification display on Android 13+ has not been run on a device/emulator yet.

**What stayed human**

* Date tracking for the AI usage log (`2026-12-07`), acceptance of notification channel behaviour, and commit review.

**Follow-ups**

* Wire Module 5 UI screens (`NotificationsActivity`, `RiskOverviewActivity`, `BaseActivity` preferences sheet, alert detail & admin create dialogs) in Part 6.

### AI-2026-12-07-02 — Wire Module 5 UI screens for alerts, admin actions, preferences, and risk overview

| | |
|---|---|
| **Date** | 2026-12-07 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(alerts): wire Module 5 UI for alerts, admin actions, preferences, and risk overview` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `gemini-4-neon`, web interface |
| **AI used for** | `NotificationsActivity.java`, `RiskOverviewActivity.java`, `BaseActivity.java`, `UIUtils.java`, `screen_notifications.xml`, `screen_risk_overview.xml`, `item_alert_card.xml`, `dialog_create_alert.xml`, `item_hotspot_risk_card.xml`, `docs/layout-view-hierarchy.md` |
| **Prompts** | see below |
| **Verification** | `:app:compileDebugJavaWithJavac`, `:app:lintDebug`, and `:app:assembleDebug` passed with JDK 25 (APK built cleanly). **Not run on a device.** |
| **Human changes** | Author resumed the staged Module 5 todo list on 2026-12-07 and owns UI review and on-device testing of notification dialogs, preferences, and risk cards. |

**Prompts**

> 1. "ok nice, now seperate this module into 5-8 part, and now you can include the AI usage log entries, then every part do a commit , remember to follow the commit rules"
> 2. "continue the to-do-list"

**What the AI produced**

* `app/src/main/res/layout/item_alert_card.xml`, `dialog_create_alert.xml`, `item_hotspot_risk_card.xml` — added reusable alert card, admin alert creation dialog, and hotspot risk card layouts.
* `app/src/main/res/layout/screen_notifications.xml`, `app/src/main/java/com/um/rainguard/ui/notifications/NotificationsActivity.java` — wired `AlertsViewModel` to display live active campus alerts filtered by user preferences and zones, alert details with safety precautions, admin alert publishing/deactivation dialogs, and Android 13+ notification permission request.
* `app/src/main/res/layout/screen_risk_overview.xml`, `app/src/main/java/com/um/rainguard/ui/riskoverview/RiskOverviewActivity.java` — replaced static hotspot XML cards with dynamic `RiskOverview` rendering from `AlertsViewModel`.
* `app/src/main/java/com/um/rainguard/ui/base/BaseActivity.java` — routed preferences bottom sheet saves through `AlertsRepository.savePreferences` with `Result<User>` feedback and exposed `bindZonePills` for reuse.
* `app/src/main/java/com/um/rainguard/utils/UIUtils.java` — added `alertLevelLabel`, `alertLevelColor`, and `alertLevelBgColor` helpers.
* `docs/layout-view-hierarchy.md` — updated §5.1 and §5.2 layout catalogues for the updated screens and 3 new layouts.

**How it was checked**

* Ran `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac :app:lintDebug :app:assembleDebug` with JDK 25: **BUILD SUCCESSFUL**.
* UI rendering, dialog interaction, and push notification display have not been exercised on a device or emulator yet.

**What stayed human**

* Screen structure, palette/card conventions from UI-01, role visibility rules from MS-01, and commit review.

**Follow-ups**

* Add JVM unit tests for Module 5 (`AlertsRepositoryTest`), sync documentation, and run the full CI task suite (`lintDebug`, `testDebugUnitTest`, `assembleDebug`) in Part 7.

### AI-2026-12-07-03 — Add Module 5 JVM unit tests and sync engineering documentation

| | |
|---|---|
| **Date** | 2026-12-07 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `test(alerts): add Module 5 unit tests and sync engineering docs` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `gemini-4-neon`, web interface |
| **AI used for** | `app/src/test/java/com/um/rainguard/alerts/AlertsRepositoryTest.java`, `docs/database-layer.md` |
| **Prompts** | see below |
| **Verification** | Full CI task set (`:app:lintDebug`, `:app:testDebugUnitTest`, `:app:assembleDebug`) passed with JDK 25; all 10 unit tests in `AlertsRepositoryTest` passed (0 failures, 0 errors, 0 skipped). **Not run on a device.** |
| **Human changes** | Author directed the 7-part Module 5 breakdown and owns final PR review, device verification, and merge. |

**Prompts**

> 1. "ok nice, now seperate this module into 5-8 part, and now you can include the AI usage log entries, then every part do a commit , remember to follow the commit rules"
> 2. "continue the to-do-list"

**What the AI produced**

* `app/src/test/java/com/um/rainguard/alerts/AlertsRepositoryTest.java` — added 10 JVM unit tests covering admin-only `createAlert`/`deactivateAlert`, validation rules, emergency push notification dispatch and cancellation, `getAlertDetails`, expiry/zone/toggle filtering, `getPreferences`/`savePreferences` zone validation, `getRiskOverview`, and `AlertNotificationDispatcher.shouldTriggerPush`.
* `docs/database-layer.md` — synced §9.3 ("Still open") to reflect DB-F-06 closed and Module 5's `Result<T>`, `AlertsRepository`, and `AlertsViewModel`.

**How it was checked**

* Ran `.\gradlew.bat --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleDebug` with JDK 25: **BUILD SUCCESSFUL**.
* Inspected `app/build/test-results/testDebugUnitTest/TEST-com.um.rainguard.alerts.AlertsRepositoryTest.xml`: 10/10 passed.
* Not verified on a physical device or emulator yet.

**What stayed human**

* Acceptance criteria from MS-01 Module 5 ("Done when"), repository commit conventions, and final review/device testing before merging PR.

**Follow-ups**

* Exercise the debug APK on an Android 13+ emulator/device to verify notification permission prompts, `EMERGENCY` push delivery, preferences persistence, and admin alert create/deactivate dialogs end-to-end.
### AI-2026-11-20-01 — Add and fix VerificationModuleTest for Module 4 workflow

| | |
|---|---|
| **Date** | 2026-11-20 (Asia/Kuala_Lumpur) |
| **Author** | BudiBytes team (commit author) |
| **Commit** | `TBD` — `fix(test): relocate VerificationModuleTest to androidTest and fix enum reference` |
| **Tool** | Android Studio IDE agent, Gemini assistant |
| **AI used for** | `app/src/androidTest/java/com/um/rainguard/VerificationModuleTest.java` |
| **Prompts** | see below |
| **Verification** | Gradle compile and instrumented test execution pass on emulator (`Pixel_9`) |
| **Human changes** | Author verified test placement, reviewed enum correction (`CLOGGED_DRAIN`), and ran instrumented tests successfully |

**Prompts**

> 1. "Explain the following code: VerificationModuleTest.java"
> 2. "can u resolve all the errors in these codes"


**What the AI produced**

* `app/src/androidTest/java/com/um/rainguard/VerificationModuleTest.java` — relocated the test file from `src/main` to `src/androidTest` so Room and AndroidX Test libraries (`AndroidJUnit4`, `ApplicationProvider`) compile correctly, and updated `ReportCategory.CLOGGED` to `ReportCategory.CLOGGED_DRAIN`.

**How it was checked**

* Instrumented test execution on emulator (`Pixel_9 [emulator-5554]`): `BUILD SUCCESSFUL in 31s` with 69 actionable tasks.

**What stayed human**

* The Module 4 verification workflow logic, review of compilation errors, and local test execution were validated by the human author.

**Follow-ups**

* Optional addition of `AiTriageModuleTest.java` for Module 3 AI Triage log testing.

### AI-2026-12-21-01

| Field | Entry |
|---|---|
| Date | 2026-12-21 (Asia/Kuala_Lumpur) |
| Author | Local contributor with Codex assistance |
| Commit | feat: implement campus hazard map and automate validation |
| Tool | OpenAI Codex desktop, GPT-6 |
| Prompt | 帮我完成， 然后同时我也是 test automation engineer，跟着这张图来test |
| Context | Group module assignment, the project GitHub URL and an image of Section 5 covering testing, AI evaluation and user study results if conducted. |
| Used for | Codex implemented the Module 2 draft and the public data handoff, revised demo triage safety and fallback handling, wrote and debugged tests, ran the Android emulator and drafted the results and documentation. |
| Verification | Agent-executed Gradle build and lint, 8 JVM checks, two runs of 24 Android checks, screenshots and 12 synthetic triage cases. See qa-devops-deliverables/validation.md. |
| Human changes | No human review, corrections, acceptance test or UM participant session is claimed. The team must review the implementation, rerun tests and assess permitted use before submission. |

### AI-2026-12-21-02 — Fix PR #10 merge conflict artifacts in RiskOverviewActivity and database-layer.md

| | |
|---|---|
| **Date** | 2026-12-21 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `fix(alerts): resolve merge conflict artifacts in RiskOverviewActivity and DB-01` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `gemini-4-neon`, web interface |
| **AI used for** | `ui/riskoverview/RiskOverviewActivity.java`, `docs/database-layer.md` |
| **Prompts** | see below |
| **Verification** | `:app:lintDebug`, `:app:testDebugUnitTest` (18/18 passed: `AlertsRepositoryTest` 10, `CampusMapTest` 7, `ExampleUnitTest` 1), `:app:compileDebugAndroidTestJavaWithJavac`, and `:app:assembleDebug` passed with JDK 25. **Not run on a device.** |
| **Human changes** | Author requested checking and resolving the PR #10 conflict failure and owns final PR review and merge. |

**Prompts**

> 1. "gh pr checkout 10
>    its now got conflict issue, please help me to check and solve it"

**What the AI produced**

* `app/src/main/java/com/um/rainguard/ui/riskoverview/RiskOverviewActivity.java` — removed the stray unclosed `renderRisks(List<Report>)` signature left by merge commit `00d8458` above `renderRisks(List<HazardPublic>)`, restored the `binding == null || reports == null` guard inside `renderRisks(List<HazardPublic>)`, and removed unused `Report` and `ReportStatus` imports.
* `docs/database-layer.md` — removed duplicated pre-merge sentences in §9.3 left over from merge commit `00d8458`.

**How it was checked**

* Inspected GitHub Actions failed job `156736352279` on PR #10 (`RiskOverviewActivity.java:88: error: illegal start of expression`) and audited the merge diff of `00d8458` plus scanned the repo for leftover conflict markers (none found).
* Ran `.\gradlew.bat --no-daemon :app:lintDebug :app:testDebugUnitTest :app:compileDebugAndroidTestJavaWithJavac :app:assembleDebug` with JDK 25: **BUILD SUCCESSFUL**; 18/18 JVM unit tests passed.
* Not run on a physical device or emulator.

**What stayed human**

* Initiating the PR #10 check, reviewing the conflict fix, and approving the pull request merge.

**Follow-ups**

* Verify PR #10's GitHub Actions check (`Lint, test, and build debug APK`) turns green after pushing.
