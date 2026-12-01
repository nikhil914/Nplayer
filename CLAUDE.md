# nAudioPlayer (Nplayer)

Android music + audiobook player. Look and feel should follow the Samsung Music app.

## Workflow rules
- After every finished task: commit the changes with a clear message and push to `origin main`
  (https://github.com/nikhil914/Nplayer).
- Work happens in cloud sessions against GitHub; there is no local checkout to rely on.
- CI (`.github/workflows/ci.yml`) builds a debug APK on every push to `main` and publishes it as a
  GitHub release tagged with its versionName (`<base>.<run_number>`, newest 5 kept) for Obtainium;
  after pushing, check the run and fix failures.
- Never commit build outputs, `.gradle/`, `local.properties`, keystores or tokens (see `.gitignore`).
