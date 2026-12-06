$ErrorActionPreference = "Continue"
Set-Location "C:\TempFolder\eval-20261206-qwen38xhigh\backend\worker-2\project"
$log = "C:\TempFolder\eval-20261206-qwen38xhigh\backend\worker-2\project\build-verify.log"
"SCRIPT_START_MARKER" | Out-File -FilePath $log -Encoding utf8
"JAVA_CHECK" | Out-File -FilePath $log -Append -Encoding utf8
try {
    java -version 2>&1 | Out-File -FilePath $log -Append -Encoding utf8
} catch {
    "JAVA_NOT_FOUND" | Out-File -FilePath $log -Append -Encoding utf8
}
"GRADLE_BUILD_START" | Out-File -FilePath $log -Append -Encoding utf8
& .\gradlew.bat --no-daemon --console=plain compileJava 2>&1 | Out-File -FilePath $log -Append -Encoding utf8
"EXIT_CODE=$LASTEXITCODE" | Out-File -FilePath $log -Append -Encoding utf8
"SCRIPT_END_MARKER" | Out-File -FilePath $log -Append -Encoding utf8
