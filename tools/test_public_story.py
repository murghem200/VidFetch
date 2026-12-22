"""Offline public listing checks. No accounts, external requests or real story IDs."""
import base64
import json
from pathlib import Path
import runpy
from unittest.mock import patch
import time

module = runpy.run_path(str(Path(__file__).resolve().parents[1] / "android/assets/public_story.py"))
lookup, match = module["lookup"], module["match"]
key = "4000000000000000001"
url = "https://www.instagram.com/stories/demo/" + key + "/"
image = "https://scontent.cdninstagram.com/example.jpg"
video = "https://video.fbcdn.net/example.mp4"
now = int(time.time())
owner = "123456"
entry = dict(id=key+"_"+owner, owner_id=owner, type="image", taken_at=now-10,
             expiring_at=now+300, url=base64.b64encode(image.encode()).decode())
movie = dict(entry, type="video", url=video, thumbnailUrl=entry["url"])
assert match([entry], owner, key, now)["display_url"] == image
assert match([movie], owner, key, now)["video_url"] == video
for invalid in (dict(entry, id=str(int(key)+1)), dict(entry, owner_id="654321"),
                dict(entry, expiring_at=now), dict(entry, type="unknown"),
                dict(entry, url="https://cdninstagram.com.example.org/file"),
                dict(entry, url="https://example.org@a.cdninstagram.com/file"),
                dict(entry, url="https://img.cdninstagram.com/v/t51.82787-19/avatar.jpg")):
    assert match([invalid], owner, key, now) is None

def page(private, items):
    profile = json.dumps(dict(id=owner, username="demo", isPrivate=private))
    return (f"""<meta name="csrf-token" content="fixture"><article v-bind:user-info-prop='{profile}'
    v-bind:last-stories-prop='{json.dumps(items)}' need-to-parse-user-last-stories-prop="1"></article>""").encode()

with patch.dict(lookup.__globals__):
    from unittest.mock import MagicMock
    client = MagicMock()
    lookup.__globals__["build_opener"] = lambda *args: client
    stream = client.open.return_value.__enter__.return_value.read
    stream.side_effect = [page(True, []), page(False, [entry]), page(False, []),
                          json.dumps({"lastStories":[movie]}).encode()]
    assert lookup(url)["state"] == "private" and client.open.call_count == 1
    assert lookup(url)["display_url"] == image
    assert lookup(url)["video_url"] == video
    assert not lookup(url.replace("instagram.com", "instagram.com.example.org"))
    for call in client.open.call_args_list:
        req = call.args[0]
        assert req.full_url.startswith("https://storynavigation.com/")
        assert key not in req.full_url and key.encode() not in (req.data or b"")
print("PASS public image, video, exact item, owner, expiry, URL rules, private profile, form and data minimization")
