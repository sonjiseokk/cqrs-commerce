@echo off
cd /d C:\TempFolder\eval-20261205-glm53nvfp4max\r2\backend\worker-2\project
echo BATCH_START > C:\TempFolder\eval-20261205-glm53nvfp4max\r2\backend\worker-2\project\.compile-check.log
call C:\TempFolder\eval-20261205-glm53nvfp4max\r2\backend\worker-2\project\gradlew.bat compileJava --console=plain >> C:\TempFolder\eval-20261205-glm53nvfp4max\r2\backend\worker-2\project\.compile-check.log 2>&1
echo GRADLE_EXIT=%ERRORLEVEL% >> C:\TempFolder\eval-20261205-glm53nvfp4max\r2\backend\worker-2\project\.compile-check.log
