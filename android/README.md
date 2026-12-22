# VidFetch 3.6 for Android

Android 10 or newer on ARM64. Package ID `app.marsa`. Select **Settings → App language → English** or **Arabic**. Arabic remains the default. The choice applies to VidFetch controls, including the player and new download status messages. Website content, file names, subtitles and existing saved text retain their original languages.

## Instagram stories

Share a link to an active individual story with **VidFetch** or paste it on Home. Check the preview and tap **Download** to save it. The share sheet does not launch a browser or ask for an Instagram password. A username-only link, expired story, private profile, restricted audience or unavailable listing may yield no file. Public listings may be incomplete or delayed. Only download content you have permission to save.

A photo stays an image. The app prefers a video over its cover and shows **Download · MP4** for a movie. If a photo has a separate playable soundtrack, VidFetch combines the files locally with FFmpeg. If the source flags music without providing usable audio, the app can report the missing soundtrack. A provider that omits all music information may return only the still.

If Instagram provides no file, the default fallback asks [Insnoop](https://insnoop.com/) for a profile and its public story list. The service sees your IP address, the profile name and public ID, including for unsuccessful requests. It can also serve previews and media. The lookup does not send the shared URL, Instagram cookies or credentials. VidFetch checks the requested ID and time window locally and retries an incomplete listing once. Disable external lookup under **Settings → Instagram → Look up public stories externally**. Service availability and completeness can change.

## Updates

**Settings → Updates → Versions and updates** shows the installed APK and module versions. The daily checks are on by default and can use mobile data. Android may delay background jobs. Manual checks can run with either automatic switch off.

- GitHub checks the latest published release for a newer numeric version. Tap the notification or in-app release button to open GitHub. Android still asks before an APK is installed. Enable system notifications for background alerts.
- PyPI supplies yt-dlp, its matching yt-dlp-ejs version, certifi, idna and mutagen. The app checks compatible pure Python wheels, validates their SHA-256 digests against PyPI metadata and tests imports before activating an entire set for new jobs. The update trusts PyPI and the package maintainers. The digest comes from the same registry, not a separate publisher signature.
- **Reinstall compatible components** downloads a fresh set even if the versions match. **Restore bundled components** returns to the APK versions and disables automatic module updates until you enable them again. Existing processes can finish on their original files.
- Python itself, FFmpeg, QuickJS, jsoup, app code and bundled filters still require an APK update.

## Downloads and library

- Share text with VidFetch to open a temporary sheet above the sending app. Select a quality and format, or dismiss the sheet to return. Album entries start selected. Tap individual previews to change the selection.
- Paste a URL on Home or enter a YouTube search. Playlist mode lists up to 60 available items. Shared text can contain up to 100 links. Batch formats may be unavailable for individual items.
- Best quality ranks available video formats by resolution, frame rate and bitrate. It can retry equivalent tracks. TikTok may report an estimated resolution. The library shows measured dimensions when available. Converting a file cannot restore missing detail.
- Files go to `Download/VidFetch`. Converting and merging need temporary space. Some servers require restarting a partial download.
- Long-press a completed library item or tap **Select** to move, share or delete several files. Select all applies to the current results. **Share link** sends text. **Share file** sends the media.
- History survives external file deletion. Remove entries separately or set a retention period in Settings. Clearing history keeps files and bookmarks. Source links can contain sensitive parameters.

## Player

Tap to show controls. Double-tap either side to seek ten seconds or the center to pause or play. Swipe horizontally to seek, vertically on the left for brightness or on the right for player volume. Pinch to zoom and drag to pan. The player supports fit, fill, stretch, rotation, speed from 0.5× to 2×, repeat, touch lock and picture in picture on supported devices. Tap the subtitle control for a UTF-8 SRT file and tap again to remove it. Subtitle selection resets on exit. Resume positions exclude the first two and final three seconds. Codec support depends on the device.

## Browser and privacy

Enter an address or search with DuckDuckGo. Use the download control for the current page. Long-press a link or image for more actions. Open up to eight tabs. The shield controls local domain filtering. Blocking pop-ups and third-party cookies can affect sites. Ads hosted on the same domain may still appear. Use HTTPS. Searches and site requests reach their respective providers. Web session cookies stay in WebView and are never copied into the downloader.

## Windows build

First restore dependencies from the repository root as described in the [build guide](../README.md#build).

Use JDK 17, Android SDK platform 36 and Build Tools 36.0.0. Set JAVA_HOME and ANDROID_HOME to those local installations. From PowerShell in this directory, generate your own local signing key once. The following PowerShell 7 example writes the password separately, beside the project. Keep both files private.

~~~powershell
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
if ((Test-Path ..\key.txt) -or (Test-Path ..\marsa.p12)) { throw "Existing signing files found" }
[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)) | Set-Content ..\key.txt -Encoding ascii
keytool -genkeypair -keystore ..\marsa.p12 -storepass:file ..\key.txt -alias marsa -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Marsa Android"
.\build.ps1
~~~

Output is build\Marsa.apk. For an existing keystore, supply paths with -Key and -Pass. A different signing key cannot update an installed APK signed with the original key.

## Components

VidFetch application source is supplied under GPL-3.0. See ../LICENSE. The third-party components retain their own licenses. The project uses native Android APIs, aapt2, javac, D8, zipalign and apksigner. No cloud build, analytics SDK or ad SDK is included.

- Native ARM64 runtime files from [youtubedl-android 0.18.1](https://github.com/yausername/youtubedl-android), Maven Central [library](https://repo.maven.apache.org/maven2/io/github/junkfood02/youtubedl-android/library/0.18.1/) and [ffmpeg](https://repo.maven.apache.org/maven2/io/github/junkfood02/youtubedl-android/ffmpeg/0.18.1/). Python 3.12, FFmpeg and FFprobe. The standalone QuickJS command is now compiled from source. See ../compliance/3.6.md. The Kotlin wrapper is not compiled into the application. Native runtime libraries are stored in assets/runtime.zip with symbolic link targets represented as .link entries.
- [yt-dlp](https://github.com/yt-dlp/yt-dlp) 2026.12.12, yt-dlp-ejs 0.9.0, certifi 2026.11.20, idna 3.52 and mutagen 1.48.1 are included as Python sources in assets/runtime.zip under modules. Distribution metadata and licenses accompany those sources.
- [jsoup](https://jsoup.org/) 1.21.2 is bundled in deps. Additional notices in licenses. Upstream sources include [Python](https://github.com/python/cpython/tree/3.12), [FFmpeg](https://ffmpeg.org/download.html), and [QuickJS](https://bellard.org/quickjs/).


## VidFetch 3.6 third-party notices

- [AdGuard DNS filter](https://github.com/AdguardTeam/AdguardSDNSFilter), GPL-3.0, upstream filter revision dated 2026-12-20 16:12 UTC. The local text files contain simple host rules and host exceptions only, extracted from the [combined filter](https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt). The app matches host suffixes on WebView subrequests, without sending the browsing history to a filter service. The list is bundled, not automatically updated. See licenses/AdGuard.txt.
- [IBM Plex Sans Arabic](https://github.com/google/fonts/tree/main/ofl/ibmplexsansarabic), Regular and SemiBold, SIL Open Font License. See licenses/IBM-OFL.txt.
- Platform shortcut glyphs converted from [Simple Icons v14.15.0](https://github.com/simple-icons/simple-icons/tree/14.15.0/icons). Logos and names belong to their respective owners. There is no affiliation with the platforms.
