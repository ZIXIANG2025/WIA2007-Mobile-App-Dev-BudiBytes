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

### AI-2026-12-21-01 — Implement MS-01 Module 3 AI-assisted report triage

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

### AI-2026-12-21-02 — Polish Module 3 report details visibility and contrast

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

### AI-2026-12-21-03 — Sync effective report severity after moderator override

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

### AI-2026-12-21-04 — Implement local rule-based DemoAiTriageClient with offline fallback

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
