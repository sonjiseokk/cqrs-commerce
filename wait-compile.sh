# wait-compile.sh - poll for build-rc-*.txt up to 45s (first line absorbs BOM)
cd /c/TempFolder/eval-20261205-glm53origmax/rerun2/backend/worker-2/project || { echo CD-FAIL >&2; exit 1; } # cd guard
i=0 # init counter
while [ $i -lt 45 ]; do # poll up to 45 seconds
for f in build-rc-*.txt; do # scan signal files
if [ -e "$f" ]; then # result ready
echo "RESULT:$f" >&2 # emit marker on stderr
exit 1 # non-zero so tool returns stderr
fi # endif
done # endfor
sleep 1 # one second between polls
i=$((i+1)) # increment
done # endwhile
echo STILL-RUNNING >&2 # not finished within 45s
exit 1 # non-zero so tool returns stderr
