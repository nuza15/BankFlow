#!/bin/sh
# Deletes all BankFlow data and starts the app with fresh demo data.
cd "$(dirname "$0")"
java -cp "bankflow.jar:lib/*" bankflow.App --reset
