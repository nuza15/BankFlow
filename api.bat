@echo off
cd /d "%~dp0"
if not exist bankflow.jar (
  echo Build first: build.bat
  pause
  exit /b 1
)
java -cp "bankflow.jar;lib/*" bankflow.api.ApiServer %*
pause
