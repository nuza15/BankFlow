#!/bin/sh
# Starts the REST API for the web and mobile apps (see docs/API.md). Put the MySQL driver jar into lib/ for MySQL.
cd "$(dirname "$0")"
[ -f bankflow.jar ] || { echo "Build first: ./build.sh"; exit 1; }
exec java -cp "bankflow.jar:lib/*" bankflow.api.ApiServer "$@"
