# VidFetch 3.1 distribution review

**Partial verification. The complete corresponding source for the native binaries has not been established.** This record accompanies the [public APK](https://github.com/murghem200/VidFetch/releases/tag/v3.1). It does not certify license compliance.

The published package includes application source and an index of available source and licenses. Candidate links below still need verification.

## Source and build access

- [Application source at the release tag](https://github.com/murghem200/VidFetch/tree/v3.1) · [Download source ZIP](https://github.com/murghem200/VidFetch/archive/refs/tags/v3.1.zip) · [Build instructions](https://github.com/murghem200/VidFetch/blob/v3.1/README.md#build) · [GPL v3](../LICENSE)
- [Dependency hashes](../dependencies.json) and [restore script](../restore.py). The script reconstructs the runtime from pinned binaries and wheels. It does not compile native dependencies from source.
- [Native inventory and SHA-256](native.tsv) · [file-to-recipe candidates](mapping.tsv) · [72 candidate package directories with source URLs, build scripts and patches](RECIPES.md) · [FFmpeg feature flags](ffmpeg-options.txt)
- [Python source downloads with SHA-256](python-sources.json) · [license texts](notices/) · [application resources and notices](../THIRD_PARTY.md)

## What was checked

The release asset VidFetch-3.1-arm64.apk has SHA-256
`85d69ea5833e2feefec371f2dc72156c1249df285c18eb624b1bdd142a7f8596`.
The local APK matched GitHub's asset digest. The four top-level ARM64 binaries, packaged fonts and filter assets matched the restored tree. All 2,275 runtime ZIP entries matched by name and bytes. The inventory covers 256 ELF files and two static archives across both locations. These counts include executables, Python extensions and unused files bundled upstream. No claim of a reproducible signed APK is made.

### Python and JavaScript

The following source archives were fetched and checked against the SHA-256 values reported by PyPI. All 1,287 packaged .py files in these seven package trees matched their source distributions byte for byte. This comparison does not cover CPython's standard library, compiled extensions, generated JavaScript or certificate data.

| Package | Python files | Terms |
|---|---:|---|
| [yt-dlp 2026.12.12](https://pypi.org/project/yt-dlp/2026.12.12/#files) | 1045 | [Unlicense](notices/yt_dlp.txt) |
| [yt-dlp-ejs 0.9.0](https://pypi.org/project/yt-dlp-ejs/0.9.0/#files) | 4 | [Unlicense](notices/yt_dlp_ejs.txt), [astring 1.9.0 MIT and Meriyah 7.4.2 ISC](notices/ejs-bundled.txt) |
| [certifi 2026.11.20](https://pypi.org/project/certifi/2026.11.20/#files) | 5 | [CA bundle notice](notices/certifi.txt), [MPL 2.0](notices/MPL-2.0.txt) |
| [idna 3.22](https://pypi.org/project/idna/3.22/#files) | 10 | [BSD 3-Clause](notices/idna.txt) |
| [Mutagen 1.48.1](https://pypi.org/project/mutagen/1.48.1/#files) | 57 | [GPL v2 or later](notices/mutagen.txt) |
| [Mutagen 1.47.0](https://pypi.org/project/mutagen/1.47.0/#files) in native Python payload | 57 | GPL v2 or later, per source headers |
| [PyCryptodomex 3.23.0](https://pypi.org/project/pycryptodomex/3.23.0/#files) | 109 | [BSD 2-Clause and public domain](notices/PyCryptodomex.txt) |

The two Mutagen versions are in different directories. Both are distributed. The EJS notices are extracted from the bundled solver header. See [EJS upstream](https://github.com/yt-dlp/ejs) for the generator.

### Native and other source references

The upstream [AAR project at 0.18.1](https://github.com/yausername/youtubedl-android/tree/0.18.1) uses [GPL v3](../LICENSE). Its [FFmpeg](https://github.com/yausername/youtubedl-android/blob/0.18.1/BUILD_FFMPEG.md) and [Python](https://github.com/yausername/youtubedl-android/blob/0.18.1/BUILD_PYTHON.md) guides demonstrate Termux builds but use different example architectures and package versions. The pinned Termux snapshot is a reconstruction lead chosen from the dates in the AAR payloads. These references do not establish that every patch and build input matches.

| Component | Upstream source | Evidence and license |
|---|---|---|
| FFmpeg 7.1.1 | [Source tarball](https://www.ffmpeg.org/releases/ffmpeg-7.1.1.tar.xz) | libavutil reports FFmpeg 7.1.1 and GPL version 3 or later. Both executables contain --enable-gpl and --enable-version3. No --enable-nonfree flag was found. [Upstream licensing notes](notices/FFmpeg.txt) |
| CPython 3.12.11 | [Source tarball](https://www.python.org/ftp/python/3.12.11/Python-3.12.11.tar.xz) | Version string in libpython. [PSF and bundled license texts](../android/licenses/python.txt) |
| QuickJS 2025-04-26 | [Source tarball](https://bellard.org/quickjs/quickjs-2025-04-26.tar.xz) | Version string in libqjs. [MIT notice](notices/QuickJS.txt) |
| jsoup 1.21.2 | [Source JAR](https://repo.maven.apache.org/maven2/org/jsoup/jsoup/1.21.2/jsoup-1.21.2-sources.jar) | [MIT text](../android/licenses/jsoup.txt) verified against the binary JAR |
| Other dependencies | [Recipe index](RECIPES.md) | Reference texts include [LGPL 2.0](notices/LGPL-2.0.txt), [LGPL 2.1](notices/LGPL-2.1.txt), [LGPL 3](notices/LGPL-3.0.txt), [Apache 2.0](notices/Apache-2.0.txt), [OpenSSL](notices/OpenSSL.txt), [libwebp](notices/libwebp.txt), [libvmaf](notices/libvmaf.txt) |
| Simple Icons | [14.15.0](https://github.com/simple-icons/simple-icons/tree/14.15.0) | [CC0 text](notices/SimpleIcons.txt). Trademark rights are separate. |

### Outstanding distribution work

1. Obtain the precise Termux package revisions, source archives, downstream changes, toolchain, build and installation scripts for each native component from the binary provider, or rebuild from controlled inputs and publish a separately versioned replacement. A replacement alone does not document prior downloads.
2. Preserve a working source location for each covered release. [GPL v3 sections 1 and 6(d)](../LICENSE) cover corresponding source and directions beside object downloads. A binary AAR, a hash list and unverified upstream links alone do not establish fulfillment.
3. Verify license options for each linked component, especially recipes labeled GPL-2.0 without an explicit later-version grant. Check LGPL replacement or relinking requirements where applicable. Check transitive attribution, notice and source obligations for the actual builds. Include the final notice set inside future distributions as well as alongside downloads.
4. The current review does not verify platform permissions, trademark clearance or patent rights. [FFmpeg licensing guidance](https://ffmpeg.org/legal.html) describes separate considerations.

## Repeat the checks

From the historical 4e23475 commit, use Python 3.12 with a copy of the original release APK. The first and third commands fetch public dependencies. The second command regenerates the measured inventory, selected notices and configuration switches. The recipe mapping is a separate manual attribution.

~~~sh
python restore.py
python compliance/verify.py /path/to/VidFetch-3.1-arm64.apk
python compliance/check_sources.py
~~~
