"""Resolve the exact active public story. Never transfer Instagram login state."""
import json
import re
import sys
import time
from urllib.parse import urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener

ORIGIN = "https://insnoop.com"
MAX_BYTES = 3_000_000


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def media_url(value):
    if not isinstance(value, str) or not 1 <= len(value) <= 12000:
        return ""
    try:
        parts = urlsplit(value)
        host = parts.hostname or ""
        if (parts.scheme != "https" or parts.username is not None or parts.port is not None
                or not (host.endswith((".cdninstagram.com", ".fbcdn.net")) or
                        re.fullmatch(r"p(?:-[a-z0-9]+)?\.insnoop\.com", host))
                or re.search(r"[\s\\\x00-\x1f]|profile_pic|t51\.\d+-19/", value)):
            return ""
    except ValueError:
        return ""
    return value


def match(items, owner, key, now):
    for entry in items:
        if not isinstance(entry, dict):
            continue
        raw = str(entry.get("id") or entry.get("pk") or "")
        if raw not in (key, key + "_" + owner) or str(entry.get("owner_id", owner)) != owner:
            continue
        try:
            taken = int(entry["taken_at"])
            if taken > 10**12:
                taken //= 1000
            expires = int(entry.get("expiring_at") or taken + 86400)
            if expires > 10**12:
                expires //= 1000
        except (ValueError, TypeError, KeyError):
            continue
        if not taken - 300 <= now < min(expires, taken + 86400):
            continue
        image = media_url(entry.get("image_url"))
        cover = media_url(entry.get("cover_url")) or image
        video = media_url(entry.get("video_url")) or media_url(entry.get("download_video_url"))
        if video:
            return {"pk":key, "media_type":2, "video_url":video, "display_url":cover,
                    "has_audio":entry.get("has_audio") is True}
        # A preview is not a substitute for a movie or a missing soundtrack.
        if str(entry.get("media_type")) != "1" or not image or entry.get("video_url"):
            continue
        audio = media_url(entry.get("audio_url"))
        if not audio and any(entry.get(k) for k in
                             ("has_audio", "audio_url", "music_metadata", "story_music_stickers", "music")):
            return {"state":"missing_audio"}
        return {"pk":key, "display_url":image, "media_type":1, "audio_url":audio}
    return None


def lookup(target):
    parts = urlsplit(target)
    route = re.fullmatch(r"/stories/([a-z0-9._]{1,30})/([0-9]{6,25})/", parts.path)
    if parts.scheme != "https" or parts.netloc != "www.instagram.com" or not route:
        return {}
    name, key = route.groups()
    if not name.strip(".") or name == "highlights":
        return {}
    client = build_opener(NoRedirect())
    deadline = time.monotonic() + 22

    def read(path, payload=None):
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise TimeoutError()
        headers = {"Accept":"application/json", "User-Agent":"VidFetch/3.6 (Android)",
                   "Cache-Control":"no-cache"}
        data = None
        if payload is not None:
            headers["Content-Type"] = "application/json"
            data = json.dumps(payload).encode()
        request = Request(ORIGIN + path + name, data=data, headers=headers)
        with client.open(request, timeout=min(10, remaining)) as response:
            raw = response.read(MAX_BYTES + 1)
            if len(raw) > MAX_BYTES:
                raise ValueError("Response too large")
            return json.loads(raw)

    for attempt in range(2):
        if attempt:
            time.sleep(0.7)
        try:
            profile = read("/api/info/")
            if profile.get("code") != 1:
                return {"state":"unavailable" if profile.get("code") == 0 else "network"}
            account = profile["info"]
            if account["username"].lower() != name or account.get("is_private") is not False:
                return {"state":"private"}
            if account.get("isBlocked") is not False:
                return {"state":"network"}
            owner = str(account["pk"])
            if not re.fullmatch("[0-9]{1,25}", owner):
                return {}
            listing = read("/api/stories/", {"token":"", "pk":account["pk"],
                                           "storyRequestID":account["storyRequestID"]})
            if listing.get("code") != 1 or not isinstance(listing.get("data"),list):
                return {"state":"network"}
            product = match(listing["data"], owner, key, time.time())
            if product:
                return product
        except (TimeoutError, ConnectionError):
            if attempt:
                raise
    return {"state":"unavailable"}


if __name__ == "__main__":
    try:
        print(json.dumps(lookup(sys.argv[1])))
    except Exception:
        print('{"state":"network"}')
