"""Run selected checks against an installed extendedQa test APK on a disposable emulator."""
import argparse
import re
import subprocess
import sys

APP = "com.example.budibytes"
RUNNER = APP + ".test/androidx.test.runner.AndroidJUnitRunner"
PERMISSION = "android.permission.POST_NOTIFICATIONS"
CASES = {
    "workflow": ("FieldFlow#journey", "FieldFlow#relaunch"),
    "photo": ("PhotoCheck#photoTest", "PhotoCheck#reread"),
    "photo-cancel": ("MoreQA#cancelAndSubmit",),
    "confirm": ("MoreQA#confirmExisting",),
    "duplicate": ("DeviceQA#duplicate",),
    "suggestions": ("DeviceQA#suggestions",),
    "form-time": ("DeviceQA#formTime",),
    "screen": ("ScreenQA#extraScreens",),
    "preferences": ("ScreenQA#pref",),
    "alert-ui": ("AlertFlow#expiryAndRevoke",),
    "alert-allow": ("DeviceQA#notification",),
    "alert-deny": ("DeviceQA#notification",),
    "network": ("DeviceQA#net",),
    "triage": ("ExtraQA#defaultSubmission",),
    "benchmark": ("ExtraQA#benchmark",),
    "fallback": ("ExtraQA#errorModes",),
    "review": ("ExtraQA#manualReview",),
    "alert-rules": ("ExtraQA#alertLifecycle",),
    "progress": ("ExtraQA#progress",),
    "maintenance": ("ExtraQA#maintenanceRules",),
    "task-role": ("ExtraQA#taskRole",),
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--serial", required=True, help="Target emulator, e.g. emulator-5554")
    parser.add_argument("--reset-test-app", action="store_true", required=True,
                        help="Clear RainGuard data before each scenario on a disposable emulator")
    parser.add_argument("cases", choices=[*CASES, "all"], nargs="+")
    args = parser.parse_args()
    if not re.fullmatch(r"emulator-\d+", args.serial):
        parser.error("A disposable Android emulator is required.")

    def shell(*command):
        result = subprocess.run([args.adb, "-s", args.serial, "shell", *command],
                                check=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                encoding="utf-8", errors="replace", timeout=180)
        return result.stdout.strip()

    if shell("getprop", "ro.kernel.qemu") != "1":
        parser.error("Refusing to reset a device that is not an emulator.")
    if int(shell("getprop", "ro.build.version.sdk")) < 33:
        parser.error("Use Android API 33+ for the notification permission checks.")
    if RUNNER not in shell("pm", "list", "instrumentation"):
        parser.error("Install the app and its extendedQa test APK first.")

    failed = []
    for name in CASES if "all" in args.cases else args.cases:
        print("\nRunning", name, flush=True)
        if shell("pm", "clear", APP) != "Success":
            raise RuntimeError("Could not reset the test app.")
        if name == "alert-allow":
            shell("pm", "grant", APP, PERMISSION)
        else:
            shell("pm", "revoke", APP, PERMISSION)
            shell("pm", "set-permission-flags", APP, PERMISSION, "user-set", "user-fixed")
        for index, test in enumerate(CASES[name]):
            if index:
                shell("am", "force-stop", APP)
            log = shell("am", "instrument", "-w", "-r", "-e", "class",
                        "com.um.rainguard." + test, RUNNER)
            for line in log.splitlines():
                if line.startswith(("FIELD ", "QA5 ", "INSTRUMENTATION_STATUS: stack=", "OK (")):
                    print(line)
            if not re.search(r"(?m)^OK \(1 test\)\s*$", log):
                print("Failed or missing test:", test, log[-800:])
                failed.append(name)
                break
    print("Failed scenarios:", ", ".join(failed) or "none")
    return int(bool(failed))


if __name__ == "__main__":
    sys.exit(main())
