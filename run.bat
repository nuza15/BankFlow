@echo off
cd /d "%~dp0"
echo Starting BankFlow...
java -version
echo.
java -cp "bankflow.jar;lib/*" bankflow.App
if errorlevel 1 (
  echo.
  echo BankFlow did not start. Read the message above.
  echo If it says "UnsupportedClassVersionError" or "java is not recognized", install Java 17 or newer from https://adoptium.net
)
pause
