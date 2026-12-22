"""Resolve one current public story from an anonymous public profile listing."""
import base64
import json
import re
import sys
import time
import socket
from http.client import HTTPSConnection
from urllib.request import HTTPSHandler
from html.parser import HTMLParser
from http.cookiejar import CookieJar
from urllib.parse import urlsplit
from urllib.request import HTTPRedirectHandler, HTTPCookieProcessor, Request, build_opener

ORIGIN = "https://storynavigation.com"


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


# Last known public provider addresses, verified on 2026-12-22. Used only for a
# failed hostname lookup. TLS must still authenticate storynavigation.com.
PROVIDER_ADDRESSES = ("104.26.8.103", "104.26.9.103", "172.67.72.154")


class ListingConnection(HTTPSConnection):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, **kwargs)
        self._create_connection = self.connect_provider

    @staticmethod
    def connect_provider(address, timeout, source):
        # Keep the HTTPS hostname, SNI and certificate verification unchanged.
        try:
            return socket.create_connection(address, timeout, source)
        except socket.gaierror:
            if address != ("storynavigation.com", 443):
                raise
            for ip in PROVIDER_ADDRESSES:
                try:
                    return socket.create_connection((ip, 443), min(4, timeout), source)
                except OSError:
                    continue
            raise


class ListingHTTPS(HTTPSHandler):
    def https_open(self, request):
        return self.do_open(ListingConnection, request, context=self._context)


class Listing(HTMLParser):
    def __init__(self):
        super().__init__()
        self.form = ""
        self.fields = {}

    def handle_starttag(self, tag, attrs):
        fields = dict(attrs)
        if tag == "meta" and fields.get("name") == "csrf-token":
            self.form = fields.get("content")
        if "v-bind:last-stories-prop" in fields:
            self.fields = fields


def media_url(value):
    if not isinstance(value, str) or not 1 <= len(value) <= 12000:
        return None
    if not value.startswith("https://"):
        value = base64.b64decode(value, validate=True).decode("utf-8")
    parts = urlsplit(value)
    if (parts.scheme != "https" or parts.username is not None or parts.port is not None
            or not (parts.hostname or "").endswith((".cdninstagram.com", ".fbcdn.net"))
            or re.search(r"[\s\\\x00-\x1f]|profile_pic|t51\.\d+-19/", value)):
        return None
    return value


def match(items, owner, key, now):
    for entry in items or ():
        if not isinstance(entry, dict):
            continue
        raw = str(entry.get("id", ""))
        if raw not in (key, key + "_" + owner) or str(entry.get("owner_id", owner)) != owner:
            continue
        if int(entry.get("expiring_at") or 0) <= now or int(entry.get("taken_at") or 0) > now + 300:
            continue
        kind = entry.get("type")
        if kind not in ("image", "video"):
            continue
        url = media_url(entry.get("url"))
        if not url:
            continue
        if kind == "image":
            return {"pk": key, "display_url": url, "media_type": 1}
        result = {"pk": key, "video_url": url, "media_type": 2}
        try:
            result["display_url"] = media_url(entry.get("thumbnailUrl")) or ""
        except (ValueError, UnicodeError):
            pass
        return result
    return None


def lookup(target):
    parts = urlsplit(target)
    route = re.fullmatch(r"/stories/([a-z0-9._]{1,30})/([0-9]{6,25})/", parts.path)
    if parts.scheme != "https" or parts.netloc != "www.instagram.com" or not route:
        return {}
    username, key = route.groups()
    if username in (".", "..", "highlights"):
        return {}
    # New, memory-only form session. No Instagram account, WebView or system cookies.
    page = ORIGIN + "/user/" + username
    client = build_opener(NoRedirect(), ListingHTTPS(), HTTPCookieProcessor(CookieJar()))
    listing = Listing()

    def read(path, data=None):
        headers = {"User-Agent": "VidFetch/3.5 (Android)"}
        if data is not None:
            if not listing.form:
                raise ValueError("Form missing")
            headers.update({"Accept": "application/json", "Content-Type": "application/json",
                            "Referer": page, "X-CSRF-TOKEN": listing.form})
            data = json.dumps(data).encode()
        with client.open(Request(path, data=data, headers=headers), timeout=14) as response:
            raw = response.read(2500001)
            if len(raw) > 2500000:
                raise ValueError("Response too large")
            return raw.decode("utf-8") if data is None else json.loads(raw)

    listing.feed(read(page))
    fields = listing.fields
    profile = json.loads(fields.get("v-bind:user-info-prop") or "null")
    if not profile and fields.get("need-to-parse-user-info-prop"):
        result = read(ORIGIN + "/get-user-profile", {"userName": username})
        if not result.get("found") or result.get("isPrivate"):
            return {"state": "unavailable"}
        profile = result.get("accountInfo")
    if not isinstance(profile, dict) or profile.get("username", "").lower() != username:
        return {"state": "unavailable"}
    if profile.get("isPrivate") not in (False, 0):
        return {"state": "private"}
    owner = str(profile.get("id", ""))
    if not re.fullmatch("[0-9]{1,25}", owner):
        return {}
    media = match(json.loads(fields.get("v-bind:last-stories-prop") or "[]"), owner, key, time.time())
    if not media and fields.get("need-to-parse-user-last-stories-prop"):
        response = read(ORIGIN + "/get-user-last-stories",
                        {"userName": username, "isPrivate": False, "instagramUserId": profile["id"]})
        media = match(response.get("lastStories"), owner, key, time.time())
    return media or {"state": "unavailable"}


if __name__ == "__main__":
    try:
        print(json.dumps(lookup(sys.argv[1])))
    except Exception:
        print('{"state":"network"}')
