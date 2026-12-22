# VidFetch 3.6

[Download APK for Android ARM64](https://github.com/murghem200/VidFetch/releases/download/v3.6/VidFetch-3.6-arm64.apk) · [Release notes](CHANGELOG.md)

[3.6 build provenance, notices and limitations](compliance/3.6.md)

An Arabic-first Android media downloader and player for ARM64 devices running Android 10 or later.

**[User guide](android/README.md)** · [Build](#build) · [Dependencies and licensing](THIRD_PARTY.md)

VidFetch accepts shared links, lists available formats, and manages downloads in Android's public Downloads folder. The app includes a tabbed WebView, local domain filtering, playback controls, and a searchable download history with optional expiration. Version 3.6 updates [Instagram story downloads](android/README.md#instagram-stories) with photo and MP4 selection. See [component updates](android/README.md#updates) for independent updates. Version 3.1 introduced batch move, share and delete, plus reconciliation when files disappear outside the app.

Only download material you have permission to save. Site support varies. The app does not decrypt DRM. A native Windows edition is planned. Windows currently serves as the build host.

## Build

Use PowerShell 7 on Windows, Python 3.12, JDK 17, Android SDK platform 36 and Build Tools 36.0.0. Install Android NDK 27.2.12479018. Set JAVA_HOME, ANDROID_HOME and ANDROID_NDK_HOME. Run these commands from the repository root.

~~~powershell
py -3.12 restore.py
if ($LASTEXITCODE) { throw "Dependency restore failed" }
cd android
~~~

Follow the [local signing instructions](android/README.md#windows-build). The restore script downloads pinned artifacts from Maven Central and PyPI, verifies SHA-256 hashes, and assembles the runtime locally. The Git tree excludes the APK. The separate 3.6 release includes native binaries. See the [release audit and source index](compliance/3.6.md) for open distribution issues. Keep signing keys outside Git. An APK signed with another key cannot update an existing installation.

## Privacy and security

External story lookup is enabled by default. If Instagram provides no file, Insnoop can receive the profile name, public profile ID and IP address and may serve the media. Daily GitHub release checks and PyPI component updates are also enabled by default. All three switches are in Settings. Read the [data flow and controls](android/README.md#instagram-stories) before use.

Downloads, source links, bookmarks and history are stored locally. Removing a file can leave its link in history. Deleting history does not remove files or bookmarks. Search queries and requests reach the selected sites. The browser supports JavaScript and HTTP. Prefer HTTPS. Avoid sharing logs with private URLs, account details or device identifiers.

## License

VidFetch application code is distributed under [GNU GPL v3](LICENSE). Third-party materials retain their own terms. See [third-party notices](THIRD_PARTY.md) before distributing a build.
