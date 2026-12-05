@echo off
cd /d C:\TempFolder\eval-20261205-glm53origmax\rerun2\backend\worker-3\project
call gradlew.bat compileJava > gradle-verify.log 2>&1
echo EXITCODE=%ERRORLEVEL% >> gradle-verify.log
