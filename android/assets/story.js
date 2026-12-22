// Evaluated only on the requested Instagram story. Returns one media descriptor or a state.
(function inspectStory(id, manual) {
    "use strict";
    const route = /^\/stories\/[A-Za-z0-9._]{1,30}\/(\d{6,25})(?:_\d+)?\/?$/.exec(location.pathname);
    if (location.origin !== "https://www.instagram.com" || !route || route[1] !== id) return "moved";
    if (document.querySelector('input[type=password],form[action*="/accounts/login"]')) return "login";
    function allowed(value) {
        if (typeof value !== "string" || value.length > 8192) return false;
        try {
            const url = new URL(value);
            return url.protocol === "https:" && !url.username && !url.password && !url.port &&
                /\.(cdninstagram\.com|fbcdn\.net|instagram\.com)$/i.test(url.hostname) &&
                !/profile_pic|t51\.2885-19|t51\.82787-19/i.test(value);
        } catch (_) { return false; }
    }
    function best(list) {
        if (!Array.isArray(list)) return "";
        let result = "", area = -1;
        for (const v of list) {
            if (!v) continue;
            const size = (v.width || v.config_width || 0) * (v.height || v.config_height || 0);
            const url = v.url || v.src;
            if (size > area && allowed(url)) { result = url; area = size; }
        }
        return result;
    }
    function fromJSON(text) {
        if (!text.includes(id) || text.length > 6000000) return null;
        // JSON.parse would silently round numeric Instagram IDs beyond 2^53.
        const data = JSON.parse(text.replace(/("(?:pk|pk_id|id|media_id)"\s*:\s*)(\d{16,25})(?=\s*[,}])/g, '$1"$2"'));
        const stack = [data];
        for (let n = 0; n < 65000 && stack.length; n++) {
            const node = stack.pop();
            if (!node || typeof node !== "object") continue;
            if ([node.pk, node.id, node.pk_id, node.media_id].some(v => String(v).split('_')[0] === id)) {
                const video = best(node.video_versions) || best(node.video_resources) || node.video_url;
                const pic = best(node.image_versions2 && node.image_versions2.candidates) ||
                            best(node.display_resources) || node.display_url;
                if (allowed(video)) return ["VIDEO", video, allowed(pic) ? pic : ""];
                if (node.is_video || Number(node.media_type) === 2 || node.video_dash_manifest) {
                    state.videoOnly = true;
                    continue;
                }
                if (allowed(pic)) return ["IMG", pic, ""];
            }
            for (const value of Object.values(node)) if (value && typeof value === "object") stack.push(value);
        }
        return null;
    }
    // A page-local cache avoids repeated network requests while waiting for the viewer.
    const key = "__vidFetchStoryV34";
    let state = window[key];
    if (!state || state.id !== id) state = window[key] = {id, seen: new WeakSet()};
    if (state.result) return state.result;
    for (const script of document.querySelectorAll('script[type="application/json"],script[type="application/ld+json"]')) {
        if (state.seen.has(script)) continue;
        state.seen.add(script);
        try {
            const result = fromJSON(script.textContent);
            if (result) return result;
        } catch (_) {}
    }
    const signIn = document.querySelector('a[href^="/accounts/login"],a[href^="https://www.instagram.com/accounts/login"]');
    if (signIn && !document.querySelector("video")) return "login";
    // Use the browser's ordinary same-origin session. Never read cookies or login fields.
    if (!state.started && typeof fetch === "function") {
        state.started = true;
        fetch("/api/v1/media/" + id + "/info/", {credentials:"same-origin", redirect:"error", cache:"no-store"})
            .then(r => r.ok && (r.headers.get("content-type") || "").includes("json") ? r.text() : "")
            .then(text => {state.result = fromJSON(text);}).catch(() => {});
    }
    const visible = [];
    for (const el of document.querySelectorAll("video,img,div[style*='background-image']")) {
        const r = el.getBoundingClientRect(), style = getComputedStyle(el);
        const w = Math.min(r.right,innerWidth) - Math.max(0,r.left);
        const h = Math.min(r.bottom,innerHeight) - Math.max(0,r.top);
        if (style.visibility === "hidden" || style.opacity === "0" || w < innerWidth * 0.43 ||
            h < innerHeight * 0.40 || r.left > innerWidth / 2 || r.right < innerWidth / 2 ||
            w * h < r.width * r.height * 0.5 || el.closest('a[href*="/accounts/"]')) continue;
        let url = el.currentSrc || el.src || "";
        if (el.tagName === "DIV") url = style.backgroundImage.replace(/^url\(["']?|["']?\)$/g,"");
        if (el.srcset) url = best(el.srcset.split(",").map(item => {
            const [src,width] = item.trim().split(/\s+/);
            return {src,width:parseInt(width) || 0,height:1};
        })) || url;
        const video = el.tagName === "VIDEO";
        if (!allowed(url)) {
            if (video) visible.push({video,area:w*h});
            continue;
        }
        const cache = new URL(url).searchParams.get("ig_cache_key");
        let mediaId = "";
        try { if (cache) mediaId = atob(cache.split(".")[0]).split("_")[0]; } catch (_) {}
        if (/^\d+$/.test(mediaId) && mediaId !== id) continue;
        visible.push({video,url,area:w*h,exact:mediaId === id});
    }
    visible.sort((a,b) => b.video-a.video || b.area-a.area);
    const x = visible[0];
    // A blob-only video must never turn into its poster. Unidentified visible media
    // require an explicit tap while the requested story is still on screen.
    if (!x || !x.url || (state.videoOnly && !x.video) || (!x.exact && !manual)) return "waiting";
    return [x.video ? "VIDEO" : "IMG", x.url, ""];
})
