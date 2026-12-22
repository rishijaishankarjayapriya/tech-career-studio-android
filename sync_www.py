#!/usr/bin/env python3
"""Sync packaged www/ from latest Tech Career Studio app source.

Source of truth: ~/workspace/tech-career-studio-app/
(live at https://rishijaishankarjayapriya.github.io/tech-career-studio-app/)

Packaged-copy-only changes (web source untouched):
1) Privacy link injected above the crown dock (Play requires a reachable
   privacy policy; source index.html has no privacy.html link).
2) Service-worker unregister guard in the native shell (the PWA service
   worker must not fight Capacitor asset serving). sw.js is NOT packaged.
3) Manifest icons rewritten to packaged PNG icons (192/512/maskable).
Copies index.html, assets/, icon.svg, manifest and privacy.html
(source privacy.html if present, else the bundled repo-root privacy.html).
Team-photo JPGs in www/assets/ are also written as base64 text to
android/assets-src/assets-*.jpg.b64 so a text-only GitHub push still
builds (the workflow materializes them back into www/assets/).
Run build_assets.py first if www/icon-*.png do not exist yet.
"""
import base64
import json
import os
import shutil
import sys

ROOT = os.path.expanduser("~/workspace/tcs-app-play")
SRC = os.path.expanduser("~/workspace/tech-career-studio-app")
WWW = os.path.join(ROOT, "www")

PRIVACY_LINK = (
    '<a href="privacy.html" style="position:fixed;left:10px;'
    'bottom:calc(104px + env(safe-area-inset-bottom));z-index:60;'
    'font-size:11px;color:#3d1226;background:rgba(247,239,221,.94);'
    'border:1px solid #c9a24b;padding:4px 9px;border-radius:999px;'
    'text-decoration:none">Privacy</a>'
)
SW_GUARD = (
    "<script>if(window.Capacitor&&navigator.serviceWorker){"
    "navigator.serviceWorker.getRegistrations().then(rs=>rs.forEach(r=>r.unregister()))}"
    "</script>"
)


def inject_before_body_end(html: str, snippet: str) -> str:
    if "</body>" not in html:
        sys.exit("ERROR: no </body> in source index.html; refusing to sync")
    head, tail = html.rsplit("</body>", 1)
    return head + snippet + "</body>" + tail


def main() -> None:
    os.makedirs(WWW, exist_ok=True)
    html = open(os.path.join(SRC, "index.html"), encoding="utf-8").read()
    if "privacy.html" not in html:
        html = inject_before_body_end(html, PRIVACY_LINK)
    if "getRegistrations" not in html:
        html = inject_before_body_end(html, SW_GUARD)
    with open(os.path.join(WWW, "index.html"), "w", encoding="utf-8") as f:
        f.write(html)

    src_privacy = os.path.join(SRC, "privacy.html")
    privacy_from = src_privacy if os.path.exists(src_privacy) else os.path.join(ROOT, "privacy.html")
    shutil.copy(privacy_from, os.path.join(WWW, "privacy.html"))
    shutil.copy(os.path.join(SRC, "icon.svg"), os.path.join(WWW, "icon.svg"))

    src_assets = os.path.join(SRC, "assets")
    www_assets = os.path.join(WWW, "assets")
    if os.path.isdir(www_assets):
        shutil.rmtree(www_assets)
    b64_dir = os.path.join(ROOT, "android", "assets-src")
    os.makedirs(b64_dir, exist_ok=True)
    copied = []
    if os.path.isdir(src_assets):
        shutil.copytree(src_assets, www_assets)
        for name in sorted(os.listdir(www_assets)):
            path = os.path.join(www_assets, name)
            if os.path.isfile(path):
                copied.append(name)
                with open(path, "rb") as fh:
                    data = base64.b64encode(fh.read()).decode("ascii")
                with open(os.path.join(b64_dir, f"assets-{name}.b64"), "w", encoding="ascii") as fh:
                    fh.write("\n".join(data[i:i + 76] for i in range(0, len(data), 76)) + "\n")

    man = json.load(open(os.path.join(SRC, "manifest.webmanifest"), encoding="utf-8"))
    man["icons"] = [
        {"src": "icon-192.png", "sizes": "192x192", "type": "image/png", "purpose": "any"},
        {"src": "icon-512.png", "sizes": "512x512", "type": "image/png", "purpose": "any"},
        {"src": "icon-maskable-512.png", "sizes": "512x512", "type": "image/png", "purpose": "maskable"},
    ]
    with open(os.path.join(WWW, "manifest.webmanifest"), "w", encoding="utf-8") as f:
        json.dump(man, f, indent=1)

    for icon in ("icon-192.png", "icon-512.png", "icon-maskable-512.png"):
        if not os.path.exists(os.path.join(WWW, icon)):
            sys.exit(f"ERROR: packaged icon missing: www/{icon} (run build_assets.py)")
    if os.path.exists(os.path.join(WWW, "sw.js")):
        os.remove(os.path.join(WWW, "sw.js"))
    print(f"synced www/index.html ({len(html.encode('utf-8'))} bytes) from {SRC}")
    print(f"privacy from {privacy_from}; assets copied: {', '.join(copied) or 'none'}")


if __name__ == "__main__":
    main()
