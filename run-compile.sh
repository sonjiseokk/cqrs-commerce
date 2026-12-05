# run-compile.sh - foreground gradle compile, writes build-rc-<code>.txt signal (first line absorbs BOM)
cd /c/TempFolder/eval-20261205-glm53origmax/rerun2/backend/worker-2/project || { echo CD-FAIL >&2; exit 1; } # cd guard
rm -f build-rc-*.txt build-out.log # clean stale signals
./gradlew compileJava --offline -q > build-out.log 2>&1 # foreground gradle, blocks until finished
echo done > build-rc-$?.txt # record gradle exit code as signal file
exit 0 # signal file is the result channel
