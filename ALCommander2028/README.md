# A/L Commander 2028 (core version)
## Build
Android Studio: open this folder, sync, then Run.
No computer: upload the folder contents (including `.github`) to a GitHub repository,
open Actions > APK, then download the `apk` artifact and unzip it.
## Install
Copy app-debug.apk to the phone, open it, and allow installs from that source.
## Data
Room database `commander.db` (tables Topic, Session); settings in SharedPreferences.
No export yet. Uninstalling erases data.
