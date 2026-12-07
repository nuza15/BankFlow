@echo off
cd /d "%~dp0"
java -cp "bankflow.jar;lib/*" bankflow.App --reset
if errorlevel 1 echo Failed - install Java 17 or newer from https://adoptium.net
pause
