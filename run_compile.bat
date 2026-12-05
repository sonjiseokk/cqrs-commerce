@echo off
cd /d C:\TempFolder\eval-20261205-glm53origmax\backend\build-2\project
call gradlew.bat compileJava --console=plain > compile_output.txt 2>&1
echo DONE_EXIT_CODE=%ERRORLEVEL% >> compile_output.txt

