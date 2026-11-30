# Workout Log

A personal Android workout tracker that works offline. No server and no ads; the
only account it uses is your own Google account, if you turn on Drive backup.
Kotlin, Jetpack Compose, Material 3, Room. Weights in pounds.

Every push to `main` builds a signed APK and publishes it on the
[Releases page](https://github.com/michaelpucci000/workout-app/releases).
Pushes to any other branch, and pull requests, only run the unit tests and lint
(the **Tests and lint** workflow); they never sign or publish anything.

The version code is the GitHub Actions run number of the release workflow, and
the version name is `1.0.<run number>`. The in-app updater compares those
numbers, so keep releasing from that one workflow.

---

## One-time setup: the signing keystore

Android only installs an update over an existing app if both are signed with the
same key. You create that key once, store it as GitHub secrets, and every build
uses it. You don't need Android Studio. You'll use Google Cloud Shell, a free
terminal that runs in your browser and already has the `keytool` program.

### 1. Open Cloud Shell

1. On your computer, go to https://shell.cloud.google.com and sign in with your Google account.
2. If it asks you to accept terms, accept. You don't need a project or billing for this.
3. Wait for the terminal at the bottom to show a prompt ending in `$`.

### 2. Create the keystore

Paste this command into the terminal and press Enter:

```bash
keytool -genkeypair -v -keystore workout-release.jks -storetype PKCS12 -alias workout -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=Workout Log"
```

It asks for a password twice. Pick a strong one and write it down (a password
manager is ideal). Nothing shows on screen while you type. That's normal.

### 3. Turn it into text for GitHub

```bash
base64 -w0 workout-release.jks > workout-release.b64
```

### 4. Download both files to your computer

```bash
cloudshell download workout-release.jks
```

```bash
cloudshell download workout-release.b64
```

Your browser asks to save each file. Keep `workout-release.jks` somewhere safe
and permanent (for example your own Google Drive or a USB stick), together with
the password. **If you lose the keystore or its password, future updates cannot
install over the app, and you'd have to uninstall (losing local data) to change keys.**

### 5. Add the four secrets on GitHub

1. Open https://github.com/michaelpucci000/workout-app/settings/secrets/actions
   (repo page, then **Settings**, then **Secrets and variables**, then **Actions**).
2. Click **New repository secret** and add each of these, one at a time:

| Name | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Open `workout-release.b64` in a text editor (Notepad, TextEdit), select all, copy, paste. It's one long line. |
| `KEYSTORE_PASSWORD` | The password you chose |
| `KEY_ALIAS` | `workout` |
| `KEY_PASSWORD` | The same password again |

### 6. Run the build

1. Open https://github.com/michaelpucci000/workout-app/actions
2. Click **Build and release APK** on the left, then **Run workflow**, then the green **Run workflow** button.
3. After about 5 minutes a green check appears and a new release shows up on the Releases page.

### 7. Clean up Cloud Shell

Back in Cloud Shell:

```bash
rm workout-release.jks workout-release.b64
```

You can also delete `workout-release.b64` from your computer. You only need the `.jks` file and the password as your backup.

---

## How to install an update on my phone

The first time only:

1. On the phone, open this link in Chrome:
   https://github.com/michaelpucci000/workout-app/releases/latest/download/workout-log.apk
2. Chrome may warn that the file can be harmful. Tap **Download anyway**.
3. Tap the downloaded file (or open it from the notification). Android asks to allow
   installs from Chrome: tap **Settings**, turn on **Allow from this source**, go back.
4. Tap **Install**. If Play Protect warns about an unknown app, tap **More details**, then **Install anyway**.
5. Open the app. When you first check a set, it asks to allow notifications and to
   remove battery restrictions. Allow both so the rest timer alerts with the screen off.

Every update after that:

1. Wait for the build to finish (green check on the Actions page, usually about 5 minutes after a push).
2. Open the same link on the phone:
   https://github.com/michaelpucci000/workout-app/releases/latest/download/workout-log.apk
   (Bookmark it or add it to your home screen.)
3. Open the downloaded file and tap **Update**. Your data stays.

To check which version you have, open **Settings** in the app and look at the bottom.

### Samsung tip for the rest timer

If the rest timer alert is ever late with the screen off, open the phone's
**Settings, Battery, Background usage limits, Never sleeping apps**, and add Workout Log.

---

## Backup

Everything is under **Settings, Backup**:

- **Back up to Google Drive**: after every finished workout, into a hidden app
  folder in your Drive. You can also back up now or restore one of the last 5.
- **Export / restore a backup file**: one `.zip` with everything, including photos.
- **Export workouts as CSV**: your full history as a spreadsheet.

Workouts from Hevy can be brought in under **Settings, Import**.

Android Auto Backup is also on, so your data comes back automatically when you
set up a new phone with the same Google account.

## Building locally (optional)

Requires JDK 21 and the Android SDK.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```
