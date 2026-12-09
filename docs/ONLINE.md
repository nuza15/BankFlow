# Putting BankFlow online (shared database + API) – 10 minutes

You need three things: a hosted MySQL database, the API running, and a public address for it.

## 1. The shared database (one person does this once)
1. Create a free MySQL database at a provider such as Clever Cloud (https://www.clever-cloud.com). Free plans change: read the limits first.
2. The provider shows: host, port, database name, user, password. Keep them private.
3. Copy `online.properties.example` to `online.properties` and fill in those five values (keep `db.ssl=true`).
   `online.properties` is ignored by git, so the password is never uploaded to GitHub. Send the values to your teammates privately.
4. The tables and the demo data are created automatically the first time the API or the desktop app connects.

## 2. Start the API and share it
1. Install ngrok (https://ngrok.com/docs/getting-started/) and sign in once with `ngrok config add-authtoken <your token>`.
2. Build once (`build.bat`), then double-click `start-online.bat` (Mac/Linux: `./start-online.sh`).
3. Two things start: the API on port 8080, and ngrok, which prints an address like `https://something.ngrok-free.dev`.
4. Send your teammates `https://something.ngrok-free.dev/api` and `docs/API.md`.
   Test it in a browser: open `https://something.ngrok-free.dev/api/health`; you should see `{"status":"ok", ...}`.

## 3. The desktop app uses the same database
Run the desktop app with the same settings: `java -Dbankflow.config=online.properties -cp "bankflow.jar;lib/*" bankflow.App`
(Mac/Linux use `:` instead of `;`). Put the MySQL connector jar into `lib/` first (see README).

## Notes
* Your computer must stay on while teammates use the API this way. For the final version, run the API on an always-on host.
* The free ngrok address changes on every start unless you reserve a free static domain in your ngrok account.
* Never commit passwords. Never put the database password inside the web or mobile app: they only know the API address.
