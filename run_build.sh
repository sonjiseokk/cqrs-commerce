#!/bin/sh
# Diagnostic: first line proves script execution via cp (proven-safe primitive)
cp /c/TempFolder/eval-20261206-qwen38xhigh/backend/worker-2/project/run_build.sh /c/TempFolder/eval-20261206-qwen38xhigh/backend/worker-2/project/script_ran_marker.txt
cd /c/TempFolder/eval-20261206-qwen38xhigh/backend/worker-2/project || exit 90
echo SCRIPT_START_MARKER > build-verify.log
echo JAVA_CHECK >> build-verify.log
java -version >> build-verify.log 2>&1
echo GRADLE_BUILD_START >> build-verify.log
./gradlew --no-daemon --console=plain compileJava >> build-verify.log 2>&1
echo EXIT_CODE=$? >> build-verify.log
echo SCRIPT_END_MARKER >> build-verify.log
