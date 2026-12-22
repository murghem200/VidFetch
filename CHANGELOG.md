# VidFetch 3.6

- Replace the previous public story provider with [Insnoop](https://insnoop.com/). Match the individual story and retry an incomplete listing once. See the [privacy controls](android/README.md#instagram-stories).
- Show image or MP4 on the share sheet. Prefer a video over its cover and combine a photo with a separate playable soundtrack when available. Restore library updates after sharing back to VidFetch.
- Checked a JPEG and an MP4 with AAC audio on Android. Run `python -B tools/test_public_story.py` for offline selection tests and `python -B tools/test_story_movie.py` with desktop FFmpeg and FFprobe for the synthetic soundtrack check. Live Instagram music stickers remain unverified.
- [Distribution review](compliance/3.6.md) with continuing native source gaps.

# VidFetch 3.5

- Resolve individual public Instagram stories inside the share sheet with exact ID matching and an optional external lookup. No sign-in prompts or embedded browser in the story share flow. See the [privacy controls](android/README.md#instagram-stories).
- Separate daily GitHub release alerts from daily PyPI updates for yt-dlp, yt-dlp-ejs, certifi, idna and mutagen. Check versions, reinstall or restore bundled modules in Settings.
- The app checks package origins, versions, compatibility, SHA-256 and archive paths and tests the staged imports before switching. Native components remain part of the APK. [Distribution review](compliance/3.5.md)
- Run `python -B tools/test_public_story.py` and `python -B tools/test_update.py` for offline tests. An actual newer PyPI release and a notification for a future APK remain unverified.

# VidFetch 3.4

- Select Arabic or English under Settings. The selected layout direction follows the language.
- Story links can include an owner suffix or a story_media_id query on a story profile path. The optional Instagram viewer checks the requested item as it loads and stops if the page moves to a different story.
- The viewer looks for matching page metadata and makes a same-origin media request. For visible direct files without an embedded identifier, use Find story to confirm the current page. Blob-only playback does not qualify as a video file. The downloader checks story video dimensions and duration before saving.
- No browser cookies are exported. Viewing a story may register a view. Instagram can require sign-in or decline a request. A live authenticated story download is still unverified.

Run `node tools/test_story.js`, `python tools/test_languages.py` and, after dependency restoration, `python -B tools/test_instagram.py`. These use offline fixtures. See the [release review](compliance/3.4.md).

# VidFetch 3.3

## Changes

- The share sheet now displays animated placeholders for albums, stories and format choices while the network request runs. Thumbnails load separately from full-resolution downloads.
- Shared Instagram slide links can resolve to their parent carousel. The selector keeps photo entries, checks the requested story ID and skips unrelated stories.
- If a public story is unavailable, the user can open Instagram in a WebView. A login may be required. The extractor does not import session cookies from the Instagram app.
- Completed gallery downloads retain the source page when available, so a temporary delivery link is not needed for reopening the post.

## Verification and limits

A live album returned ten previews. Partial selection, Android sharing and a single-image download were tested. The public story did not expose downloadable media. Authenticated story downloads remain unverified. Site changes can affect support.

After dependency restoration, run `python -B tools/test_instagram.py` for six offline regression cases. See the [build and licensing record](compliance/3.3.md).
