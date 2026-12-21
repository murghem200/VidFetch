# VidFetch 3.3

## Changes

- The share sheet now displays animated placeholders for albums, stories and format choices while the network request runs. Thumbnails load separately from full-resolution downloads.
- Shared Instagram slide links can resolve to their parent carousel. The selector keeps photo entries, checks the requested story ID and skips unrelated stories.
- If a public story is unavailable, the user can open Instagram in a WebView. A login may be required. The extractor does not import session cookies from the Instagram app.
- Completed gallery downloads retain the source page when available, so a temporary delivery link is not needed for reopening the post.

## Verification and limits

A live album returned ten previews. Partial selection, Android sharing and a single-image download were tested. The public story did not expose downloadable media. Authenticated story downloads remain unverified. Site changes can affect support.

After dependency restoration, run `python -B tools/test_instagram.py` for six offline regression cases. See the [build and licensing record](compliance/3.3.md).
