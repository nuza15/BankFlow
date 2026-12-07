@echo off
rem Compiles the application and builds bankflow.jar (needs a JDK 17+). No library is needed to compile.
if exist out rmdir /s /q out
mkdir out
dir /s /b src\*.java test\*.java > sources.txt
javac -d out @sources.txt
del sources.txt
(echo Main-Class: bankflow.App& echo Class-Path: lib/mysql-connector-j.jar lib/mysql-connector-java.jar)> manifest.txt
jar cfm bankflow.jar manifest.txt -C out .
echo Built bankflow.jar
