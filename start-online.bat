@echo off
cd /d "%~dp0"
if not exist online.properties (
  echo Copy online.properties.example to online.properties and fill in your database details first.
  pause
  exit /b 1
)
if not exist bankflow.jar (
  echo Build first: build.bat
  pause
  exit /b 1
)
echo Starting the BankFlow API on http://localhost:8080/api  (database from online.properties)
start "BankFlow API" cmd /k java -Dbankflow.config=online.properties -cp "bankflow.jar;lib/*" bankflow.api.ApiServer 8080
timeout /t 5 >nul
echo.
echo Now sharing it on the internet with ngrok (install it first: https://ngrok.com/docs/getting-started/ )
echo Send your teammates the https address shown below, followed by /api
ngrok http 8080
pause
