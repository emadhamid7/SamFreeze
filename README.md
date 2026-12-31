# SamFreeze

Freeze apps you don't use, on rooted Samsung phones. A frozen app stays installed and keeps its data, but it can't run, use battery or show up on the Home screen until you unfreeze it.

It looks and works like a stock One UI app, and runs on any rooted phone with Android 8.0 or newer (Magisk, KernelSU, KernelSU Next, APatch).

## Features

**Apps**
- Freeze or unfreeze with one switch, or many apps at once
- **Debloat**: your apps grouped by how safe they are to freeze, with a description of each one
- Search, and sorting by name, size, last used or install date
- App info: what the app does, its permissions, where it comes from, size, cache and last use

**Quick stop**
- A list of apps to force stop with one tap
- Also from a home screen widget, a quick panel button, or on a schedule

**App care**
- Unused apps: everything you haven't opened for 30 days
- Modes: groups of apps that freeze and unfreeze together, by hand, on a schedule or from the quick panel
- Clean cache, now or on a schedule
- Removed apps: bring back system apps you uninstalled
- History of every change, with undo
- An alert when an app you froze becomes active again, for example after a system update

**Settings**
- Light, dark or phone theme, with an optional wallpaper accent color
- Haptics, the same as in One UI's own apps
- App updates from GitHub releases, by hand or automatically
- Backup and restore of frozen apps, lists and modes

## Safety

- Apps your phone can't do without are never listed: System UI, Settings, the phone and permission services, your home screen, your root manager, and SamFreeze itself.
- Expert and Unsafe apps always ask before freezing. For a mode with a schedule or quick panel button, that happens when you save it.
- Nothing is written to a system partition. Apps are disabled with `pm disable-user` for the current user, so `pm enable <package>` from ADB undoes it.
- The only network use is checking for app updates and newer debloat lists, when you ask for it or turn on auto update.

## Building

- **Test build** runs on every push to `main` and puts the APK in the `test-build` prerelease.
- **Release** runs by hand (Actions > Release > Run workflow). It publishes the version set as `appVersion` in `app/build.gradle.kts`, with `CHANGELOG.md` as its notes. The app offers that release to its users as an update.

Raise `appVersion` before each new release. Signing uses the repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`.

To build locally you need JDK 17, Android SDK 35 and Gradle 8.7 to 8.14:

```bash
gradle assembleRelease
```

## Code

```
app/src/main/java/com/samfreeze/app/
├── root/       su shell and the only place commands are built
├── data/       packages, settings, debloat list, backup
├── model/      plain data classes
├── quickstop/  shared Quick stop logic and its quick panel button
├── modes/      scheduled modes and their quick panel button
├── widget/     home screen widget
├── work/       scheduled jobs
├── util/       package checks and the protected list
└── ui/
    ├── oneui/    One UI building blocks: screens, cards, switches, dialogs, icons
    ├── screens/  the app's pages
    └── theme/    colors and font
```

## Credits

- [UAD-NG](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation) for the debloat list and app descriptions
- Made with 🤍 by Emad
