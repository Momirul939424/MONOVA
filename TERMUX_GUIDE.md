# MONOVA on Termux — beginner guide
Honest summary: **Termux can edit, check and manage this project, but building the APK on a phone is usually not possible**
(Google's Android build tools are x86_64 binaries; most phones are ARM). The reliable route is **GitHub Actions**: you push
the code from Termux (or the GitHub website) and GitHub builds the APK for free.

## A. Initial Termux setup
Install Termux from F-Droid (the Play Store version is outdated). Then:
```
pkg update
pkg upgrade -y
pkg install git unzip zip curl wget nano openjdk-17 python -y
termux-setup-storage
```
Tap **Allow** when Android asks for storage access.

## B. Extract the ZIP
Put `MONOVA_Android_Project.zip` in your phone's Download folder, then:
```
cd ~
unzip ~/storage/downloads/MONOVA_Android_Project.zip
```
## C. Enter the project
```
cd ~/MONOVA
ls
```
## D. Check Java / Gradle
```
java -version
gradle --version      # may say "not found" — that's fine
```
## E. Run checks
```
chmod +x scripts/*.sh
./scripts/check-environment.sh
./scripts/verify-project.sh
```
`check-environment.sh` tells you plainly whether a local build is possible (exit code 2 = use GitHub Actions).

## F. Local build (only if the check says yes)
```
./scripts/build-debug.sh
```
It prints the APK path on success, and never claims success otherwise.

## G. Set up Git
```
git config --global user.name "Your Name"
git config --global user.email "you@example.com"
cd ~/MONOVA
git init -b main
git add .
git commit -m "MONOVA initial commit"
```
## H. Upload to GitHub
1. On github.com (mobile browser, "Desktop site" helps) create a **new empty repository** named `MONOVA` (no README).
2. Create a token: GitHub → Settings → Developer settings → Personal access tokens → Fine-grained → repo access to MONOVA,
   permission **Contents: Read and write**.
3. In Termux:
```
git remote add origin https://github.com/YOUR_USERNAME/MONOVA.git
git push -u origin main
```
Username = your GitHub name, password = the token.

*No-Git alternative:* on the repo page choose **Add file → Upload files** and upload the extracted folder contents
(include the hidden `.github` folder; if the mobile site refuses it, use the git commands above).

## I. Run GitHub Actions
Repo → **Actions** tab → **Android CI** → **Run workflow**. It also runs on every push. Wait ~5–10 minutes.
If it fails, open the run, tap the failed step, and read the Kotlin error (the project has never been compiled, so
first-run compile errors are expected — paste them to Claude to get fixes).

## J. Download the debug APK
Open the finished run → scroll to **Artifacts** → `monova-debug-apk` (zip) → download → extract → `app-debug.apk`.

## K. Install
Open the APK from your Files app. Android will ask to allow "Install unknown apps" for that app — allow it once.

## L. Make MONOVA your default launcher
Open **MONOVA Studio** → *Set MONOVA as default launcher*. Or: Settings → Apps → Default apps → Home app → MONOVA.
To go back, choose your old launcher in the same place.

## M. Troubleshooting
| Problem | Fix |
|---|---|
| `Permission denied` running scripts | `chmod +x scripts/*.sh` |
| `unzip: cannot find` the zip | Run `termux-setup-storage`, check `ls ~/storage/downloads` |
| `java: not found` | `pkg install openjdk-17` |
| `gradlew: no gradle-wrapper.jar` | Expected; CI uses its own Gradle. Locally: `pkg install gradle` |
| Action fails at "Install SDK packages" | Re-run the workflow (transient download error) |
| Action fails at Kotlin compile | Copy the first `e: file://...` error lines and ask for a fix; commit & push again |
| `git push` asks password repeatedly | Use the token, not your account password |
| Launcher shows blank screen | Open Studio → Profile → *Reset home layout* |
