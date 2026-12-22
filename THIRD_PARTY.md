# Third-party materials

[3.6 source builds and continuing distribution gaps](compliance/3.6.md)

**[VidFetch 3.1 binary audit, source downloads and license texts](compliance/README.md)**. Native source verification is incomplete. The table below describes direct dependencies only.

The APK ships the pinned baseline. Optional on-device updates obtain the five Python distributions directly from PyPI and retain their distribution metadata and included notices. The active set may differ from the APK. [Insnoop](https://insnoop.com/) is an independent network service. No third-party viewer code is bundled.

## Included in the source tree

- [AdGuard DNS filter](https://github.com/AdguardTeam/AdGuardSDNSFilter), [GPL v3](android/licenses/AdGuard.txt). Modified on 2026-12-20 to extract host rules and exceptions as adhosts.txt and allowed.txt.
- [IBM Plex Sans Arabic](https://github.com/google/fonts/tree/main/ofl/ibmplexsansarabic), [SIL OFL](android/licenses/IBM-OFL.txt). Regular and SemiBold fonts.
- Platform glyphs converted from [Simple Icons 14.15.0](https://github.com/simple-icons/simple-icons/tree/14.15.0). Names, logos and trademarks belong to their respective owners. No endorsement is implied.

## Restored for local builds

See [the lock file](dependencies.json) for versions and SHA-256 hashes. Licenses below refer to the named components. Transitive dependencies may carry additional terms.

| Component | Terms and provenance |
|---|---|
| [jsoup](https://jsoup.org/) | [MIT](android/licenses/jsoup.txt) |
| [youtubedl-android](https://github.com/yausername/youtubedl-android) | Native ARM64 payloads from library and ffmpeg AARs. The Kotlin wrapper is excluded. |
| [Python](https://www.python.org/downloads/) and [QuickJS](https://bellard.org/quickjs/) | [Python notices](android/licenses/python.txt), QuickJS MIT |
| [FFmpeg and FFprobe](https://ffmpeg.org/legal.html) | The pinned executables contain --enable-gpl and --enable-version3. Treat them as GPL v3 builds. The FFmpeg runtime identifies itself as GPL version 3 or later. |
| [yt-dlp](https://pypi.org/project/yt-dlp/) | Unlicense |
| [yt-dlp-ejs](https://pypi.org/project/yt-dlp-ejs/) | Unlicense AND MIT AND ISC |
| [mutagen](https://pypi.org/project/mutagen/) | GPL-2.0-or-later |
| [idna](https://pypi.org/project/idna/) | BSD-3-Clause |
| [certifi](https://pypi.org/project/certifi/) | MPL-2.0 |

Before redistributing binaries, inventory the native libraries and their build configurations, retain required notices and provide corresponding source and build scripts as required by the applicable licenses. Upstream project links alone may be insufficient.
