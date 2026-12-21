# 5. Testing and Validation

The debug build passed 30 project tests and two Android starter checks. The most important result was that a report submitted from the map stayed private until verification. A separate test confirmed that verified reports appeared without restarting the app and disappeared when resolved.

### 5(a)   Functional and non-functional testing

JUnit tested map logic on the JVM. AndroidJUnitRunner ran Room database tests and ActivityScenario tests on a dedicated Android 17 emulator (API 37, x86_64, 1080 x 2400). The UI tests used five seeded reports, two of which were public. Database tests used disposable fixtures. Espresso checked the pin dialog and report handoff.

| Test group | Passed | What the checks established |
|---|---|---|
| Map logic | 7 / 7 | The six statuses follow an allowlist. Combined filters, coordinate bounds, legacy place names and nearest-site selection behave as specified. |
| Room and triage | 9 / 9 | New reports reach moderation. Public reads exclude closed and pending records. Invalid AI results fall back safely. Alerts persist and deactivate. |
| Verification | 3 / 3 | Existing database tests cover verification, maintenance assignment and resolution. These checks do not cover the full admin interface. |
| Android screens | 11 / 11 | Tests cover the map and form, dashboard counts, risk list, report ownership, duplicate prompts, notifications and map launch timing. |
| Starter checks | 2 / 2 | Arithmetic and package-name checks are excluded from the 30 project tests. |

The separate checklist contains 34 manual cases. Three have complete automated equivalents, 13 have partial coverage, 17 remain unexecuted and one requires confidence scores that this demo does not produce. See manual-coverage.csv for the case-by-case mapping.

### Performance and reliability

After one warm-up, each run timed ten launches from ActivityScenario launch to two public cards, a visible map and an idle main thread. The measurement includes test harness overhead. The nearest-rank 95th percentile is the slowest observation in each sample of ten.

| Measurement | Primary run | Repeat run |
|---|---|---|
| Median warm map launch | 1.835 s | 1.878 s |
| 95th percentile, warm map | 2.611 s | 2.570 s |
| Cold launch to sign-in, one sample per run | 1.977 s | 2.560 s |

All 20 warm launches met the project’s 3-second target on this emulator. The two cold starts are individual Android Activity Manager measurements. Physical devices, sustained load, API latency and scrolling performance remain untested. Lint reported 0 errors and 365 warnings.

## 5(b)   AI-assisted report triage

The current demo copies the category and severity selected by the reporter. It generates a structured draft for a moderator. It does not infer labels from photos or descriptions. The main evaluation question was whether the draft corrected an incorrect selection.

### Reference cases and matching criteria

The test used 12 synthetic scenarios set at UM landmarks. Six had matching inputs and six deliberately contained an incorrect category, severity or both. Reference labels were written for this exercise and have no independent expert validation. Each output was compared with the reference labels using exact matches.

| Assessment | Observed result | Interpretation |
|---|---|---|
| Category match | 8 / 12   (66.7%) | Four input category errors were repeated. |
| Severity match | 8 / 12   (66.7%) | Four severity errors were repeated. |
| Both labels match | 6 / 12   (50.0%) | All six correctly labelled control cases matched. |
| Full correction | 0 / 6   (0%) | No deliberately incorrect case was fully corrected. |
| Review cues | 12 / 12   (100%) | Every draft stated both labels, flagged the need for review and suggested a next action. |

### What an incorrect output looked like

Case T09 described a fallen tree blocking the Main Library entrance. Its reference labels were Fallen tree and High. The user supplied Other and Low. The draft repeated Other and Low. A moderator must check the original report before confirming any decision.

These percentages describe this designed set of inputs. They cannot estimate predictive accuracy on real UM incidents. The review-cue check measured completeness only. Human usefulness, safety of the advice and moderator time savings have yet to be assessed.

### Error handling and privacy

Tests injected a timeout, a null result, incomplete labels and an engine exception. In all four cases, Room retained the submission in the moderator queue with a failure or timeout record and no suggested labels. A separate incorrect suggestion left the reporter’s original labels unchanged and did not publish the report.

A synthetic contact marker was absent from the stored summary. The local engine accepts structured label inputs and records elapsed time. It supplies no confidence score. The injected tests exercise application fallback logic, with no call to a live AI service.

Evidence files include ai-evaluation.csv, measurements.txt, instrumentation.txt and the 12 inputs in app/src/androidTest/assets/triage.tsv.

## 5(c)   UM community testing

No UM community testing sessions were conducted in this run. There are no participant ratings, quotes or task-completion rates to report. The following screenshots document automated emulator interactions.

### Observed map workflow

![1. Public map](evidence-2026-12-21/map.png)

![2. Hazard details](evidence-2026-12-21/details.png)

![3. Prefilled report](evidence-2026-12-21/prefill.png)

The test tapped the KK8 marker, checked the location and high-risk label, then selected Report here. The new form retained the KK8 site, zone and pin. A second test tapped a blank spot near the library and confirmed that the exact coordinates were saved for review.

### Planned user acceptance test

Invite at least five consenting UM students or staff. Use test accounts and synthetic incidents. Ask participants to find a high-risk hazard, start a report, recover from a short description, locate the submitted report and interpret a notification. Record unassisted completion, elapsed time, errors, confidence and comments under participant codes only.

For the first five participants, the project targets at least four independent completions per task and a median ease score of 4 out of 5 or higher. Any privacy or authorization failure, crash or data loss blocks release. Keep consent records separate from the test results.
