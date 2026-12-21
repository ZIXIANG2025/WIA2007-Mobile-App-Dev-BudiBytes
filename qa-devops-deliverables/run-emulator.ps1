# Run from a disposable emulator containing only the five seeded demo records.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^emulator-\d+$')][string]$Serial,
    [string]$Sdk = $env:ANDROID_HOME,
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
if (!$Sdk) { throw 'Supply -Sdk or set ANDROID_HOME.' }
$env:ANDROID_HOME = $Sdk
$adb = Join-Path $Sdk 'platform-tools/adb.exe'
$root = Split-Path $PSScriptRoot -Parent
Push-Location $root
try {
    if ((& $adb -s $Serial shell getprop ro.kernel.qemu).Trim() -ne '1') {
        throw 'Use a disposable Android emulator.'
    }
    $dir = Join-Path $root ('app/build/qa/' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
    New-Item -ItemType Directory -Path $dir | Out-Null
    $options = @('--no-configuration-cache','--console=plain','--max-workers=3')
    if ($Offline) { $options += '--offline' }
    & .\gradlew.bat @options :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug |
        Tee-Object -FilePath "$dir/build.log"
    if ($LASTEXITCODE) { throw 'Gradle verification failed.' }
    foreach ($apk in 'debug/app-debug.apk','androidTest/debug/app-debug-androidTest.apk') {
        & $adb -s $Serial install -t -r "app/build/outputs/apk/$apk"
        if ($LASTEXITCODE) { throw "Installation failed for $apk" }
    }
    & $adb -s $Serial shell am instrument -w -r -e evidence yes com.example.budibytes.test/androidx.test.runner.AndroidJUnitRunner |
        Set-Content -Encoding UTF8 "$dir/instrumentation.txt"
    $result = Get-Content "$dir/instrumentation.txt" -Raw
    if ($LASTEXITCODE -or $result -notmatch 'OK \(\d+ tests\)' -or $result -notmatch 'warmMapReadinessSample') {
        throw "Device tests failed or incomplete. See $dir/instrumentation.txt"
    }
    $lines = & $adb -s $Serial logcat -d -s RainGuardQA:I
    $current = @($lines | Where-Object {$_ -match 'RainGuardQA:\s+(LABEL|TOTAL|MAP_MS),'} | Select-Object -Last 14)
    if ($current.Count -ne 14 -or ($current -match 'LABEL,').Count -ne 12 -or
        !($current -match 'TOTAL,12,') -or !($current -match 'MAP_MS,')) { throw 'Missing QA records.' }
    $current | Set-Content -Encoding UTF8 "$dir/measurements.txt"
    foreach ($name in 'map','details','prefill','empty') {
        $info = New-Object System.Diagnostics.ProcessStartInfo
        $info.FileName = $adb
        $info.Arguments = "-s $Serial exec-out run-as com.example.budibytes cat files/$name.png"
        $info.RedirectStandardOutput = $true
        $info.CreateNoWindow = $true
        $info.UseShellExecute = $false
        $job = [System.Diagnostics.Process]::Start($info)
        $out = [IO.File]::Create("$dir/$name.png")
        try { $job.StandardOutput.BaseStream.CopyTo($out) } finally { $out.Dispose() }
        $job.WaitForExit()
        if ($job.ExitCode -or (Get-Item "$dir/$name.png").Length -lt 1024) { throw 'Missing screenshot.' }
    }
    Copy-Item app/build/test-results/testDebugUnitTest/*.xml -Destination $dir
    Copy-Item app/build/reports/lint-results-debug.txt -Destination $dir
    & $adb -s $Serial shell am start -W -S -n com.example.budibytes/com.um.rainguard.ui.auth.MainActivity |
        Set-Content -Encoding UTF8 "$dir/cold-start.txt"
    if (!(Select-String -Path "$dir/cold-start.txt" -Pattern 'LaunchState: COLD')) { throw 'Expected a cold start.' }
    Write-Output "Results saved to $dir"
} finally {
    Pop-Location
}
