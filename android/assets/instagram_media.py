"""Keep image entries before yt-dlp filters video-less items. No login data."""
import json
import sys
from urllib.parse import urlsplit

from yt_dlp import YoutubeDL
from yt_dlp.extractor.instagram import InstagramIE, InstagramStoryIE, _pk_to_id


class Matched(Exception):
    pass


def public_media(url):
    parts = urlsplit(url)
    path = parts.path.strip('/').split('/')
    if parts.scheme != 'https' or parts.hostname != 'www.instagram.com':
        return None
    story = len(path) == 3 and path[0] == 'stories' and path[2].isdigit()
    if not story and not (len(path) == 2 and path[0] == 'p'):
        return None
    key = path[-1]

    class PhotoExtractor(InstagramStoryIE if story else InstagramIE):
        def _extract_product(self, product_info, *args, **kwargs):
            # Only return the exact story shared, never the surrounding feed.
            for entry in product_info if isinstance(product_info, list) else [product_info]:
                if not isinstance(entry, dict):
                    continue
                if story:
                    if key not in {str(entry.get(k, '')).split('_')[0] for k in ('pk', 'id')}:
                        continue
                else:
                    def matches(obj):
                        if key in (obj.get('code'), obj.get('shortcode')):
                            return True
                        raw = str(obj.get('pk') or obj.get('id', '')).split('_')[0]
                        return raw.isdecimal() and _pk_to_id(raw) == key
                    if not matches(entry) and not any(matches(x) for x in entry.get('carousel_media') or []):
                        continue
                fields = ('video_versions', 'video_url', 'image_versions2', 'display_url',
                          'display_resources', 'is_video', 'media_type', 'audio_url', 'has_audio',
                          'music_metadata', 'story_music_stickers')
                def compact(item):
                    return {field: item[field] for field in fields if field in item}
                selected = compact(entry)
                if entry.get('carousel_media'):
                    selected['carousel_media'] = [compact(child) for child in entry['carousel_media'][:35]]
                raise Matched(selected)
            return {}

    with YoutubeDL({'quiet': True, 'no_warnings': True, 'cachedir': False,
                    'socket_timeout': 9, 'retries': 0, 'noplaylist': True}, auto_init=False) as ydl:
        try:
            PhotoExtractor(ydl).extract(url)
        except Matched as match:
            return match.args[0]
    return None


if __name__ == '__main__':
    try:
        result = public_media(sys.argv[1])
        print(json.dumps(result or {}))
    except Exception:
        print('{}')
