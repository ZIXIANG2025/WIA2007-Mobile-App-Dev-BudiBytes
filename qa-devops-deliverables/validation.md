# UM RainGuard validation, 21 December 2026

The [editable report](section5.md) follows the three assessment prompts. Use the [case mapping](evidence-2026-12-21/manual-coverage.csv) to plan the remaining manual work. All results refer to this local branch based on 189c3b1. The repository's original November plan and test cases remain unchanged.

## Run the automation on Windows

Use a dedicated, disposable emulator with the default demo data, JDK 25 and SDK platform android-37.0. Start a fresh Android Virtual Device in Android Studio. Run the following in the project root, replacing the serial with the emulator reported by adb. The runner reinstalls the debug packages on that emulator. It preserves existing data and does not reset a device. An emulator with previously changed reports will not match the seeded fixtures.

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices
.\qa-devops-deliverables\run-emulator.ps1 -Serial emulator-5580
```

Use -Offline only with dependencies cached. The runner builds and verifies the app, installs the debug APK and test APK, runs instrumentation, collects logs, captures four screenshots and measures a separate cold launch. Each execution writes a timestamped folder under app/build/qa. Use only synthetic data. The screenshots include the emulator screen. The checked-in evidence excludes unrelated device logs, local machine names and absolute paths.

## Read the results

- [Automated methods](evidence-2026-12-21/automated-results.csv) lists 8 JVM checks and 24 API 37 checks, including two starter checks. The repeat ran all 24 device tests again. Gradle reused JVM results on that repeat.
- [AI cases](evidence-2026-12-21/ai-evaluation.csv) joins each prediction to its supplied labels and reference. The demo reports the user's labels, and moderators decide. Do not use these artificial percentages as a deployed model's accuracy.
- [Timing data](evidence-2026-12-21/map-timings.csv) gives the first ten measurements. See repeat-measurements.txt for the independent repeat. The timing probe records latency separately from test status.
- [Manual checklist](test-cases.csv) has 34 cases. Three have equivalent automated results, 13 are partial, 17 have no matching run and one requires confidence scores. Most remaining cases need physical interaction, a different build or infrastructure.
- [User testing plan](uat-plan.md) and [blank record](templates/uat-session.csv) are ready for use with consenting participants. No real user sessions were supplied or conducted.

## Suggested independent check

Ask a tester other than the map developer to open the seeded KK8 marker, select Report here and verify the place. Submit a synthetic report from the map and confirm it stays off the public list. On the same app installation, use the demo admin role to verify the report and then check the map as a campus user. The Room database is local to each installation. A second device does not share reports. Record the app build, actual result and evidence, and retest failures before sign-off.

## Known limits

This is a debug demo. The map uses an offline illustration. A named location with no stored pin uses its matching landmark. Unrecognized sites without a pin remain in the list. The public detail view omits raw user text and photos. Home shows the latest three active reports without tracking live location. Risk Overview retains its separate static demo estimates. Coverage of notifications and alerts concerns owner filtering, storage and deactivation. End-to-end push, an external AI provider, live backend loads, comparative device testing and the full admin workflow have not been validated. Human review and the team's own acceptance testing remain outstanding.
