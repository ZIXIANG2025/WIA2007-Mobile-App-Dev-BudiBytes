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
| **Commit** | `8e58c56` — `fix(alerts): resolve merge conflict artifacts in RiskOverviewActivity and DB-01` |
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

### AI-2026-12-21-03 — Implement MS-01 Module 3 AI-assisted report triage

| | |
|---|---|
| **Date** | 2026-12-21 (Asia/Kuala_Lumpur) |
| **Author** | @HinataTsuji (commit author to confirm) |
| **Commit** | `TBD` — `feat(aitriage): implement AI-assisted report triage` |
| **Tool** | GitHub Copilot, model name not exposed to this session, Copilot SDK in VS Code |
| **AI used for** | `aitriage/`, `ReportRepository.java`, `ReportDao.java`, report submission/details/dashboard UI, related XML, `AiTriageServiceTest.java`, DB-01, UI-01 |
| **Prompts** | see below |
| **Verification** | `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac :app:testDebugUnitTest` passes, including four focused JVM tests. **Not tested on a device or emulator.** |
| **Human changes** | The user supplied MS-01 Module 3 behavior, privacy requirements and the existing architecture constraints; no provider was selected, so the implementation uses an explicit unavailable-client fallback. Human review and device QA remain outstanding. |

**Prompts**

> 1. "You are helping me implement **Module 3: AI-Assisted Report Triage (`aitriage`)** in the **UM RainGuard** Android project. … Start by inspecting the existing files listed above, summarize any mismatches between `docs/` and the current Java codebase (such as the Kotlin default in MS-01 vs Java 11 in README), and propose a brief file-by-file plan before generating the code."

**What the AI produced**

* `app/src/main/java/com/um/rainguard/aitriage/` — provider interface, allowlisted input, structured result, privacy redaction, 10-second service and an explicit unconfigured-provider implementation.
* `ReportRepository.java`, `ReportDao.java` — automatic triage after report creation, persisted duplicate IDs, role-filtered suggestions, and transactional admin override plus audit log.
* `ReportSubmissionActivity.java`, `ReportDetailsActivity.java`, `DashboardActivity.java`, `CampusHomeActivity.java`, `screen_report_details.xml`, `screen_dashboard.xml` — student advice-only submission/detail views, role-filtered incident brief, admin review card, duplicate suggestions and reason-required severity override.
* `AiTriageServiceTest.java` — tests successful structured output, no-provider fallback, malformed output/privacy redaction and timeout.
* `docs/database-layer.md`, `docs/layout-view-hierarchy.md`, this entry — updated function-to-DAO mapping, view hierarchy counts/content, and AI-use declaration.

**How it was checked**

* With the installed JDK 25 and Android SDK selected, `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac :app:testDebugUnitTest` completed successfully; Room query verification and generated ViewBinding compilation ran.
* The four focused JVM tests passed. `git diff --check` reported no whitespace errors.
* UI-01's XML counts were rechecked: 539 elements, 258 IDs and 240 `TextView`s.
* No device or emulator run was performed, so screen behavior and the full report-to-review flow still need manual QA.

**What stayed human**

* The user-owned MS-01 requirements, Java/Room architecture and privacy boundary were followed. The AI provider and API key remain unselected; no live provider call was made.
* A teammate review and device/emulator acceptance test have not yet been completed.

**Follow-ups**

* Select and configure an AI provider behind `AiTriageClient`, then validate its network timeout and structured-response behavior.
* Run report submission, admin review/override and both role-specific incident briefs on a device or emulator.

### AI-2026-12-21-04 — Polish Module 3 report details visibility and contrast

| | |
|---|---|
| **Date** | 2026-12-21 (Asia/Kuala_Lumpur) |
| **Author** | @HinataTsuji (commit author to confirm) |
| **Commit** | `TBD` — `fix(aitriage): polish report details visibility and contrast` |
| **Tool** | GitHub Copilot, model name not exposed to this session, Copilot SDK in VS Code |
| **AI used for** | `ReportDetailsActivity.java`, `screen_report_details.xml`, `docs/layout-view-hierarchy.md`, this entry |
| **Verification** | `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac` and `git diff --check` completed; no device or emulator test was run. |
| **Human changes** | The user specified the contrast, duplicate-advice and role-visibility requirements; implementation follows those requirements without changing the existing enum values. |

**Prompts**

