# UM RainGuard — Database Layer (Room) and PR #4 Review

| | |
|---|---|
| **Document ID** | DB-01 — Data layer reference and pull-request review |
| **Project** | WIA2007 Mobile App Dev — BudiBytes (`UM RainGuard`) |
| **Reviewed** | PR [#4](https://github.com/leejiancheng41-create/WIA2007-Mobile-App-Dev-BudiBytes/pull/4) `feature/changes` @ `bcc40ed` → `main` @ `da950c8` · 26 files, +762 / −1 · mergeable, 1 commit, no review comments |
| **Scope** | The 23 new files in `app/src/main/java/com/um/rainguard/database/`, the four dependency lines in `app/build.gradle.kts`, plus `README.md` and `gradle/gradle-daemon-jvm.properties` — and the existing `com.um.rainguard.data` package it overlaps with (§5) |
| **Method** | Every file read. `:app:compileDebugJavaWithJavac` executed (**BUILD SUCCESSFUL**) and Room's generated `_Impl` classes inspected, so the DDL, the enum mapping and the index list below are copied from code Room produced, not from the annotations alone. The `INSERT OR REPLACE` hazard in DB-F-01 was reproduced against the same schema with SQLite. |
| **Out of scope** | Feature modules 1–5 (not written yet), the AI provider, push notifications, authentication, visual QA |
| **Companion document** | [Module specification](module-specification.md) (MS-01) |

> **Verdict.** The five tables, their names and every enum match MS-01 almost statement for statement;
> the privacy split (`HazardPublic` vs `Report`) is implemented properly, not just described.
> What does **not** match is the contract around the schema: the spec asks for Kotlin + `Flow` +
> `Result` and a Repository/ViewModel per module, and this is Java + `LiveData` + `void` with no
> Repository at all. Two defects are worth blocking on: `ReportDao.upsert()` destroys the audit
> trail (DB-F-01), and nothing in the app reads this database yet (DB-F-03).

---

## 1. What PR #4 actually adds

| Part | Files | What it is |
|---|---|---|
| Entities | 5 | `User`, `Report`, `AiTriage`, `VerificationLog`, `Alert` — one `@Entity` each, one table each |
| DAOs | 5 | `UserDao`, `ReportDao`, `AiTriageDao`, `VerificationLogDao`, `AlertDao` |
| Database | 1 | `RainGuardDatabase` — the abstract `RoomDatabase` + singleton + write executor |
| Enums | 6 | `ReportStatus`, `ReportCategory`, `Severity`, `AlertLevel`, `AiStatus`, `TaskStatus` |
| Lookup constants | 2 | `CampusZones`, `MaintenanceTeams` (fixed string lists) |
| Projection | 1 | `HazardPublic` — the public, reporter-free view of a report |
| Support | 3 | `UserRole`, `ReviewAction`, `AlertSource` |
| Build | 1 | Room 2.6.1 + Lifecycle 2.6.2 added to `app/build.gradle.kts` |
| Unrelated | 2 | `README.md` (adds a docs link), `gradle/gradle-daemon-jvm.properties` (generated, see DB-F-11) |

The PR is a **data layer only**. It drops the schema in place and wires nothing to it. Judged against
the owner table in MS-01 — where `database` belongs to Xuan Pei and the five feature packages are
still `TBD` — that scope is correct and deliberate.

It is also not the app's *first* data layer. `com.um.rainguard.data` has been feeding every screen
since the frontend work, and the two packages overlap almost completely — see §5.

## 2. Tech stack for the database

Data lives in **SQLite on the phone**, behind **Room**. Since 22 December 2026 the app can also copy
reports, AI results, history and alerts to **Firebase Realtime Database**, so that phones share them.
That is off until it is set up: see [cloud/README.md](cloud/README.md).

| Layer | Technology | Version | Notes |
|---|---|---|---|
| Storage engine | SQLite — Android's embedded engine | platform (`minSdk 24`) | One file: `rainguard.db` in the app's private storage (`/data/data/com.example.budibytes/databases/`). No credentials, no network, no port. |
| Mapping layer | **Room** | 2.6.1 | `androidx.room:room-runtime` + `room-compiler` (`app/build.gradle.kts:45-46`) |
| Code generation | `annotationProcessor` | javac | The project is Java (`sourceCompatibility 11`), so **kapt/KSP are not used**. Room generates `ReportDao_Impl` etc. at compile time and fails the build if a query does not match the schema. |
| Observable queries | AndroidX `LiveData` | 2.6.2 | DAO methods returning `LiveData` re-emit when the table changes — that is how MS-01's "appears on the map without restarting the app" is meant to work. |
| UI state | AndroidX `ViewModel` | 2.6.2 | Declared as a dependency; **no ViewModel class exists yet**. |
| Threading | `ExecutorService` (4 threads) | JDK | `RainGuardDatabase.databaseExecutor`; writes must go through it because Room forbids main-thread I/O. |
| Build | AGP 9.4.1 · Gradle 9.6.0 · compileSdk 37 · Java 11 | | |
| Backend | **none** | — | Matches MS-01's assumption "Room only now"; `String` UUID keys + epoch-millisecond times are what would make a later cloud sync a mapping exercise rather than a schema change. |

### 2.1 How a query flows

```
Activity  ──►  (future) Repository  ──►  ReportDao  ──►  Room-generated ReportDao_Impl
                                                              │
                                            SQLite (rainguard.db on the device)
                                                              │
              LiveData<List<Report>>  ◄───────────────────────┘   re-emitted on write
```

Today the middle box is missing, and the `Activity` talks to `data.repository.ReportRepository`
instead — see DB-F-03.

### 2.2 Why there are no `@TypeConverters`

Nine enum types (14 columns) are held in the schema, and Room stores each as its **`name()` text**
without a converter — built-in behaviour since Room 2.3. Room generated the conversion itself; from
`ReportDao_Impl`:

```java
statement.bindString(3, __ReportCategory_enumToString(entity.category));
statement.bindString(4, __Severity_enumToString(entity.severity));
statement.bindString(13, __ReportStatus_enumToString(entity.status));
```

So `status` in the database file is the literal string `'PENDING_MODERATOR'`, and a hand-written
`SELECT ... WHERE status = 'VERIFIED'` works. The comment in `RainGuardDatabase.java:23` is correct.

This is also why MS-01's "never type these as free strings" rule is enforceable: an invalid status
cannot be inserted through the DAO, and would be an unknown enum name on read.

### 2.3 What the storage layer looks like

Copied from `RainGuardDatabase_Impl.createAllTables()` (reformatted for width; column order, types
and keys are as generated):

| Table | Primary key | Foreign keys | Indices |
|---|---|---|---|
| `users` | `userId` TEXT | — | unique `email` |
| `reports` | `reportId` TEXT | — | `reporterId`, `status`, `zone` |
| `ai_triage` | `triageId` TEXT | `reportId` → `reports.reportId` **ON DELETE CASCADE** | unique `reportId` |
| `verification_logs` | `logId` TEXT | `reportId` → `reports.reportId` **ON DELETE CASCADE** | `reportId`, `actorId` |
| `alerts` | `alertId` TEXT | — | `isActive`, `level` |

Column types in use: `TEXT` for ids, enum names, place names, uris and the comma/line separated
lists; `INTEGER` for epoch milliseconds, counters and booleans (`isActive` is `INTEGER` 0/1);
`REAL` for `latitude`, `longitude` and `confidence`. **No `BLOB`** — photos are stored as a `Uri`
string, never as bytes, which is the right call for a local demo database.

Three columns are deliberately denormalised CSV/line-separated strings rather than child tables:
`User.subscribedZones` (`"KK8,Faculty buildings"`), `AiTriage.possibleDuplicateIds`, and
`Alert.affectedAreas` / `precautions`. That is a real trade-off: it keeps the schema to five tables,
but it cannot be indexed or joined, and every reader must call `.split(",")`. Acceptable at this
scale; recorded here so it is a decision rather than an accident.

## 3. Table-by-table conformance with MS-01

| MS-01 requirement | Code | Match |
|---|---|---|
| Five tables named `users`, `reports`, `ai_triage`, `verification_logs`, `alerts` | Exactly those `tableName` values | ✅ |
| `users` holds email, role, display name, alert preferences, subscribed zones | `users` + `notifyHeavyRain` / `notifyFlashFlood` / `weeklySummary` / `subscribedZones` | ✅ |
| `reports` holds the hazard report, location, status, votes, maintenance fields | `reports` + lat/long **and** `pinX`/`pinY`, `stillThereCount`/`clearedCount`, `assignedTeam`… `resolvedAt` | ✅ |
| `ai_triage` holds summary, suggested severity, safety advice, failure status, override | `ai_triage` + `modelName`, `latencyMs`, `confidence`, `errorMessage` | ✅ |
| `verification_logs` = one row per admin action, doubles as the timeline | `verification_logs` with `fromStatus`/`toStatus`/`team` | ✅ |
| `alerts` holds title, message, level, affected zones, precautions | `alerts` + `source`, `relatedReportId`, `expiresAt`, `isActive` | ✅ |
| Six report statuses, exact names | `ReportStatus` — identical, plus `PUBLIC_STATUSES` helper | ✅ |
| Alert levels `INFO`/`ADVISORY`/`SEVERE`/`EMERGENCY` | `AlertLevel` — identical | ✅ |
| `ReviewAction` values `VERIFY`/`REJECT`/`ASSIGN`/`UPDATE_PROGRESS`/`RESOLVE`/`OVERRIDE_AI` | `ReviewAction` — identical | ✅ |
| AI failure recorded as `FAILED` or `TIMEOUT` | `AiStatus.{SUCCESS, FAILED, TIMEOUT}` | ✅ |
| Task states `ASSIGNED`, `INSPECTION_IN_PROGRESS`, `REPAIR_IN_PROGRESS`, `COMPLETED` | `TaskStatus` + `AWAITING_ASSIGNMENT` | ✅ |
| Three maintenance teams, exact names | `MaintenanceTeams.ALL` — identical | ✅ |
| Zones "KK1 to KK12, Faculty buildings, Central campus" | `CampusZones.ALL` — exactly 14 entries | ✅ |
| Categories = drain categories + flooded road, fallen tree, blocked road, other | `ReportCategory` — 8 values incl. `FLOODED_ROAD`, `FALLEN_TREE`, `BLOCKED_ROAD` | ✅ |
| IDs are UUID strings | `UUID.randomUUID().toString()` in every entity | ✅ |
| Times are epoch milliseconds | `long createdAt = System.currentTimeMillis()`, `Long resolvedAt/expiresAt/…` | ✅ |
| `reporterId` private; public uses `HazardPublic` with no reporter fields | `HazardPublic` + `ReportDao.PUBLIC_COLUMNS` + `Report.toPublic()` — no `reporterId`, no email | ✅ |
| "Each module package contains a Repository, a ViewModel and its screens" | No Repository, no ViewModel, no module packages | ❌ |
| Function outputs typed `LiveData<List<…>>` / `Result<…>` | `LiveData` and repository methods; `Result<T>` is still absent | ❌ |
| Open decision: programming language | Java 11, as settled in MS-01 | ✅ |

**18 of the 20 statements above are satisfied exactly** — all five tables, every enum, both constant
lists, the UUID/epoch convention and the public/private split. The two remaining gaps are the
module-specific Repository/ViewModel structure and the missing `Result<T>` wrapper.

## 4. Are the 31 module functions serviceable?

MS-01 lists 31 functions across the five modules. They are *repository*-level contracts, so a DAO is
never a complete answer — but it shows how much of each contract the data layer can already support.

| | Supported by a DAO today | Partial | No query exists | Not a database concern |
|---|---|---|---|---|
| Module 1 — Hazard Reporting | 6 | 0 | 0 | 1 |
| Module 2 — Campus Hazard Map | 1 | 1 | 2 | 0 |
| Module 3 — AI Triage | 4 | 0 | 0 | 0 |
| Module 4 — Verification | 2 | 6 | 1 | 0 |
| Module 5 — Alerts | 5 | 1 | 1 | 0 |
| **Total (31)** | **18** | **8** | **4** | **1** |

| Module | Function | Data layer status |
|---|---|---|
| 1 | `createReport` | `ReportRepository.createReport` validates session + ≥ 10-char description, returns `Result<String>`, inserts `PENDING_AI` via `ReportDao.upsert`, and triggers Module 3 `triageReport` |
| 1 | `uploadPhoto` | Not a DB concern; `ReportRepository.uploadPhoto` validates image MIME, ≤ 2 MB stream size, and decoded bitmap bounds (`photoUri` column stores the URI) |
| 1 | `findSimilarReport` | `ReportRepository.findSimilarReport` matches open reports (`!= RESOLVED` and `!= REJECTED`) with the same place and category |
| 1 | `confirmStillThere` / `markCleared` | `ReportRepository.confirmStillThere` / `markCleared` enforce campus-user-only voting and duplicate-vote prevention over atomic `ReportDao.addStillThere` / `addCleared` |
| 1 | `getMyReports` | `ReportRepository.getMyReports` → `ReportDao.observeByReporter(userId)` (newest first) |
| 1 | `getReportDetails` | `ReportRepository.getReportDetails` enforces owner-or-admin access (`"not allowed"` otherwise) over `ReportDao.getById`, `VerificationLogDao.getForReport`, and sanitized `AiTriageDao.getByReportId` |
| 2 | `getMapHazards` | Query exists, but it takes **no** zone/category/severity arguments |
| 2 | `getHazardDetails` | `observePublicHazard` / `getPublicHazard` (public statuses only) |
| 2 | `startReportAtLocation` | **Missing** — nothing derives a zone from lat/long |
| 2 | `getHazardCounts` | **Missing** — no count-by-severity query |
| 3 | `triageReport` | `ReportRepository.createReport` inserts `PENDING_AI`, calls `AiTriageService` (10-second bound), then transactionally saves one `AiTriage` and advances to `PENDING_MODERATOR` |
| 3 | `getAiSuggestion` | `AiTriageDao.observeByReportId` through `ReportRepository.getAiSuggestion`; campus users receive status and safety advice only, admins receive all fields |
| 3 | `findDuplicates` | `ReportDao.findPotentialDuplicates` matches category and place/zone using enum parameters; report IDs are stored in `possibleDuplicateIds` |
| 3 | `recordModeratorOverride` | `ReportRepository.recordModeratorOverride` checks the Room user role and transactionally updates `ai_triage`, `reports.severity` (effective severity), and `verification_logs` (`OVERRIDE_AI`); typed `ReportDao.updateSeverity` persists the enum and updated time |
| 4 | `getReviewQueue` | `observeReviewQueue` (oldest first, `PENDING_MODERATOR`) |
| 4 | `getAllReports` | `observeAll` — no status/category/severity/date/search filtering |
| 4 | `verifyReport` … `resolveReport` | `updateStatus` / `update` + `VerificationLogDao.insert`, never in one transaction |
| 4 | `getActivity` | `observeRecent(limit)` |
| 4 | `getAnalytics` | **Missing** — no status counts, no completed-vs-total, no hotspot query |
| 5 | `getActiveAlerts` | `observeActiveUnexpired(nowMillis)` / `getActiveUnexpired(nowMillis)` — excludes expired rows at query level; per-user zone filtering lives in `AlertsRepository` |
| 5 | `getAlertDetails` / `createAlert` / `deactivateAlert` | `getById` / `upsert` / `deactivate` |
| 5 | `getPreferences` / `savePreferences` | `UserDao.getById` / `upsert` |
| 5 | `getRiskOverview` | Served by `AlertsRepository.getRiskOverview()` with sample campus outlook and hotspot data (MS-01: MetMalaysia feed is a later step) |

## 5. The `data/` package — does it overlap with the database?

**Yes, and completely.** `com.um.rainguard.data` is not a helper package sitting beside the database;
it is an earlier, fully working implementation of the same responsibility. It is what the app
actually uses today.

| File | Lines | What it is |
|---|---|---|
| `data/model/ReportItem.java` | 57 | The report record — 21 public fields, 18 of them `String` |
| `data/model/HistoryEntry.java` | 12 | One row of the report timeline (a date and a line of text) |
| `data/repository/ReportRepository.java` | 232 | Static singleton: an in-memory `List<ReportItem>`, persisted as one JSON string, seeded with five demo reports |

`ReportRepository` already provides the operations a `hazardreporting` repository is asked for in
MS-01: list all, find by id, add, filter by status/category/risk/date/search text, and count by
status/risk/task status. So this is not a partial overlap or a layering mistake — the same job is
implemented twice, in two incompatible ways.

### 5.1 What each side owns

| Concern | `data/` — in use today | `database/` — PR #4 |
|---|---|---|
| Report record | `ReportItem`, 21 public fields | `Report`, 23 columns |
| Value types | everything a `String`: `"High"`, `"In progress"`, `"2026-10-24"`, `"2h ago"` | typed enums; epoch `long` |
| Identity | display ids `"RG-1042"`, numbered by scanning the list in `ReportSubmissionActivity` | UUID `reportId` |
| Who reported it | `owner`, the reporter's **email address**, on the object every screen receives | `reporterId` UUID, never in `HazardPublic` |
| Timeline | `ReportItem.history` inside the report JSON | `verification_logs` table + `ReviewAction` |
| Vote counters | `votes` / `cleared` ints incremented in the Activity | `stillThereCount` / `clearedCount`, atomic `+ 1` SQL |
| AI suggestion | one `summary` string | `ai_triage` table |
| Persistence | `SharedPreferences`, file `rainguard-demo-data`, key `reports` — the whole list is re-serialised on every change | SQLite file `rainguard.db` through Room |
| Change notification | none; screens re-read the list and rebuild their views by hand | `LiveData` |
| Constraints | none — any string is accepted | primary keys, foreign keys, indices, enums |
| Coverage | reports only | reports, users, ai_triage, verification_logs, alerts |

Three related things also live outside the database, in the same preferences file that MS-01 assigns
to `users`:

* the notification preferences, keyed per account as `settings.<email>.heavyRain` and friends
  (`BaseActivity` line 291);
* the subscribed zones, as one `|`-separated string;
* a second hard-coded copy of the 14 zone names (`BaseActivity` lines 296-299) which is exactly
  `CampusZones.ALL` — two sources for a list that must not drift.

### 5.2 Field mapping, if the screens are migrated

| `ReportItem` | `database` | Note |
|---|---|---|
| `id` (`"RG-1042"`) | `reportId` (UUID) | The human-readable id has no column; keep the "RG-" formatter or add a `displayId` |
| `place` | `locationName` (+ `zone`) | `zone` is a required field the old model never had |
| `category` (`"Clogged"`) | `category` (`ReportCategory`) | free string → enum |
| `type` (`"Clogged drain · leaves"`) | — | no equivalent; it is a free-text subtype |
| `status` (`"Submitted"`) | `status` (`ReportStatus`) | UI wording → enum name |
| `risk` (`"High"`) | `severity` (`Severity`) | renamed |
| `time` (`"2h ago"`) | — | derived from `createdAt` |
| `createdAt` (`"2026-10-24"`) | `createdAt` (epoch ms) | formatted date → millis |
| `description` | `description` | |
| `owner` (email) | `reporterId` (UUID) | the email is replaced by an id; this is the privacy fix |
| `votes` | `stillThereCount` | renamed |
| `cleared` | `clearedCount` | renamed |
| `team` | `assignedTeam` | renamed |
| `instructions` | `instructions` | |
| `taskStatus` (`"Inspection in Progress"`) | `taskStatus` (`TaskStatus`) | UI wording → enum name |
| `summary` | `ai_triage.summary` | moves to another table |
| `resolution` | `resolutionNotes` | renamed |
| `resolvedAt` (`"2026-10-23 11:30"`) | `resolvedAt` (epoch ms) | formatted stamp → millis |
| `photoUri` | `photoUri` | |
| `completionPhotoUri` | `completionPhotoUri` | |
| `history` (`HistoryEntry` list) | `verification_logs` rows | embedded list → table |

`latitude`, `longitude`, `pinX`/`pinY`, `reporterId` and every alert, user and AI column have no
counterpart in `data/` at all.

### 5.3 Consequences

* **MS-01's shared rules are already broken by the code that ships.** Statuses are free strings, ids
  are not UUIDs, and the reporter's email travels with the model every screen receives. Nothing
  enforces the enums.
* **The app's real source of truth is a JSON blob.** `BaseActivity` builds `ReportRepository` for 12
  of the 13 Activities and 10 of them call it directly; nothing calls
  `RainGuardDatabase.getInstance()`. Until the screens move, the Room schema is unused code.
* **Two models cannot both survive.** Retiring `ReportItem` and `ReportRepository` and routing each
  screen through a module repository over `ReportDao` is the work that makes PR #4 real; extending
  `data/` would only deepen the split.
* **The email is not displayed anywhere** — `owner` is used for ownership filtering in
  `NotificationsActivity` and `ReportRepository.visibleReports`, and no layout binds it. So this is
  not a visible leak today, but it is one field away from being one, and the privacy rules cannot be
  enforced while the public model carries it.

## 6. Findings

Severity follows UI-01: **P0** build blocker · **P1** must fix · **P2** should fix · **P3** polish.
No P0 was found — the PR compiles and Room's query verification passes.

| ID | Sev. | Finding | Where |
|---|---|---|---|
| DB-F-01 | **P1** | **Fixed.** `upsert()` is now `@Upsert`, which updates the existing row instead of replacing it, so the cascade never fires. Originally `INSERT OR REPLACE`: re-saving a report destroyed its `ai_triage` row and its whole `verification_logs` timeline (reproduced `(1, 1)` → `(1, 0)`). | `ReportDao.java` |
| DB-F-02 | **P1** | **Fixed.** Every multi-table write in `ReportRepository` now runs inside `database.runInTransaction(...)`, so the status change and its `verification_logs` row commit together. | `ReportRepository` |
| DB-F-03 | **P1** | **Fixed.** Every data-driven screen reads Room through `ReportRepository`; `ReportItem`, `HistoryEntry` and the JSON repository are deleted. §5 records what the old layer looked like. | `ui/**`, `data/**` |
| DB-F-04 | **P2** | The picture-map coordinates are stored but cannot be read publicly: `HazardPublic` and `PUBLIC_COLUMNS` omit `pinX`/`pinY`, and `Report.toPublic()` does not copy them. MS-01 Module 2 says "the database stores both, so either works" — today only the lat/long route works. | `HazardPublic.java`, `ReportDao.java:16` |
| DB-F-05 | **P2** | Module 2's filters and counts have no query (`getMapHazards`, `getHazardCounts`). | `ReportDao` |
| DB-F-06 | **P2** | **Fixed.** `AlertDao.observeActiveUnexpired(nowMillis)` excludes expired alerts at query level, and `AlertsRepository` filters by `subscribedZones` and user alert preferences. | `AlertDao.java`, `AlertsRepository.java` |
| DB-F-07 | **P2** | **Partly fixed.** `Result<T>` (`data/model/Result.java`) and Module 5's `AlertsRepository` + `AlertsViewModel` are now implemented; Modules 1–4 still need their own repositories and ViewModels. | `data/model`, `alerts/`, `data/repository` |
| DB-F-08 | **P2** | `exportSchema = false` + `fallbackToDestructiveMigration()`: no schema history to diff or test, and any `version` bump silently wipes every row. Fine for a demo, must not ship. *Partly fixed: versions 1 to 3 now have migrations that keep the data.* | `RainGuardDatabase.java:30,53` |
| DB-F-09 | **P3** | Module 4 analytics and each module's Repository remain unimplemented (expected — module owners are `TBD`). | — |
| DB-F-10 | **P3** | `reports.reporterId`, `verification_logs.actorId` and `alerts.createdBy` are not foreign keys, so referential integrity is entirely the repositories' job. Reasonable for privacy and for a future cloud sync; it should be written down. | entities |
| DB-F-11 | **P3** | `gradle/gradle-daemon-jvm.properties` pins the Gradle daemon to **JDK 25** via hard-coded foojay URLs. It is machine-generated (`#This file is generated by updateDaemonJvm`) and unrelated to the database; committing it makes every teammate and CI job download that JDK. | `gradle/` |
| DB-F-12 | **P3** | The four new dependencies are literal strings while every other dependency uses the version catalog (`libs.versions.toml`). `app/build.gradle.kts` still has no trailing newline. | `app/build.gradle.kts:45-48` |
| DB-F-13 | **P3** | `docs/` was not updated by the PR: the index listed only UI-01 and LC-01 and there was no data-layer page. *(Addressed by this documentation update: MS-01 and DB-01 added, index updated.)* | `docs/README.md` |
| DB-F-14 | **P3** | **Fixed.** `README.md` read "Documentation To for building this APP"; it is now a development guide that points at this document set and at the AI-01 rule. | `README.md` |

### 6.1 How to fix DB-F-01 and DB-F-02

```java
// DB-F-01 — Room 2.5+ has a real upsert: it inserts, and on a primary-key conflict updates that
// row in place. No DELETE, therefore no cascade on ai_triage or verification_logs.
@Upsert
void upsert(Report report);

// DB-F-02 — an action spans two DAOs, so the transaction belongs where both are reachable.
// The repository is the natural place; the outcome is one atomic commit.
db.runInTransaction(() -> {
    reportDao.updateStatus(reportId, ReportStatus.VERIFIED, now);
    verificationLogDao.insert(log);
});
```

The entity always carries a `reportId` (generated in the field initialiser), so `@Upsert` takes the
insert path for new reports and the update path for existing ones. Room 2.6.1 is already on the
classpath; `@Upsert` needs 2.5.0 or newer.

## 7. How to verify this review

```bash
# 1. It compiles, and Room generates 6 classes (5 DAOs + the database)
JAVA_HOME=<jdk-25> ./gradlew :app:compileDebugJavaWithJavac
ls app/build/generated/ap_generated_sources/debug/out/com/um/rainguard/database/

# 2. The generated DDL, including the ON DELETE CASCADE clauses
grep -n "REFERENCES" app/build/generated/ap_generated_sources/debug/out/com/um/rainguard/database/RainGuardDatabase_Impl.java

# 3. The enum mapping (no TypeConverters on the classpath)
grep -n "enumToString" app/build/generated/ap_generated_sources/debug/out/com/um/rainguard/database/ReportDao_Impl.java

# 4. DB-F-01, against the same schema
sqlite3 :memory: "PRAGMA foreign_keys=ON;
  CREATE TABLE reports(reportId TEXT PRIMARY KEY, status TEXT NOT NULL);
  CREATE TABLE verification_logs(logId TEXT PRIMARY KEY, reportId TEXT NOT NULL,
    FOREIGN KEY(reportId) REFERENCES reports(reportId) ON DELETE CASCADE);
  INSERT INTO reports VALUES('R1','PENDING_AI');
  INSERT INTO verification_logs VALUES('L1','R1');
  INSERT OR REPLACE INTO reports VALUES('R1','PENDING_MODERATOR');
  SELECT COUNT(*) FROM verification_logs;"   -- prints 0
```

On this machine the build needs `JAVA_HOME` set to a real JDK: the inherited value pointed at a
`jdk-21.0.5.11` directory that does not exist, while `gradle-daemon-jvm.properties` wants JDK 25.

## 8. Open questions for the team

1. **The login is still a demo.** `MainActivity` accepts any syntactically valid email, takes the
   role from a selection, and passes the identity to the next screen as an Intent extra
   (`Constants.EXTRA_EMAIL`). There is no password, token or server check, and the preference file is
   literally named `rainguard-demo-session`. MS-01 now records **real login** as decided, so this
   screen needs an authentication provider before Module 4's "only an admin may…" rules mean anything.
2. **Who owns the migration from `ReportRepository` to Room** (§5)? Until that happens the app has two
   sources of truth, and the seeded demo data in `ReportRepository` is the only data any screen shows.
   Retiring `ReportItem` is the single change that turns PR #4 from unused code into the data layer.
3. **Picture map or real map?** If the picture map stays in scope, `pinX`/`pinY` must be added to
   `HazardPublic` and to `PUBLIC_COLUMNS`; it is a two-line change now and a schema audit later.
4. **Is `applicationId` (`com.example.budibytes`) meant to stay?** It differs from the namespace
   (`com.um.rainguard`) and it names the database's private directory. Pre-existing, but it becomes
   visible the first time anyone inspects `rainguard.db` on a device.
5. **When does the database stop being disposable?** `fallbackToDestructiveMigration()` is the right
   default while the schema churns; name the commit after which migrations are mandatory.

## 9. What changed after this review

The findings above were written against PR #4 as it was opened. Two follow-ups were then done in the
working tree; they close DB-F-01, DB-F-02 and DB-F-03, and most of DB-F-07.

### 9.1 The app reads and writes Room

* `data/repository/ReportRepository` is now a Room-backed repository. It observes
  `ReportDao.observeAll()` once, republishes it as `LiveData<List<Report>>`, keeps a synchronous
  snapshot for the existing render paths, and performs every write on
  `RainGuardDatabase.databaseExecutor` inside `database.runInTransaction(...)`.
* Every data-driven screen observes that `LiveData` and re-renders; nothing reads a JSON blob any more.
  `ReportItem`, `HistoryEntry` and the old `SharedPreferences` repository are deleted.
* Notification preferences and subscribed zones moved from `SharedPreferences` into the `users` row
  (`savePreferences`), and the zone list now comes from `CampusZones.ALL` instead of a second
  hard-coded array in `BaseActivity`.
* `data/repository/DemoData` seeds five reports, three accounts, their `ai_triage` rows and the admin
  actions that produced their state, so the demo still opens with content.

### 9.2 The model classes left the database package

| Package | Holds |
|---|---|
| `com.um.rainguard.data.model` | `Report`, `User`, `AiTriage`, `VerificationLog`, `Alert`, `HazardPublic`, the nine enums, `CampusZones`, `MaintenanceTeams` |
| `com.um.rainguard.database` | `RainGuardDatabase` and the five DAOs — persistence only |

**No migration is needed.** Room derives its identity hash from the schema (table names, columns,
keys, indices), not from class packages, so moving a class between packages leaves `room_master_table`
untouched. The regenerated `RainGuardDatabase_Impl` still writes
`identity_hash = 2495d47b88651f48784e1474dcf1579b` — byte-identical to the build before the move, so an
installed `rainguard.db` stays valid.

### 9.3 Still open

DB-F-06 is closed (`AlertDao.observeActiveUnexpired` + `AlertsRepository`), and `Result<T>` plus
Module 5's `AlertsRepository` and `AlertsViewModel` are now in place while Modules 1–4 still need
their own repositories and ViewModels (DB-F-07); the schema is still `exportSchema = false` with
destructive migration (DB-F-08); and the demo sign-in is still not a real login (open question 1).

## Campus map implementation, 21 December 2026

Public queries now project pinX and pinY from existing columns. ReportRepository.getMapHazards and getHazardDetails observe the DAO queries. observeResolvedCount returns only an integer. No table or schema version changed. DemoTriage handles null, incomplete, exceptional and timed-out suggestions and queues the original for moderation. New summaries use structured labels only.
