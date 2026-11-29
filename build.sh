#!/bin/sh
# Compiles the application and builds bankflow.jar (needs a JDK 17+). No library is needed to compile.
set -e
rm -rf out && mkdir out
javac -d out $(find src test -name '*.java')
printf 'Main-Class: bankflow.App\nClass-Path: lib/mysql-connector-j.jar lib/mysql-connector-java.jar\n' > manifest.txt
jar cfm bankflow.jar manifest.txt -C out .
echo "Built bankflow.jar"
