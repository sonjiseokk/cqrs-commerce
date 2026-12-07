@echo off
cd /d C:\TempFolder\eval-20261207-qwen4low160-r2\backend\build-2\project
call gradlew.bat compileJava --console=plain > compile_out.txt 2>&1
echo EXITCODE=%ERRORLEVEL% >> compile_out.txt