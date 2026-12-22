# RainGuard supplementary Android tests

These checks use synthetic accounts and isolated app data. The [34-case matrix](Test-matrix.csv), [AI outputs](AI-cases.csv), [JVM results](JVM.csv) and [screen timings](Timings.csv) describe the 21 December 2026 run on main at `609ca204f9d21e69f3874be2cb34711bdcb50ee3`. They predate packaging the extra scenarios into this runner. [Run notes](evidence.md) explain which checks used a diagnostic build.

After packaging, the [runner smoke test](logs/runner-smoke.txt) passed the 12-case benchmark and both workflow steps, including the process restart. This smoke test checks execution and does not imply that all suggested labels were correct.

## Run selected scenarios

Use a disposable English-language Android emulator with API 37, the Android SDK, Python 3.9+ and adb on PATH. The runner clears all RainGuard data before each selected scenario and sets the app's notification permission. The photo scenario creates a synthetic PNG in the emulator's media library. Use a fresh emulator if you want to repeat the clean-install connectivity comparison.

From the repository root, build and install the app and instrumentation APKs. On Windows use `gradlew.bat` instead of `./gradlew`. Replace the example serial with the disposable emulator's serial.

```sh
./gradlew -PextendedQa=true :app:assembleDebug :app:assembleDebugAndroidTest
adb -s emulator-5554 install -r -t app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
python qa-devops-deliverables/all-modules/run.py --serial emulator-5554 --reset-test-app workflow photo
```

Use `all` to run every scenario or `--help` to list options. The runner returns a nonzero status if a selected test fails or is missing. For the existing standard Android suite, omit the Gradle property. The standard suite and JVM tests are separate from these scenarios.

| Area | Scenario names |
| --- | --- |
| Reporting | photo, photo-cancel, confirm, duplicate, form-time |
| Campus map and risk | screen, workflow |
| Triage and review | network, triage, benchmark, fallback, review, suggestions |
| Verification and maintenance | workflow, progress, maintenance, task-role |
| Notifications and alerts | preferences, alert-ui, alert-allow, alert-deny, alert-rules |

The runner keeps storage across the two halves of workflow and photo, with a force-stop in between. It launches each other scenario with fresh test data. A single unfiltered instrumentation run would mix incompatible fixtures.

## Results that need attention

- On the original build, the default triage client reported offline after a fresh install even though the emulator had a network. The report remained private and went to manual review. The network scenario reports the device state. The triage scenario expects success and exposes this failure.
- The maintenance and task-role tests expect the local repository to reject invalid operations. They exposed missing checks on the original build. Their failures are retained.
- The benchmark measures rule outputs separately from network availability. It checks that 12 drafts are generated. See the reference labels and scoring columns in the AI results for accuracy. Only two drafts matched both labels.
- The permissions comparison used a separate local debug manifest. This branch does not add network permissions. The original map test now targets the confirmation dialog explicitly. No production Java code is changed.
- No participant testing or remote load testing was conducted.

## AI cases, run again on 22 December 2026

`AI-cases-rerun-2026-12-22.csv` has the same 12 cases after the keyword rules were corrected. It was run on a computer, not on a phone. Category: 12 of 12 (was 6). Severity: 6 of 12 (was 5). The rules were corrected after looking at these same cases, so the category result is not an independent measurement. New descriptions, for example from the exchange testing, are needed for that.
