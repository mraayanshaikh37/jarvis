# Jarvis (v0.1)

## 1. Cloudflare Worker (dashboard)
1. Workers & Pages > create a Worker named `jarvis`, paste `worker/index.js`, deploy.
2. Settings > Bindings: add a Workers AI binding named `AI`.
3. Settings > Variables and Secrets: add a secret `TOKEN` with a long random password.
(Or from a computer: `cd worker && npx wrangler deploy && npx wrangler secret put TOKEN`.)

## 2. GitHub
Create a private repo and add all these files, keeping the folder paths, including `.github/`.
Open Actions > Build APK, wait for it to finish, download `jarvis-apk`, unzip and install.

## 3. Phone
Enter the Worker URL and the same TOKEN, tap buttons 1, 2, 3. Say "Hey Jarvis", wait for "Yes sir?", then speak.
Restart Jarvis from the app after a reboot. Set the app's battery use to Unrestricted.
Before installing a newer build, uninstall the old one (each build has a new debug signature).
