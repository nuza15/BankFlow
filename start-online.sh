#!/bin/sh
# Starts the API with the shared online database and shares it with ngrok. See docs/ONLINE.md
cd "$(dirname "$0")"
[ -f online.properties ] || { echo "Copy online.properties.example to online.properties and fill it in first."; exit 1; }
[ -f bankflow.jar ] || { echo "Build first: ./build.sh"; exit 1; }
java -Dbankflow.config=online.properties -cp "bankflow.jar:lib/*" bankflow.api.ApiServer 8080 &
sleep 5
echo "Now sharing it with ngrok (install: https://ngrok.com/docs/getting-started/ )"
echo "Send your teammates the https address shown below, followed by /api"
ngrok http 8080