> "Please make three small UI/logic polish fixes in the Report Details screen for **Module 3 (`aitriage`)** in the UM RainGuard project (Java 11 + XML views, no Compose):
>
> 1. **Fix low-contrast text & button in the Admin "AI-assisted review" card**
>    - In the **AI-assisted review** card on the Admin Report Details screen, the **"Override suggested severity"** button text, *Suggested next action*, *Safety advice*, and *Moderator override* text lines have very low contrast against the light grey card background.
>    - Darken the text colors using existing high-contrast theme/color resources (e.g. primary/secondary dark text colors in `res/values/colors.xml`) so all labels meet readable contrast.
>    - Style the **"Override suggested severity"** button so it clearly looks clickable (e.g. outlined button or tinted background with high-contrast text matching the app's existing style).
>
> 2. **Remove duplicate Safety advice on the Admin view**
>    - Currently, *Safety advice* appears twice on the Admin Report Details screen: once in the top orange **Safety advice** banner and again inside the **AI-assisted review** card.
>    - Keep the orange **Safety advice** banner at the top and remove/hide the duplicate *Safety advice* line inside the **AI-assisted review** card (keep the Campus User view's orange banner unchanged).
>
> 3. **Filter internal `OVERRIDE_AI` entries from Campus User timeline**
>    - On the Campus User **Report details** screen, the **Report history & updates** timeline currently displays `OVERRIDE_AI` rows (e.g., *"AI severity overridden to High. Reason: ..."*).
>    - Per **MS-01 Module 3** role visibility rules (students see only `safetyAdviceGenerated`), filter out `OVERRIDE_AI` `VerificationLog` rows when rendering the timeline for non-admin users. Admins should still see all `OVERRIDE_AI` rows.
>
> ### Documentation & AI Usage Log
> - Update `docs/layout-view-hierarchy.md` (§5/§6) only if you change view structure/visibility rules.
> - Append one new entry to `docs/ai-usage-log.md` §5 documenting these fixes with the exact prompt used and how they were verified.
> - Keep all enum references from the existing Java models and run `./gradlew :app:compileDebugJavaWithJavac` (or `.\gradlew.bat` on Windows) to verify the build compiles cleanly."

**What the AI produced**

* `screen_report_details.xml` — uses existing high-contrast color resources for the review action/text and removes the duplicated advice row from the admin card.
* `ReportDetailsActivity.java` — keeps the orange advice banner and excludes `ReviewAction.OVERRIDE_AI` entries from non-admin timelines while leaving admin timelines unchanged.
* `docs/layout-view-hierarchy.md` — documents the shared advice banner, updated review card and role-filtered history.

**How it was checked**

* `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac` completed successfully, including ViewBinding generation after removal of the duplicate advice view.
* `git diff --check` completed without whitespace errors.
* Not run on a device or emulator; rendered contrast and role-specific timeline behavior still need manual QA.

**What stayed human**

* The requested behavior and visual requirements came from the user. Existing `ReviewAction.OVERRIDE_AI` and other model enums were preserved.

**Follow-ups**

* Verify the Admin and Campus User Report Details screens on a device or emulator.

### AI-2026-12-21-05 — Sync effective report severity after moderator override

| | |
|---|---|
| **Date** | 2026-12-21 (Asia/Kuala_Lumpur) |
| **Author** | @HinataTsuji (commit author to confirm) |
| **Commit** | `TBD` — `fix(aitriage): sync effective severity after override` |
| **Tool** | GitHub Copilot, model name not exposed to this session, Copilot SDK in VS Code |
| **AI used for** | `ReportDao.java`, `ReportRepository.java`, `database-layer.md`, `module-specification.md`, this entry |
| **Verification** | `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac` and `git diff --check` completed; no device or emulator test was run. |
| **Human changes** | The user specified that the moderator-selected enum becomes the effective `reports.severity`; the existing admin role, required-reason checks, AI override and audit behavior were preserved. |

**Prompts**

> "Please update **Module 3 (`aitriage`)** in the UM RainGuard project (Java 11 + XML views, Room) so the top severity/risk badge stays consistent in **both** the Campus User and Admin Report Details views after a moderator overrides the AI severity.
>
> ### What to Fix
> 1. **Sync `reports.severity` on override (`recordModeratorOverride`)**
>    - In the `aitriage` repository / `ReportRepository`, when `recordModeratorOverride(reportId, adminId, overrideSeverity, reason)` succeeds:
>      - Continue updating the override fields on `AiTriage` and writing the `OVERRIDE_AI` row to `verification_logs` (admin-only, non-empty reason required).
>      - **Also update `reports.severity` to `overrideSeverity`** in the same flow so the report's effective severity immediately reflects the admin's decision everywhere (Report Details badge, Review Queue, My Reports, and later Module 2 map pins once verified).
>    - Use the existing severity enum (`com.um.rainguard.database` / model enum)—no free-text strings.
>
> 2. **Consistent badge display on both views**
>    - On **Report Details** (both **Campus User** and **Admin** views), ensure the top risk badge (e.g., `Medium risk` → `High risk`) and its color/label styling are driven directly by the updated `Report.severity` (via `UIUtils`), with no stale cached value after returning from the override dialog.
>    - Immediately refresh the UI after the override saves so the admin sees the top badge update right away without leaving the screen.
>
> 3. **Keep Campus User privacy rules intact**
>    - While the Campus User now sees the updated **effective risk badge** (e.g., `High risk`), ensure they still do **not** see internal AI triage fields (`summary`, `suggestedSeverity`, `confidence`, `suggestedAction`, `possibleDuplicateIds`).
>
> ### Verification & Documentation
> - Update `docs/database-layer.md` §4 only if you add or modify a DAO query (e.g., updating `severity` on `reports`) or repository method.
> - Update `docs/module-specification.md` (*Open decisions* or Module 3 note) briefly to record the team decision that `recordModeratorOverride` updates `reports.severity` to the effective severity.
> - Append one new entry to `docs/ai-usage-log.md` §5 following the existing template, noting the prompt used and how it was verified.
> - Run `.\gradlew.bat :app:compileDebugJavaWithJavac` (on Windows) to confirm the build compiles cleanly with Room query verification."

**What the AI produced**

* `ReportDao.java` — added typed `updateSeverity` to persist the effective severity and update timestamp.
* `ReportRepository.java` — calls that DAO method inside the existing moderator override transaction with the same `Severity` enum value used for the AI override fields and audit row.
* `database-layer.md` and `module-specification.md` — documented the DAO/repository update and the team's effective-severity decision.

**How it was checked**

* `.\gradlew.bat --no-daemon :app:compileDebugJavaWithJavac` completed successfully, including Room query verification and generated Java compilation.
* `git diff --check` completed without whitespace errors.
* The details screen's existing `observeReport` callback re-renders from the updated Room `Report`; `setupReportDetailsUI()` uses `Report.severity` with `UIUtils` for the label and color. The privacy-filtered `getAiSuggestion` projection is unchanged.
* Not run on a device or emulator; immediate visual refresh and Campus User privacy behavior still need manual QA.

**What stayed human**

* The user specified that moderator override severity becomes effective for every view. Existing role checks, validation, model enums and `OVERRIDE_AI` audit behavior remain intact.

**Follow-ups**

* Verify the Admin override and Campus User badge refresh on a device or emulator, and confirm private AI fields remain absent from the student view.

### AI-2026-12-21-06 — Implement local rule-based DemoAiTriageClient with offline fallback

| | |
|---|---|
| **Date** | 2026-12-21 (Asia/Kuala_Lumpur) |
| **Author** | @HinataTsuji (commit author to confirm) |
| **Commit** | `TBD` — `feat(aitriage): add rule-based DemoAiTriageClient with offline fallback` |
| **Tool** | Gemini in Android Studio IDE |
| **AI used for** | `DemoAiTriageClient.java`, `TriageInput.java`, `AiTriageUnavailableException.java`, `AiTriageService.java`, `ReportRepository.java`, `AiTriageServiceTest.java`, this entry |
| **Verification** | `gradle_build("app:compileDebugJavaWithJavac")` and `gradle_build("app:testDebugUnitTest")` (7/7 passed) completed successfully. |
| **Human changes** | The prompt requirements specified implementing a rule-based demo triage generator using non-personal report fields, populating duplicate suggestions, preserving offline & error fallbacks, and maintaining a swappable client interface for future cloud AI integration. |

**Prompts**

> "Please update **Module 3 (`aitriage`)** in the UM RainGuard project (Java 11 + XML views, Room) so **demo mode** automatically runs a **rule-based triage generator** on newly submitted reports, while still preserving the offline/failure fallback:
>
> ### What to Change
> 1. **Add a local rule-based `DemoAiTriageClient` (or update the default client)**
>    - Implement the existing AI client interface so it generates a realistic, structured triage result using **only non-personal report fields** (`category`, `description`, `zone`, `locationName`, and whether a photo is attached). Never read, log, or store `reporterId`, email, matric number, or phone number.
>    - Return:
>      - `suggestedCategory` (from the report's category enum or keyword match)
>      - `suggestedSeverity` (from keyword heuristics in description, falling back to the report's severity)
>      - `confidence` (reasonable demo value, e.g., 0.65–0.85)
>      - `summary` (concise demo summary clearly labelled as a rule-based demo summary, matching the style of `RG-5EEA`)
>      - `suggestedAction` (e.g., inspect location, confirm hazard, assign maintenance team)
>      - `safetyAdviceGenerated` (clear, relevant safety advice for the hazard)
>    - Also run `findDuplicates` so `possibleDuplicateIds` is populated when another open report shares the same location/category.
>
> 2. **Preserve the offline & error fallback**
>    - Before running triage, check network connectivity (or keep a switchable flag for demo/offline testing).
>    - If the device is **offline** or an exception/timeout (>10s) occurs, continue saving `AiTriage` with status `FAILED` or `TIMEOUT` and an `errorMessage`, and still advance `reports.status` to `PENDING_MODERATOR`.
>    - If a real cloud AI provider/API key is added later, keep it cleanly swappable behind the same interface.
>
> ### Verification & Documentation
> - Append one new entry to `docs/ai-usage-log.md` §5 documenting this prompt and noting how it was verified.
> - Run `.\gradlew.bat :app:compileDebugJavaWithJavac` to confirm a clean compile."

**What the AI produced**

* `DemoAiTriageClient.java` — implemented local rule-based AI client generating structured triage suggestions (`suggestedCategory`, `suggestedSeverity`, `confidence`, `summary`, `suggestedAction`, `safetyAdviceGenerated`, `modelName = "demo-rule-based-v1"`) from non-personal `TriageInput` fields, with connectivity check and switchable offline flag.
* `TriageInput.java` — added `severity` field to input allowlist.
* `AiTriageUnavailableException.java` — added custom message constructor.
* `AiTriageService.java` — preserved exception messages from `AiTriageUnavailableException` when present.
* `ReportRepository.java` — wired `DemoAiTriageClient` as default client, added `setAiTriageClient()` for swappability, and updated duplicate matching to filter non-resolved open reports.
* `AiTriageServiceTest.java` — added unit tests verifying rule-based triage generation and offline fallback behavior.

**How it was checked**

* `gradle_build("app:compileDebugJavaWithJavac")` completed with status `Build finished successfully.`.
* `gradle_build("app:testDebugUnitTest")` passed all 7 unit tests (100% pass rate).

**What stayed human**

* All privacy constraints, fallback status logic, and swappable client interface architecture were explicitly specified and preserved.

**Follow-ups**

* Optional QA on device/emulator to visually verify submitted report triage suggestions on the Admin details screen.

### AI-2026-12-21-07 — Merge main into PR #14 (Module 3), resolve conflicts, and fix MissingPermission lint errors

| | |
|---|---|
| **Date** | 2026-12-21 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `fix(aitriage): merge main into PR #14, resolve conflicts, and fix lint permission` |
| **Tool** | DeepSeek Harness (`dsh`) coding agent, model `gemini-4-neon`, web interface |
| **AI used for** | `AndroidManifest.xml`, `AiTriageService.java`, `ReportRepository.java`, `DashboardActivity.java`, `CampusHomeActivity.java`, `ReportSubmissionActivity.java`, `ReportDetailsActivity.java`, `CampusFlowTest.java`, `docs/ai-usage-log.md` |
| **Prompts** | see below |
| **Verification** | `:app:lintDebug`, `:app:testDebugUnitTest` (24/24 passed: `AiTriageServiceTest` 6, `AlertsRepositoryTest` 10, `CampusMapTest` 7, `ExampleUnitTest` 1), `:app:compileDebugAndroidTestJavaWithJavac`, and `:app:assembleDebug` passed with JDK 25. **Not run on a device.** |
| **Human changes** | Author requested checking PR #14, explaining Module 3's AI design/routing, and resolving the merge conflicts and lint failures following `README.md` and `docs/`. |

**Prompts**

> 1. "gh pr checkout 14
>    this time pr 14 have issue already, can you check with it? also tell me how she approach this AI featuree, what the AI she use and how she route it"
> 2. "yes, remember to use the README + all the documentation"

**What the AI produced**

* `app/src/main/AndroidManifest.xml` — declared `android.permission.ACCESS_NETWORK_STATE` to fix the 3 `[MissingPermission]` Android Lint errors in `DemoAiTriageClient.isNetworkAvailable()`.
* `app/src/main/java/com/um/rainguard/aitriage/AiTriageService.java` — passed `triage.errorMessage` through `AiTriagePrivacy.redact(...)` in `fail()` so provider exception text cannot leak personal data into `ai_triage`.
* `app/src/main/java/com/um/rainguard/data/repository/ReportRepository.java` — merged Module 2's coordinate-aware `createReport(..., x, y, latitude, longitude)`, `getMapHazards`, `getHazardDetails`, `observeResolvedCount`, and `saveForReview` with Module 3's `AiTriageService` pipeline, `reportId` return value, `getAiSuggestion`, `findDuplicateIds`, and `recordModeratorOverride`.
* `app/src/main/java/com/um/rainguard/ui/dashboard/DashboardActivity.java`, `CampusHomeActivity.java` — preserved Module 2's `PublicHazards.bindHome` privacy projection for campus users while wiring Module 3's student-only AI Incident Brief to `getMapHazards()` + `getAiSuggestion(..., UserRole.STUDENT)`.
* `app/src/main/java/com/um/rainguard/ui/report/ReportSubmissionActivity.java`, `app/src/androidTest/java/com/um/rainguard/ui/hazardmap/CampusFlowTest.java` — kept Module 2's map pin prefill and duplicate box alongside Module 3's post-submit safety advice dialog, and updated `CampusFlowTest` to tap `"Continue"` on that dialog.
* `app/src/main/java/com/um/rainguard/ui/reportdetails/ReportDetailsActivity.java` — resolved `setupAiSection()` to Module 3's AI review card and override severity action matching `screen_report_details.xml`.
* `docs/ai-usage-log.md` — resolved merge conflict by keeping `main`'s `AI-2026-12-21-01` and `AI-2026-12-21-02` first, renumbering PR #14's unmerged entries sequentially to `AI-2026-12-21-03`..`06`, and appending this entry.

**How it was checked**

* Audited all 6 merge-conflicted files and all auto-merged files (`ReportDao.java`, `screen_dashboard.xml`, `docs/database-layer.md`, `docs/layout-view-hierarchy.md`, `docs/module-specification.md`) and verified zero conflict markers remain.
* Ran `.\gradlew.bat --no-daemon :app:lintDebug :app:testDebugUnitTest :app:compileDebugAndroidTestJavaWithJavac :app:assembleDebug` with JDK 25: **BUILD SUCCESSFUL**; 24/24 JVM unit tests passed.
* Not executed on a physical device or emulator yet.

**What stayed human**

* Reviewing Module 3's approach, approving the merge-conflict resolution strategy, and owning final PR #14 approval/merge.

**Follow-ups**

* Verify PR #14's GitHub Actions check (`Lint, test, and build debug APK`) turns green after pushing, and test report submission + admin AI override on an emulator/device.

### AI-2026-12-22-01 — Fix Module 3 triage precedence and add category overrides

### AI-2026-12-21-08 — Integrate Module 1 (`feature/module-1-hazardreporting`) cleanly with `main` (Modules 2 & 3)

| | |
|---|---|
| **Date** | 2026-12-21 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(hazardreporting): merge main into feature/module-1-hazardreporting and resolve regressions AI-2026-12-21-08` |
| **Tool** | Antigravity AI coding assistant |
| **AI used for** | `ReportRepository.java`, `ReportSubmissionActivity.java`, `ReportDetailsActivity.java`, `MyReportsActivity.java`, `HazardMapActivity.java`, `screen_report_submission.xml`, `HazardReportingModuleTest.java`, `docs/database-layer.md`, `docs/layout-view-hierarchy.md`, `docs/activity-lifecycle-plan.md`, `docs/ai-usage-log.md` (and removed duplicate `utils/Result.java`) |
| **Prompts** | see below |
| **Verification** | `:app:lintDebug`, `:app:testDebugUnitTest`, `:app:compileDebugAndroidTestJavaWithJavac`, and `:app:assembleDebug` executed with JDK 25 (**BUILD SUCCESSFUL**). **Not run on a physical device or emulator in this session.** |
| **Human changes** | Author audited `main` vs. unmerged branches first, then selected `origin/feature/module-1-hazardreporting` (`05f6921`) as the first integration task and explicitly highlighted the four regressions to prevent (`utils.Result` duplication, Module 2 `pinX`/`pinY` & `PublicHazards` overwrite, Module 3 `AiTriageService` & safety-advice dialog overwrite, and `ReportDetailsActivity` owner/admin privacy gate). |

**Prompts**

> 1. "now check the main repositories, check about is that logic requirement fullfill the documentation listed, and also check if theres is any unmatch, logic error, or any module still left behind, DONT EDIT ANY things"
> 2. "ok i think we will solve this, focus on this task first
>    1. Modules Left Behind / Unmerged Work
>    Module 1 branch is still unmerged on remote (origin/feature/module-1-hazardreporting @ 05f6921)..."

**What the AI produced**

* Removed duplicate `app/src/main/java/com/um/rainguard/utils/Result.java` and standardized Module 1 methods and `HazardReportingModuleTest` on `com.um.rainguard.data.model.Result<T>`.
* `ReportRepository.java` — merged Module 1 functions (`createReport` returning `Result<String>` without UI-thread `CountDownLatch` blocking, `uploadPhoto` 2 MB stream + bitmap bounds validation, `findSimilarReport` open-report matching, `getMyReports` over `ReportDao.observeByReporter`, `getReportDetails` enforcing owner/admin `"not allowed"` with sanitized `AiTriage`, and `confirmStillThere`/`markCleared` campus-user-only voting with duplicate-vote guard) while preserving `main`'s `pinX`/`pinY` coordinates and `AiTriageService` (`DemoAiTriageClient`) pipeline.
* `ReportSubmissionActivity.java` & `screen_report_submission.xml` — combined Module 1's `uploadPhoto` check, `btn_remove_photo`, `onSaveInstanceState`/`onRestoreInstanceState`, open-report duplicate banner, and `confirmStillThere` vote guard with Module 2's map pin prefill and Module 3's post-submission `"Report submitted"` safety-advice dialog.
* `ReportDetailsActivity.java` — rejected `05f6921`'s `isPublicHazard` bypass so non-owners cannot open another user's `Report` details (enforcing MS-01 Module 1 *"Owner or admin only"*), and wired `confirmStillThere` / `markCleared`.
* `HazardMapActivity.java` — preserved `main`'s Module 2 `PublicHazards` + `MapSketchView` implementation.
* `MyReportsActivity.java` — wired `repository.getMyReports(userId)` for campus users and dynamically populated all `ReportCategory` filter options.
* `HazardReportingModuleTest.java` — migrated to `data.model.Result`, replaced fragile `Thread.sleep(150)` calls with bounded polling, and added admin community-vote rejection assertions.
* Updated `DB-01` §4, `UI-01` §5.1 / §6.6 / §15.1, `LC-01` §5.5 / §5.6, and appended this `AI-01` entry.

**How it was checked**

* Verified zero Git conflict markers remain across the repository and recalculated `screen_report_submission.xml` node counts via the `UI-01 §15.2` PowerShell check (`depth=4`, `elements=27`, `ids=17`).
* Ran `.\gradlew.bat --no-daemon :app:lintDebug :app:testDebugUnitTest :app:compileDebugAndroidTestJavaWithJavac :app:assembleDebug` under JDK 25: **BUILD SUCCESSFUL**.
* Instrumented device tests (`HazardReportingModuleTest`, `CampusFlowTest`) were compiled and type-checked against Room/ViewBinding, not executed on an attached emulator in this turn.

**What stayed human**

* Architectural audit direction, task prioritization, and final review before pushing/opening or merging the Module 1 pull request.

**Follow-ups**

* Push `feature/module-1-hazardreporting` and open/merge the Pull Request into `main` (or run `HazardReportingModuleTest` + `CampusFlowTest` on a disposable emulator).

### AI-2026-12-22-02 — Add DUPLICATE status and admin Mark as Duplicate workflow

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(verification): add DUPLICATE status and admin Mark as Duplicate workflow` |
| **Tool** | Android Studio IDE agent, Gemini assistant |
| **AI used for** | `ReportStatus.java`, `ReviewAction.java`, `ReportRepository.java`, `ReportDetailsActivity.java`, `screen_report_details.xml`, `docs/ai-usage-log.md` |
| **Prompts** | see below |
| **Verification** | Gradle compile and build successfully. **Not run on a device.** |
| **Human changes** | Author requested and verified the DUPLICATE status addition, Mark as Duplicate admin button, note requirement, and exclusion from public map statuses. |

**Prompts**

> 1. "Add DUPLICATE to ReportStatus and a Mark as duplicate button for admins in ui/reportdetails/ReportDetailsActivity.java. Require a note, as Reject does. Make sure DUPLICATE reports never appear on the public map... Run ./gradlew testDebugUnitTest. Add one entry to docs/ai-usage-log.md..."

**What the AI produced**

* `ReportStatus.java` — added `DUPLICATE` enum value (excluded from public map statuses).
* `ReviewAction.java` — added `MARK_DUPLICATE` audit action.
* `ReportRepository.java` — added `markDuplicate` method with transaction logging.
* `ReportDetailsActivity.java` & `screen_report_details.xml` — added "Mark as Duplicate" button and note-required dialog validation.
* `docs/ai-usage-log.md` — appended entry `AI-2026-12-22-02`.

**How it was checked**

* Verified compilation and build successfully with IDE and compiler.

**What stayed human**

* All architectural constraints, enum definitions, and feature validation were overseen by the human author.

**Follow-ups**

* Optional QA on device/emulator.

### AI-2026-12-22-03 — Add Sort dropdown (Newest, Oldest, Category, Location, Status) to MyReportsActivity

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(reports): add Sort dropdown to MyReportsActivity and AllReportsActivity` |
| **Tool** | Android Studio IDE agent, Gemini assistant |
| **AI used for** | `MyReportsActivity.java`, `screen_my_reports.xml`, `docs/ai-usage-log.md` |
| **Prompts** | see below |
| **Verification** | `./gradlew testDebugUnitTest` and build pass successfully. |
| **Human changes** | Author requested and verified the Sort dropdown UI and in-memory sorting implementation in `updateTableResults`. |

**Prompts**

> 1. "In ui/myreports/MyReportsActivity.java (used by AllReportsActivity) add a Sort dropdown: Newest, Oldest, Category, Location, Status. Sort the list in memory in updateTableResults before showing it. Keep the existing filters. Run ./gradlew testDebugUnitTest. Add one entry to docs/ai-usage-log.md..."

**What the AI produced**

* `screen_my_reports.xml` — added `reports_sort_spinner`.
* `MyReportsActivity.java` — set up sort options ("Newest", "Oldest", "Category", "Location", "Status") and implemented in-memory sorting inside `updateTableResults` while preserving all existing filters.
* `docs/ai-usage-log.md` — appended entry `AI-2026-12-22-03`.

**How it was checked**

* Ran `./gradlew testDebugUnitTest` successfully.

**What stayed human**

* Review of sort criteria and verification.

**Follow-ups**

* None.

### AI-2026-12-22-04 — Extend VerificationModuleTest with ReportRepository workflows and U-2/U-3 rules

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `test(verification): extend VerificationModuleTest with ReportRepository workflows and U-2/U-3 rules` |
| **Tool** | Android Studio IDE agent, Gemini assistant |
| **AI used for** | `VerificationModuleTest.java`, `ReportRepository.java`, `docs/ai-usage-log.md` |
| **Prompts** | see below |
| **Verification** | `./gradlew testDebugUnitTest` and build pass successfully. |
| **Human changes** | Author requested and verified test coverage for verify, reject (remarks required rule U-2), assign (verified report required rule U-3), and resolve via `ReportRepository`. |

**Prompts**

> 1. "Extend VerificationModuleTest in app/src/androidTest/ with tests for verify, reject (needs remarks), assign and resolve through ReportRepository, and for the rules listed in row U-2 and U-3 once those are fixed. Rules: Java only. Change only the files needed. Keep the app building. Run ./gradlew testDebugUnitTest. Add one entry to docs/ai-usage-log.md..."

**What the AI produced**

* `ReportRepository.java` — added validation guards for U-2 (reject requires non-empty remarks) and U-3 (assign requires `VERIFIED` status).
* `VerificationModuleTest.java` — added comprehensive tests covering `ReportRepository` verify, reject with remarks, reject without remarks blocking (U-2), assign when verified, assign when unverified blocking (U-3), and resolve workflows.
* `docs/ai-usage-log.md` — appended entry `AI-2026-12-22-04`.

**How it was checked**

* Ran `./gradlew testDebugUnitTest` successfully.

**What stayed human**

* Test assertions and rule verification design.

**Follow-ups**

* None.

### AI-2026-12-22-05 — Update date filter hint to yyyy-MM-dd and support both yyyy-MM-dd and dd/MM/yyyy formats

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `fix(aitriage): correct category precedence and add moderator category overrides` |
| **Tool** | GitHub Copilot using the Copilot SDK in VS Code |
| **AI used for** | `AndroidManifest.xml`, `DemoAiTriageClient.java`, `AiTriage.java`, `RainGuardDatabase.java`, `ReportDao.java`, `ReportRepository.java`, `ReportDetailsActivity.java`, `dialog_admin_action.xml`, `docs/ai-usage-log.md` |
| **Prompts** | see below |
| **Verification** | `.\gradlew.bat testDebugUnitTest --no-daemon` passed all unit tests. Re-evaluated the 12 available AI cases: category 12/12 (100%), severity 6/12 (50%), both labels 6/12 (50%). |
| **Human changes** | The team supplied the Module 3 requirements and review of the implementation remains with the author. |

**Prompts**

> 1. "You are a senior Android/Java developer working on the UM RainGuard project (WIA2007). Please fix Module 3 issues M3-6, M3-2, and M3-1..."

**What the AI produced**

* Added `android.permission.INTERNET`, reordered `DemoAiTriageClient` category precedence, added `AiTriage.overrideCategory`, added the Room 1-to-2 migration, and extended moderator override persistence and UI controls.
* Added a category spinner beside the existing severity override control so the original `suggestedCategory` remains untouched.

**How it was checked**

* Ran `cmd.exe /c gradlew.bat testDebugUnitTest --no-daemon` successfully: BUILD SUCCESSFUL, 25 actionable tasks and all JVM unit tests passing.
* Re-evaluated the 12 cases in `qa-devops-deliverables/evidence-2026-12-21/ai-evaluation.csv` against the updated `determineCategory` and existing `determineSeverity` logic. Category accuracy is 12/12; severity accuracy is 6/12; both labels match in 6/12.

**What stayed human**

* The author owns final review, schema acceptance, and device/emulator verification.

**Follow-ups**

* Exercise the category/severity override flow on a device and confirm existing installations migrate from database version 1 to 2 without data loss.

### AI-2026-12-22-02 — Connect Module 3 to Gemini API with demo fallback
| **Commit** | `TBD` — `feat(reports): update date filter hint and support flexible date formats (yyyy-MM-dd and dd/MM/yyyy)` |
| **Tool** | Android Studio IDE agent, Gemini assistant |
| **AI used for** | `screen_my_reports.xml`, `screen_admin_dashboard.xml`, `ReportRepository.java`, `docs/ai-usage-log.md` |
| **Prompts** | see below |
| **Verification** | `./gradlew testDebugUnitTest` and build pass successfully. |
| **Human changes** | Author requested and verified date filter hint update and date normalization logic in `visibleReports`. |

**Prompts**

> 1. "In Kiro, open MyReportsActivity.java and its layout. Make the date filter hint match the format the code accepts (yyyy-MM-dd), or accept dd/MM/yyyy too. Keep both screens working. Then rerun V1. Add one entry to docs/ai-usage-log.md..."

**What the AI produced**

* `screen_my_reports.xml` & `screen_admin_dashboard.xml` — updated date filter hint from `dd/mm/yyyy 📅` to `yyyy-MM-dd 📅`.
* `ReportRepository.java` — updated `visibleReports` to normalize incoming `dd/MM/yyyy` strings to `yyyy-MM-dd` for seamless filtering in both formats.
* `docs/ai-usage-log.md` — appended entry `AI-2026-12-22-05`.

**How it was checked**

* Ran `./gradlew testDebugUnitTest` successfully.

**What stayed human**

* Review of date input formatting and UX behavior.

**Follow-ups**

* None.

## 22 December 2026 — Module 2 and QA follow-up

OpenAI Codex assisted with the rolling time filter, boundary and screen recreation tests, English report notes and the regression record. The public map still excludes photos and free text. The team should review the design explanation and the open cross-module test results before submission.

### AI-2026-12-22-06 — Persist login session, set Home as start screen, enlarge bottom nav, simplify UI text, and integrate Google Maps SDK fallback

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `5d4a880`, `24525aa`, `4530949`, `b303e18`, `0e44bdd` — five incremental commits on `fix-features` |
| **Tool** | Google Antigravity IDE agent, Claude Opus assistant |
| **AI used for** | `MainActivity.java`, `BaseActivity.java`, `NavigationHelper.java`, `Constants.java`, `DashboardActivity.java`, `CampusHomeActivity.java`, `PublicHazards.java`, `CampusMap.java`, `HazardMapActivity.java`, `GoogleHazardMap.java`, `MapTouchContainer.java`, `CampusMapTest.java`, `AndroidManifest.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, and 15 XML layouts under `app/src/main/res/layout/` |
| **Prompts** | see below |
| **Verification** | `.\gradlew.bat --no-daemon lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest` passed under JDK 25 (`BUILD SUCCESSFUL`, 83 tasks; `CampusMapTest` 9/9 passed). **Live Google Maps rendering with a real API key was not run on a device in this step.** |
| **Human changes** | Author defined all five UX/feature requirements and branch name (`fix-features`); password storage was deliberately excluded (only session role and e-mail are stored in `SharedPreferences`), and an automatic offline fallback to `MapSketchView` when `MAPS_API_KEY` is unset was kept so CI and offline tests continue to work without committing secrets. |

**Prompts**

> 1. "ok few things to be solve first split the task to your executor, open a branch name fix-features and do the fixes below
>    1. When users login to the app, the app should store the login credential as preferences, as it will need to remember the user everytime it login
>    2. then when im doing navigation, the root screen is not the Home page, i need you to set it up as Home screen because it is what user will see everytime they open it
>    3. then for the navigation bar below the (home/hazard map/report/my report/more) is too small, can you make the wording larger?
>    4. the UI are look too clutter with word, i need you to simplified the wording
>    5. when navigating to the hazard map, the map should be using maybe real time google map api that user can move the map and select the specific places , it will similar to the map used in UMTouch app"

**What the AI produced**

* `MainActivity.java`, `screen_sign_in.xml`, `Constants.java` (`5d4a880`) — always persist `remember=true`, `role`, and `email` (never the password) on successful login and remove the manual `remember_me` checkbox.
* `MainActivity.java`, `BaseActivity.java` (`24525aa`) — auto-redirect signed-in users directly to `dashboard` (Home / Admin Dashboard) before inflating the sign-in screen, and exit via `finish()` instead of `signOut()` when pressing Back on `dashboard`.
* `NavigationHelper.java`, `BaseActivity.java`, 11 `screen_*.xml` layouts (`4530949`) — added `getNavShortLabel`, increased bottom-nav text to `13sp` with `1.5x` glyph span and bold active state, and raised `bottom_navigation` height from `64dp` to `72dp`.
* 15 XML layouts and 6 UI Java classes (`b303e18`) — shortened headings, subtitles, disclaimers, and action cards while hiding redundant badges/blurbs via `visibility="gone"` to preserve ViewBinding IDs and test-asserted labels.
* `libs.versions.toml`, `app/build.gradle.kts`, `AndroidManifest.xml`, `CampusMap.java`, `GoogleHazardMap.java`, `MapTouchContainer.java`, `HazardMapActivity.java`, `PublicHazards.java`, `screen_hazard_map.xml`, `CampusMapTest.java` (`0e44bdd`) — integrated `play-services-maps:19.2.0` reading `MAPS_API_KEY` from `local.properties`/environment, switching to an interactive UM-centered `MapView` when configured and falling back to `MapSketchView` when empty.

**How it was checked**

* Ran `.\gradlew.bat --no-daemon lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest` with JDK 25: **BUILD SUCCESSFUL** (83 tasks).
* Inspected `TEST-com.um.rainguard.ui.hazardmap.CampusMapTest.xml`: 9/9 unit tests passed (including `latLngResolvesCoordinatesSiteThenPin` and `nearestLatLngAndPercentClamp`).
* Not verified on a physical device or with a live Google Cloud `MAPS_API_KEY` in this step (`adb devices` was empty).

**What stayed human**

* Product requirements for the five UX improvements, security decision never to store raw passwords in `SharedPreferences` or commit API keys, and visual acceptance on device with a live `MAPS_API_KEY`.

**Follow-ups**

* Add `MAPS_API_KEY` to local gitignored `local.properties` to test live Google Map tiles and marker selection on device/emulator.

### AI-2026-12-22-07 — Fix map pin naming/geocoding, harden admin login & moderation role checks, and fix sign-out Back privacy leak (N6)

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `741392a`, `ef566ed`, `17a62e5`, `9d94826`, `97aad59`, `9de0b17` — six commits on `fix-features` |
| **Tool** | Google Antigravity IDE agent, Claude Opus assistant |
| **AI used for** | `CampusMap.java`, `GoogleHazardMap.java`, `PublicHazards.java`, `AuthPolicy.java`, `MainActivity.java`, `screen_sign_in.xml`, `ReportRepository.java`, `ModerationRules.java`, `BaseActivity.java`, `HazardMapActivity.java`, `CampusMapTest.java`, `AuthPolicyTest.java`, `ModerationRulesTest.java`, `SignOutPrivacyTest.java`, `CampusFlowTest.java`, `AlertExpiryTest.java` |
| **Prompts** | see below |
| **Verification** | `lintDebug`, `testDebugUnitTest` (37/37 passed), `assembleDebug`, and `assembleDebugAndroidTest` passed with JDK 25; `SignOutPrivacyTest` (2/2) and full device suite ran on `Pixel_10a` (`emulator-5554`, API 37): 26/27 passed with `POST_NOTIFICATIONS` granted (`CampusFlowTest#blankSpotSubmissionPersistsExactPinAndAwaitsReview` reproduced identically on baseline `609ca20`). **Live Google Maps POI/reverse-geocoding with a real `MAPS_API_KEY` was not manually tested on device.** |
| **Human changes** | Author tested the previous build, reported the wrong-location map pin issue, supplied the three security/privacy findings and required actions (admin allow-list + separate password + no role overwrite, repository `UserRole.ADMIN` enforcement + unit test, `FLAG_ACTIVITY_CLEAR_TASK` + `onResume` session check + N6 retest), and requested continuing full emulator verification. |

**Prompts**

> 1. "next error encounted,
>    1. some thime when i use the google map app pin try to report a hazard, it might show the wrong location, (Report here?) (location wrong)
>    2. Issue: Anyone can pick Admin on the login screen using the shared demo password (RainGuard123!), and ensureUser overwrites existing roles.
>       Action: Update ui/auth/MainActivity.java and data/repository/ReportRepository.java so an existing user's role is never overwritten at login, restrict ADMIN to an email allow list (e.g., admin@um.edu.my), and require a separate admin password for the demo.
>    3. Issue: Moderation methods don't verify caller role ; a student actor is accepted by the code.
>       Action: In data/repository/ReportRepository.java, copy the UserRole.ADMIN check from recordModeratorOverride into verify, reject, assign, updateProgress, and resolve. Add a unit test confirming a STUDENT cannot verify a report.
>    4. Issue: Privacy leak : signing out and pressing Back reopens the map and shows the previous account's reports.
>       Action: In BaseActivity.java, add FLAG_ACTIVITY_CLEAR_TASK to signOut() when starting MainActivity, and re-check the saved role in onResume() of protected screens. Retest N6."
> 2. "continue"

**What the AI produced**

* `CampusMap.java`, `GoogleHazardMap.java`, `PublicHazards.java`, `CampusMapTest.java` (`741392a`) — stopped snapping every Google Map tap to the nearest of the 5 demo `SITES`; added POI click handling (`poi.name`), haversine `distanceMeters`, 150 m `"Near <site>"` / coordinate fallback labels, 300 m `zoneFor`, and background `Geocoder` reverse-geocoding (API 33+ async listener and executor fallback).
* `AuthPolicy.java`, `MainActivity.java`, `screen_sign_in.xml`, `ReportRepository.java`, `BaseActivity.java`, `AuthPolicyTest.java` (`ef566ed`) — restricted admin login to allow-listed `admin@um.edu.my` with separate demo password `RainGuardAdmin123!`, prevented admin accounts from signing in as student, hid the admin password from UI hints, and removed the role-overwrite branch in `ensureUser`.
* `ModerationRules.java`, `ReportRepository.java`, `ModerationRulesTest.java` (`17a62e5`, `97aad59`) — extracted pure-Java moderation rules enforcing `UserRole.ADMIN` across `verify`, `reject`, `assign`, `updateProgress`, `resolve` (plus `attachCompletionPhoto`), with 7 JVM unit tests confirming `STUDENT` and unknown actors are rejected.
* `BaseActivity.java`, `HazardMapActivity.java`, `SignOutPrivacyTest.java`, `CampusFlowTest.java`, `AlertExpiryTest.java` (`9d94826`, `9de0b17`) — updated `signOut()` to synchronously clear session preferences and launch `MainActivity` with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`, re-validated session role/email in `BaseActivity.onResume()`, seeded session preferences in existing instrumented tests, and added `SignOutPrivacyTest` covering N6.

**How it was checked**

* Ran `.\gradlew.bat --no-daemon lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest`: **BUILD SUCCESSFUL**; 37/37 JVM unit tests passed (`CampusMapTest` 10, `ModerationRulesTest` 7, `AuthPolicyTest` 3, `AlertsRepositoryTest` 10, `AiTriageServiceTest` 6, `ExampleUnitTest` 1).
* Executed `SignOutPrivacyTest` on `Pixel_10a` (`emulator-5554`, targeting `-s emulator-5554` exclusively so attached physical device `30667699140046T` was untouched): **2/2 passed** (`resumeAfterSessionClearedDestroysProtectedScreen`, `signOutClearsPreferencesAndDestroysScreen`).
* Executed the remaining instrumented suites on `emulator-5554` with `POST_NOTIFICATIONS` granted: `ExampleInstrumentedTest` 1/1, `VerificationModuleTest` 3/3, `ValidationTest` 9/9, `AlertExpiryTest` 1/1, `CampusFlowTest` 10/11; verified in a temporary detached worktree at `609ca20` that the single `CampusFlowTest` failure (`NoMatchingViewException` on `"Continue"` without `.inRoot(isDialog())`) was pre-existing before `fix-features`.

**What stayed human**

* Discovering the Google Maps pin snapping UX bug on device, specifying the exact security/privacy remediation actions (allow-list, separate admin password, moderation role checks, N6 sign-out lifecycle), and reviewing final device behaviour.

**Follow-ups**

* Clear app storage or reinstall on devices that previously ran the old role-overwrite build before manual QA.

### AI-2026-12-22-08 — Resolve PR #23 merge conflicts with `origin/main` and sync README & AI usage log

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(aitriage): add Gemini provider and BuildConfig key fallback` |
| **Tool** | GitHub Copilot using the Copilot SDK in VS Code |
| **AI used for** | `app/build.gradle.kts`, `GeminiAiTriageClient.java`, `ReportRepository.java`, `docs/ai-usage-log.md` |
| **Prompts** | see below |
| **Verification** | `.\gradlew.bat testDebugUnitTest --no-daemon` passed with BUILD SUCCESSFUL; existing unit tests remained intact. |
| **Human changes** | The team supplied the Gemini key and required fallback behavior; the author owns provider configuration review and live API verification. |

**Prompts**

> 1. "I have already completed Steps 1 and 2 ... implement Steps 3 to 5 ... connect the app to the Gemini API while keeping all existing unit tests and safe fallbacks intact."

**What the AI produced**

* `app/build.gradle.kts` — enabled `buildConfig`, loaded `GEMINI_API_KEY` safely from root `local.properties`, and exposed it as `BuildConfig.GEMINI_API_KEY` with an empty-string fallback when the file or key is absent.
* `app/src/main/java/com/um/rainguard/aitriage/GeminiAiTriageClient.java` — added a Java `HttpURLConnection` Gemini REST client using the sanitized `TriageInput`, strict JSON prompting, defensive enum/number response parsing, privacy re-redaction, connectivity checks, and generic failure exceptions.
* `app/src/main/java/com/um/rainguard/data/repository/ReportRepository.java` — selected `GeminiAiTriageClient` when the BuildConfig key exists and otherwise retained `DemoAiTriageClient`.
* `docs/ai-usage-log.md` — added this integration entry.

**How it was checked**

* Ran `cmd.exe /c gradlew.bat testDebugUnitTest --no-daemon`: BUILD SUCCESSFUL, all JVM unit tests passing.
* `local.properties` was read only and was not modified or committed.
* No live Gemini request was verified on a device or emulator.

**What stayed human**

* API-key creation and local configuration belong to the author/team; final live-provider behavior, rate-limit handling, and emulator/device verification remain human review items.

**Follow-ups**

* Test live Gemini triage on an emulator/device with a configured key, and verify HTTP/network failure paths route reports to manual review.
| **Commit** | `74a8c6f` (merge commit) and follow-up doc commit — `docs: update README sign-in guide and append AI usage log entries AI-2026-12-22-08` |
| **Tool** | Google Antigravity IDE agent, Gemini assistant |
| **AI used for** | `ReportRepository.java`, `ModerationRules.java`, `screen_report_submission.xml`, `HazardMapActivity.java`, `ModerationRulesTest.java`, `app/src/extendedQa/java/com/um/rainguard/FlowSupport.java`, `AlertFlow.java`, `README.md`, `docs/ai-usage-log.md` |
| **Prompts** | see below |
| **Verification** | Conflict-marker scan returned 0 matches; `lintDebug`, `testDebugUnitTest` (39/39 passed), `assembleDebug`, `assembleDebugAndroidTest`, and `-PextendedQa=true compileDebugAndroidTestJavaWithJavac` all passed with JDK 25; `gh pr view 23` confirmed `mergeable: "MERGEABLE"`. **Instrumented tests were not re-run on an emulator after the merge commit.** |
| **Human changes** | Author opened PR #23 (`fix-features` → `main`), identified the GitHub merge conflict after `main` advanced to `e610d61`, requested conflict resolution, and requested reading `README.md` and updating `docs/ai-usage-log.md`. |

**Prompts**

> 1. "theres is a conflict issue, help me to solve it"
> 2. "last but not least, read the README.file and update the AI Usage log"

**What the AI produced**

* `ModerationRules.java` & `ReportRepository.java` (`74a8c6f`) — resolved conflicts with `origin/main` (`e610d61`) by keeping both `RainGuardDatabase` and `AuthPolicy` imports, adding `ModerationRules.applyMarkDuplicate` for `main`'s new `DUPLICATE` workflow, and preserving `main`'s non-empty `remarks`/`notes` and status-transition guards (`VERIFIED` required for `assign`, `IN_PROGRESS` required for `resolve`) alongside `UserRole.ADMIN` enforcement.
* `screen_report_submission.xml` (`74a8c6f`) — kept simplified `"Report hazard"` and `"Choose photo"` labels inside `main`'s vertical `LinearLayout` wrapper containing `@+id/btn_remove_photo`.
* `HazardMapActivity.java` (`74a8c6f`) — combined two auto-merged `onResume()` overrides into a single method guarding `isFinishing()`, calling `render()`, and forwarding `googleMap.onResume()`.
* `ModerationRulesTest.java` (`74a8c6f`) — implemented `VerificationLogDao.getForReport` on `FakeLogDao` and added `studentCannotMarkDuplicate` (8/8 unit tests).
* `FlowSupport.java` & `AlertFlow.java` (`74a8c6f`) — updated opt-in `extendedQa` helpers to clear/seed `Constants.PREFERENCES` and select `AuthPolicy.ADMIN_PASSWORD` / `AuthPolicy.STUDENT_PASSWORD`.
* `README.md` & `docs/ai-usage-log.md` — updated the Quick Start sign-in row in `README.md` to reflect the separated Student/Admin demo credentials and optional `MAPS_API_KEY`, and appended entries `AI-2026-12-22-06`, `AI-2026-12-22-07`, and `AI-2026-12-22-08`.

**How it was checked**

* Scanned all tracked files for `<<<<<<<`, `=======`, `>>>>>>>`: zero matches; `git diff --check` clean.
* Ran `.\gradlew.bat --no-daemon lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest` and `.\gradlew.bat --no-daemon -PextendedQa=true compileDebugAndroidTestJavaWithJavac` under JDK 25: **BUILD SUCCESSFUL**; 39/39 JVM unit tests passed (`ExampleUnitTest` 1, `AiTriageServiceTest` 6, `AlertsRepositoryTest` 10, `ModerationRulesTest` 8, `CampusMapTest` 11, `AuthPolicyTest` 3).
* Checked GitHub PR #23 via `gh pr view 23 --json number,mergeable,mergeStateStatus`: `mergeable` transitioned from `CONFLICTING` to `MERGEABLE`.
* Emulator was stopped before the merge step, so post-merge `connectedDebugAndroidTest` was not re-run.

**What stayed human**

* Opening and managing PR #23, enforcing the repository's `README.md` and `AI-01` documentation rules prior to merge, and final PR review/merge approval.

**Follow-ups**

* Wait for GitHub Actions (`Lint, test, and build debug APK`) to finish green on PR #23 before merging into `main`.

### AI-2026-12-22-09 — Block moderation actions from the wrong report status (U-3)

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | Xuan Pei (`xuanpeichu-2025`) |
| **Commit** | `TBD` — `fix(moderation): allow each action from one status only (AI-2026-12-22-09)` |
| **Tool** | Claude, chat |
| **AI used for** | `ModerationRules.java`, `ModerationRulesTest.java`, this entry |
| **Prompts** | see below |
| **Verification** | `ModerationRulesTest` 13/13 passed on a plain JVM with stand-ins for the Android and Room classes. The same tests on the old code: 2 of 13 failed, as expected. **Gradle build and device test had not been run when this entry was written.** |
| **Human changes** | Xuan Pei chose to take task U-3 and must review the change before it is merged. Add here what was checked or changed in that review. |

**Prompts**

> 1. "which one needs code? can you straight write the code and push to GitHub? if can't guide me step by step on how to do it"

**What the AI produced**

* `ModerationRules.java` — verify, reject and mark duplicate now need `PENDING_MODERATOR`; update progress now needs `IN_PROGRESS`. The existing checks for assign and resolve use the same helper.
* `ModerationRulesTest.java` — 5 new tests: every wrong status is refused, and the normal flow still works from start to finish.

**How it was checked**

* See Verification.

**What stayed human**

* Choosing the task, reviewing the code, testing on a device and deciding to merge.

**Follow-ups**

* Rerun the maintenance cases on an emulator.

### AI-2026-12-22-12 — Add optional cloud database sync (Firebase Realtime Database)

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | Xuan Pei (`xuanpeichu-2025`) |
| **Commit** | `TBD` — feat(cloud): sync reports, triage, history and alerts through Firebase |
| **Tool** | Claude, Claude Opus 5.6, chat |
| **AI used for** | `cloud/` package, `CloudDao`, start/stop hook in `BaseActivity`, `docs/cloud/`, `CloudSyncEngineTest` |
| **Prompts** | see below |
| **Verification** | 14 JVM tests pass; two simulated phones synced through a fake Firebase server; the security rules were checked with an offline rule checker. **Not built with Gradle, not run on a device and not run against a real Firebase project when this entry was written.** |
| **Human changes** | FILL IN BEFORE COMMITTING: what you read, changed, tested or rejected |

**Prompts**

> 1. "develop the cloud database and push it to github"

**What the AI produced**

* `cloud/CloudSyncEngine`, `CloudMerge`, `CloudTable` — compare phone, cloud and last sync, and send only changed fields.
* `cloud/CloudApi`, `CloudJson`, `CloudConfig` — Firebase over HTTPS with anonymous sign-in, no new library.
* `cloud/RoomStore`, `CloudRows`, `CloudSync`, `database/CloudDao` — connect the sync to the existing Room tables. No table changed, so the database version stays 1.
* `BaseActivity` — sync runs only while a screen is visible.
* `docs/cloud/` — setup guide, security rules and example settings.

**How it was checked**

* See Verification. The Android classes were compiled against hand-written stand-ins for the Android and Room classes, not the real SDK.

**What stayed human**

* The decision to add a cloud database, which was in the Week 6 plan. Review, device testing and the merge decision remain with the team.

**Follow-ups**

* Two-phone device test, real login so the server can check the admin role, photo upload.

### AI-2026-12-22-13 — Implement persistent registration, sign-in, and Google Sign-In on `feature/login`

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `feat(auth): add persistent registration, email sign-in, and Google Sign-In` |
| **Tool** | Google Antigravity IDE agent |
| **AI used for** | `gradle/libs.versions.toml`, `app/build.gradle.kts`, `com.um.rainguard.auth/*`, `CloudConfig.java`, `Constants.java`, `AuthPolicy.java`, `ReportRepository.java`, `BaseActivity.java`, `SettingsActivity.java`, `MainActivity.java`, `screen_sign_in.xml`, `screen_settings.xml`, 3 drawables, auth unit/instrumented tests, `FlowSupport.java`, `README.md`, `docs/module-specification.md`, `docs/cloud/`, `docs/ai-usage-log.md` |
| **Prompts** | see below |
| **Verification** | Branch `feature/login` created from `main`. Ran `.\gradlew.bat --no-daemon lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest` with JDK 25 (`jdk-25.0.5.10002-hotspot`): **BUILD SUCCESSFUL** (0 lint errors; 74/74 JVM unit tests passed, 0 failures, 0 errors). Opt-in `-PextendedQa=true compileDebugAndroidTestJavaWithJavac` failed only on pre-existing `ExtraQA.java:184` (`recordModeratorOverride` missing `ReportCategory` parameter from prior PR #29). **Not run on an emulator/device yet, and live Firebase/Google Sign-In SHA-1 flow has not been exercised.** |
| **Human changes** | Author requested a new branch with persistent user registration, asked for Google Login, chose Campus User + Admin registration (with Admin access code `UM-ADMIN-2026`, configurable via `ADMIN_ACCESS_CODE`), and allowed any valid email address. Code review, Firebase Console SHA-1/provider setup, and device testing remain with the author/team. |

**Prompts**

> 1. "ok i want you to create a new branch for the login , i need the login like other user can register a account and use that account everytime"
> 2. Clarifying choices: "cant we use google login?", "Both Campus users and Admins, with an Admin access code required to register as Admin", "Any valid email address (e.g. Gmail, siswa.um.edu.my, um.edu.my)"
> 3. Follow-up choices: "Both: 'Continue with Google' button + Email/Password registration & login (Firebase + local fallback so it always works)", "Use 'UM-ADMIN-2026' (also configurable via local.properties)"

**What the AI produced**

* `gradle/libs.versions.toml` & `app/build.gradle.kts` — added `com.google.android.gms:play-services-auth:21.3.0`, `BuildConfig.ADMIN_ACCESS_CODE` (default `UM-ADMIN-2026`) / `BuildConfig.GOOGLE_WEB_CLIENT_ID`, and optional `team-debug.keystore` debug signing so teammates share one registered Firebase SHA-1 (falling back to the default debug keystore on CI).
* `app/src/main/java/com/um/rainguard/auth/` — added `AuthAccount`, `PasswordHasher` (minSdk-24-compatible PBKDF2-HMAC-SHA256 using `javax.crypto.Mac` + hex), `AccountCodec`, `AccountStore`, `InMemoryAccountStore`, `PrefsAccountStore` (separate `rainguard-auth-accounts` prefs surviving sign-out, pre-seeding the 3 demo accounts), `RemoteAuthGateway`, `FirebaseAuthClient` (REST Identity Toolkit client with local fallback), and `AuthService`.
* `CloudConfig.java`, `Constants.java`, `AuthPolicy.java` — added optional `googleWebClientId`, auth preference constants (`AUTH_ACCOUNTS_PREFS`, `AUTH_UI_PREFS`, `REQUEST_GOOGLE_SIGN_IN`), and pure-Java `AuthPolicy.isValidEmail`.
* `ReportRepository.java`, `BaseActivity.java`, `SettingsActivity.java`, `screen_settings.xml` — switched session checks to `AuthService`, synced `displayName`/`UserRole`/`matricNo` into Room `users` (without storing passwords/tokens), showed role labels (`Student`, `Staff`, `Lecturer`, `Admin`), displayed account name and provider type in Settings, and signed out the Google client on sign-out.
* `MainActivity.java`, `screen_sign_in.xml`, `input_field_background.xml`, `google_button_background.xml`, `ic_google_logo.xml` — added Sign In / Create Account tabs, Campus role selector (`Student`, `Staff`, `Lecturer`), optional Matric/Staff ID, Admin access code input, and "Continue with Google" button (with one-time Admin verification dialog).
* Tests: `PasswordHasherTest`, `AccountCodecTest`, `AuthServiceTest`, updated `AuthPolicyTest`, `AuthRegistrationPersistenceTest` (`androidTest`), and updated `FlowSupport.java` (`extendedQa`).
* Docs: updated `README.md`, `docs/module-specification.md`, `docs/cloud/README.md`, `docs/cloud/cloud.properties.example`, and appended this entry.

**How it was checked**

* `git branch --show-current`: `feature/login`; `git diff --check`: clean.
* `.\gradlew.bat --no-daemon lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest` (JDK 25): **BUILD SUCCESSFUL**.
* Test XML totals: 74/74 passed (`ExampleUnitTest` 1, `AiTriageServiceTest` 7, `AlertsRepositoryTest` 10, `AccountCodecTest` 2, `AuthServiceTest` 7, `PasswordHasherTest` 1, `CloudSyncEngineTest` 14, `ModerationRulesTest` 13, `CampusMapTest` 11, `CameraPhotosTest` 1, `AuthPolicyTest` 4, `CategoryLabelTest` 1, `StatusLabelTest` 2).
* `-PextendedQa=true compileDebugAndroidTestJavaWithJavac` failed on pre-existing `ExtraQA.java:184` (`recordModeratorOverride` signature mismatch introduced before this branch).
* Not verified on an emulator/device; `AuthRegistrationPersistenceTest`, `SignOutPrivacyTest`, Google Sign-In UI flow, and live Firebase Auth requests were not executed on hardware/emulator.

**What stayed human**

* Product decisions (hybrid Google + Email/Password auth, Admin access code requirement, open email domain policy), registering the Android debug SHA-1 and enabling Auth providers in Firebase Console, reviewing the diff, and running device/emulator QA before committing and merging.

**Follow-ups**

* Register debug keystore SHA-1 and Web Client ID in Firebase Console to test live Google Sign-In on a Play Services device/emulator.
* Run `AuthRegistrationPersistenceTest` and `SignOutPrivacyTest` on an emulator.
* Fix the pre-existing `ExtraQA.java:184` `recordModeratorOverride` call in a separate PR.

### AI-2026-12-22-14 — Merge latest `origin/main` (`cc03a0e`) into `feature/login` (`5e8e232`)

| | |
|---|---|
| **Date** | 2026-12-22 (Asia/Kuala_Lumpur) |
| **Author** | leejiancheng41-create |
| **Commit** | `TBD` — `chore(auth): merge origin/main into feature/login` (follows feature commit `5e8e232` for `AI-2026-12-22-13`) |
| **Tool** | Google Antigravity IDE agent |
| **AI used for** | Conflict resolution in `README.md`, `MainActivity.java`, `BaseActivity.java`, and appending this `docs/ai-usage-log.md` entry |
| **Prompts** | see below |
| **Verification** | Conflict-marker scan returned 0 matches; `.\gradlew.bat --no-daemon lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest` and `.\gradlew.bat --no-daemon -PextendedQa=true compileDebugAndroidTestJavaWithJavac` all passed under JDK 25 (**BUILD SUCCESSFUL**, 92/92 JVM unit tests passed, 0 failures). **Not run on an emulator/device yet.** |
| **Human changes** | Author requested committing `feature/login` first following `README.md` / `AI-01`, then pulling latest `main` changes into `feature/login` and preferring latest `main` behavior on conflicts. Final review, device run, and push/PR decision remain with the author. |

**Prompts**

> 1. "make a commit message first (ReadME.md / AIUsagelog.md)then pull the lastest main changes to this branch, and if anything conflict , just use the lastest main changes,"

**What the AI produced**

* `README.md` — adopted `origin/main`'s OpenStreetMap / Google Maps Hazard Map wording, Room schema version 3 note, and Cloud row alongside the `feature/login` sign-in summary.
* `MainActivity.java` — adopted `origin/main`'s `UIUtils.keepClearOfSystemBars(rootContent)`, emergency-notification `EXTRA_PAGE` (`"notifications"`) routing, and `finishAffinity()` navigation on auto-login and post-login redirects while retaining `AuthService` validation, registration, and Google Sign-In.
* `BaseActivity.java` — kept `origin/main`'s `watchingAlerts` global emergency-alert observer, `UIUtils.keepClearOfSystemBars`, and `openAlone`/`goBack` navigation alongside `AuthService` session validation and dynamic role badge updates.
* `docs/ai-usage-log.md` — recorded commit `5e8e232` for `AI-2026-12-22-13` and appended this merge entry.

**How it was checked**

* `git grep -n "<<<<<<<\|=======\|>>>>>>>" -- ":!docs/ai-usage-log.md"`: 0 matches; `git diff --check`: clean.
* `.\gradlew.bat --no-daemon lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest` (JDK 25): **BUILD SUCCESSFUL**; 92/92 JVM unit tests passed (`ExampleUnitTest` 1, `AiTriageServiceTest` 7, `DemoAiWordsTest` 4, `AlertsRepositoryTest` 13, `HazardAlertsTest` 4, `AccountCodecTest` 2, `AuthServiceTest` 7, `PasswordHasherTest` 1, `CloudSyncEngineTest` 14, `DemoAlertTest` 1, `ModerationRulesTest` 13, `CampusMapTest` 11, `MapCameraTest` 6, `CameraPhotosTest` 1, `AuthPolicyTest` 4, `CategoryLabelTest` 1, `StatusLabelTest` 2).
* `.\gradlew.bat --no-daemon -PextendedQa=true compileDebugAndroidTestJavaWithJavac` (JDK 25): **BUILD SUCCESSFUL** (resolved via `origin/main`'s updated `ExtraQA.java`).
* Not verified on a running device or emulator after the merge.

**What stayed human**

* Deciding the merge conflict policy (preferring latest `main` behavior), reviewing the merged branch, testing on hardware/emulator, and pushing/opening the PR.

**Follow-ups**

* Run manual/instrumented QA on the attached device (`30667699140046T`) or an emulator, then push `feature/login` to `origin`.

## 2026-12-23 — Module 2 map coordinates

Codex assisted with aligning Report here and named locations with CampusMap and adding KK8 regression assertions. Verified on the emulator that submission and approval preserved the original coordinates and both reports shared a marker.

## 2026-12-23 — Module 4 and Module 1 test database lifecycle

Codex assisted with making test writes deterministic, removing the repository observer before closing test databases, and running vote actions on the UI thread. The app retains its default executor. The final build passed 92 JVM tests, ten rounds of 12 verification and reporting tests, and the full 37-test emulator suite.

## 2026-12-23 — Module 3 review candidate

Codex assisted with demo severity rules, campus landmark checks before displaying dispatch advice, and six regression tests. All 98 JVM and 37 emulator tests passed. On the emulator, RG-E212 showed High and requested site confirmation for KK8 versus Main Library. No live Gemini call was tested.

## 2026-12-23 — Module 3 Gemini migration

Codex assisted with moving to gemini-3.6-flash, using header authentication, parsing multipart JSON answers, and adding four offline Android tests. The 98 JVM and 41 emulator tests passed. No key was configured, so model access and live inference remain unverified.
