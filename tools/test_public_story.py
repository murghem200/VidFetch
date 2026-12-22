"""Exercise public story selection without contacting any network service."""
import json
from pathlib import Path
import runpy
import time
from unittest.mock import MagicMock, patch

module = runpy.run_path(str(Path(__file__).resolve().parents[1] / "android/assets/public_story.py"))
lookup, match = module["lookup"], module["match"]
key, owner = "4000000000000000001", "123456"
url = "https://www.instagram.com/stories/demo/" + key + "/"
image = "https://p-w.insnoop.com/example"
video = "https://video.fbcdn.net/example.mp4"
audio = "https://scontent.cdninstagram.com/music.m4a"
now = int(time.time())
entry = dict(id=key+"_"+owner, owner_id=owner, media_type=1, taken_at=1000*(now-10), image_url=image)
movie = dict(entry, id=key, media_type=2, video_url=video, has_audio=True)
neighbor = dict(entry, id=str(int(key)+1))
assert match([entry], owner, key, now)["display_url"] == image
assert match([neighbor, movie], owner, key, now)["video_url"] == video
assert match([dict(entry, audio_url=audio)], owner, key, now)["audio_url"] == audio
assert match([dict(entry, video_url=video)], owner, key, now)["media_type"] == 2
assert match([dict(entry, music_metadata={"id":1})], owner, key, now)["state"] == "missing_audio"
assert match([dict(entry, audio_url="http://example.org/a")], owner, key, now)["state"] == "missing_audio"
for invalid in (neighbor, dict(entry, owner_id="654321"), dict(entry, media_type=2),
                dict(entry, expiring_at=now), dict(entry, taken_at=now-86400),
                dict(entry, image_url="https://p-w.insnoop.com.example.org/file"),
                dict(entry, image_url="https://example.org@a.cdninstagram.com/file"),
                dict(entry, image_url="https://img.cdninstagram.com/v/t51.82787-19/avatar.jpg")):
    assert match([invalid], owner, key, now) is None


def profile(private=False, blocked=False):
    return json.dumps(dict(code=1, info=dict(pk=owner, username="demo", is_private=private,
                                             isBlocked=blocked, storyRequestID="fixture"))).encode()


def listing(items):
    return json.dumps(dict(code=1, data=items)).encode()


with patch.dict(lookup.__globals__), patch("time.sleep"):
    client = MagicMock()
    lookup.__globals__["build_opener"] = lambda *args: client
    stream = client.open.return_value.__enter__.return_value.read
    stream.side_effect = [profile(True), profile(blocked=True), profile(), listing([entry]),
                          profile(), listing([neighbor]), profile(), listing([movie]),
                          profile(), listing([]), profile(), listing([neighbor])]
    assert lookup(url)["state"] == "private" and client.open.call_count == 1
    assert lookup(url)["state"] == "network" and client.open.call_count == 2
    assert lookup(url)["display_url"] == image
    assert lookup(url)["video_url"] == video
    assert lookup(url)["state"] == "unavailable"
    assert not lookup(url.replace("instagram.com", "instagram.com.example.org"))
    assert client.open.call_count == 12
    for call in client.open.call_args_list:
        req = call.args[0]
        assert req.full_url in ("https://insnoop.com/api/info/demo", "https://insnoop.com/api/stories/demo")
        assert key.encode() not in (req.data or b"") and not req.has_header("Cookie")
print("PASS still, movie, separate music, missing audio, ID, owner, expiry, hosts, private, block, retry, privacy")
