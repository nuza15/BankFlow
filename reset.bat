@echo off
cd /d "%~dp0"
start "" javaw -cp "bankflow.jar;lib/*" bankflow.App --reset
