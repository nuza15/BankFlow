#!/bin/sh
# Starts BankFlow. Put the MySQL driver jar into lib/ (see README).
cd "$(dirname "$0")"
java -cp "bankflow.jar:lib/*" bankflow.App
