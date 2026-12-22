#!/usr/bin/env python3
"""Generate Tech Career Studio store + launcher assets with PIL (no rsvg).

Icon approximates source icon.svg: royal burgundy #3d1226 rounded square,
gold #c9a24b crown outline, gold dot below. Outputs:
  store-assets/icon-512.png, icon-maskable-512.png,
  feature-graphic-1024x500.png, screenshot-1..4-1080x1920.png
  (screenshots are labelled preview mockups — replace with real device
  captures of the signed build before production)
  www/icon-192.png, icon-512.png, icon-maskable-512.png
  android mipmaps + splash (royal burgundy), and base64 text mirrors in
  android/assets-src/*.png.b64 so a text-only GitHub push still builds.
"""
import base64
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.expanduser("~/workspace/tcs-app-play")
BURGUNDY = (61, 18, 38)       # #3d1226
BURGUNDY_DARK = (43, 15, 28)  # #2b0f1c
WINE = (122, 31, 61)
GOLD = (201, 162, 75)         # #c9a24b
GOLD_LIGHT = (242, 198, 109)  # #f2c66d
CREAM = (247, 239, 221)       # #f7efdd
INK = (43, 15, 28)
WHITE = (255, 255, 255)


def font(sz, bold=True, serif=False):
    names = []
    if serif:
        names.append("/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf" if bold
                     else "/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf")
    names.append("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf" if bold
                 else "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf")
    for p in names:
        if os.path.exists(p):
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()


def draw_crown(d, cx, cy, w, color=GOLD, width=None):
    """Crown outline from icon.svg geometry, centred at (cx, cy), width w."""
    # svg points (512 box): (104,356)(76,168)(194,250)(256,112)(318,250)(436,168)(408,356)
    pts_svg = [(104, 356), (76, 168), (194, 250), (256, 112), (318, 250), (436, 168), (408, 356)]
    scale = w / 360.0  # svg crown spans x 76..436
    ox, oy = cx - 256 * scale, cy - 234 * scale  # svg crown centre ~ (256, 234)
    pts = [(ox + x * scale, oy + y * scale) for x, y in pts_svg]
    lw = width or max(3, int(30 * scale))
    d.line(pts + [pts[0]], fill=color, width=lw, joint="curve")
    # base line 86..426 at y=356 and dot at (256,402) r=22
    d.line([(ox + 86 * scale, oy + 356 * scale), (ox + 426 * scale, oy + 356 * scale)],
           fill=color, width=lw)
    r = 22 * scale
    d.ellipse([cx - r, oy + 402 * scale - r, cx + r, oy + 402 * scale + r], fill=color)
    # jewel dots on crown tips
    for x, y in [(76, 168), (256, 112), (436, 168)]:
        jr = max(3, int(13 * scale))
        px, py = ox + x * scale, oy + y * scale
        d.ellipse([px - jr, py - jr, px + jr, py + jr], fill=GOLD_LIGHT)


def draw_icon(size, maskable=False):
    ss = 4
    im = Image.new("RGB", (size * ss, size * ss), BURGUNDY)
    d = ImageDraw.Draw(im)
    S = size * ss
    # subtle vertical wine gradient
    for y in range(S):
        t = y / S
        d.line([(0, y), (S, y)], fill=tuple(int(BURGUNDY[i] + (WINE[i] - BURGUNDY[i]) * 0.35 * (1 - t))
                                            for i in range(3)))
    inset = int(S * (0.10 if maskable else 0.055))
    d.rounded_rectangle([inset, inset, S - inset, S - inset], radius=int(S * 0.16),
                        outline=GOLD, width=max(4, int(S * 0.012)))
    crown_w = S * (0.52 if maskable else 0.66)
    draw_crown(d, S // 2, int(S * 0.47), crown_w)
    return im.resize((size, size), Image.LANCZOS)


def feature_graphic():
    im = Image.new("RGB", (1024, 500), BURGUNDY_DARK)
    d = ImageDraw.Draw(im)
    for x in range(1024):
        t = x / 1024
        d.line([(x, 0), (x, 500)],
               fill=tuple(int(BURGUNDY_DARK[i] + (WINE[i] - BURGUNDY_DARK[i]) * t * 0.8) for i in range(3)))
    d.rectangle([14, 14, 1010, 486], outline=GOLD, width=3)
    im.paste(draw_icon(300), (56, 100))
    d = ImageDraw.Draw(im)
    d.text((392, 92), "Tech Career", font=font(66, serif=True), fill=CREAM)
    d.text((392, 166), "Studio", font=font(66, serif=True), fill=CREAM)
    d.text((394, 256), "Learn. Build. Launch.", font=font(38), fill=GOLD_LIGHT)
    d.text((394, 322), "24 courses · Recorded online courses", font=font(29, bold=False), fill=WHITE)
    d.text((394, 364), "Batches · Certificates · TCS AI · Salem", font=font(29, bold=False), fill=WHITE)
    return im


SCREENS = [
    ("Your career,\nroyally built.",
     ["24 courses — Python to GenAI", "Admission / Enquiry", "Our team & Salem centre"],
     ["Fees discussed personally", "No fake job guarantee"]),
    ("Recorded online\ncourses",
     ["10 courses, watch in-app only", "Free preview lessons", "Assessment after watching"],
     ["Certificate to registered email", "No download — watch in app"]),
    ("My batch,\nall in one place",
     ["Batches & attendance", "Assignments", "Student ID card"],
     ["Notices & support chat", "Email + password login"]),
    ("Certificates\n& TCS AI",
     ["Request certificate", "Download after admin grant", "Verify certificate"],
     ["TCS AI assistant — ask anything", "Tanglish · Tamil · English"]),
]


def screenshot(title, cards, rows):
    im = Image.new("RGB", (1080, 1920), BURGUNDY_DARK)
    d = ImageDraw.Draw(im)
    for y in range(1920):
        t = y / 1920
        d.line([(0, y), (1080, y)],
               fill=tuple(int(BURGUNDY_DARK[i] + (BURGUNDY[i] - BURGUNDY_DARK[i]) * t) for i in range(3)))
    d.rounded_rectangle([54, 54, 1026, 1866], radius=56, fill=CREAM, outline=GOLD, width=4)
    im.paste(draw_icon(132), (92, 104))
    d = ImageDraw.Draw(im)
    d.text((252, 122), "Tech Career Studio", font=font(50, serif=True), fill=INK)
    d.text((254, 188), "Salem · Learn. Build. Launch.", font=font(30, bold=False), fill=(110, 84, 92))
    # preview-mockup label (honest: not a real capture)
    d.rounded_rectangle([92, 272, 560, 330], radius=29, fill=BURGUNDY)
    d.text((118, 284), "PREVIEW MOCKUP", font=font(30), fill=GOLD_LIGHT)
    y = 392
    for line in title.split("\n"):
        d.text((92, y), line, font=font(78, serif=True), fill=INK)
        y += 96
    y += 36
    for c in cards:
        d.rounded_rectangle([92, y, 988, y + 158], radius=34, fill=WHITE, outline=(222, 205, 170), width=3)
        d.ellipse([132, y + 49, 192, y + 109], fill=GOLD)
        draw_crown(d, 162, y + 76, 44, color=BURGUNDY, width=5)
        d.text((226, y + 52), c, font=font(42), fill=INK)
        y += 190
    y += 26
    for r in rows:
        d.text((112, y), "✓  " + r, font=font(40, bold=False), fill=WINE)
        y += 72
    d.rounded_rectangle([92, 1712, 988, 1804], radius=46, fill=BURGUNDY)
    label = "Preview — real capture before production"
    f = font(32)
    bb = d.textbbox((0, 0), label, font=f)
    d.text(((1080 - (bb[2] - bb[0])) / 2, 1740), label, font=f, fill=CREAM)
    return im


def save_b64(path, b64_dir):
    data = base64.b64encode(open(path, "rb").read()).decode("ascii")
    out = os.path.join(b64_dir, os.path.basename(path) + ".b64")
    with open(out, "w", encoding="ascii") as fh:
        fh.write("\n".join(data[i:i + 76] for i in range(0, len(data), 76)) + "\n")
    return out


def main():
    store = os.path.join(ROOT, "store-assets")
    www = os.path.join(ROOT, "www")
    b64_dir = os.path.join(ROOT, "android", "assets-src")
    for p in (store, www, b64_dir):
        os.makedirs(p, exist_ok=True)

    icon = draw_icon(512)
    maskable = draw_icon(512, maskable=True)
    made = []
    for path, img in [
        (os.path.join(store, "icon-512.png"), icon),
        (os.path.join(store, "icon-maskable-512.png"), maskable),
        (os.path.join(www, "icon-512.png"), icon),
        (os.path.join(www, "icon-maskable-512.png"), maskable),
        (os.path.join(www, "icon-192.png"), draw_icon(192)),
        (os.path.join(store, "feature-graphic-1024x500.png"), feature_graphic()),
    ]:
        img.save(path)
        made.append(path)
    for i, (title, cards, rows) in enumerate(SCREENS, 1):
        path = os.path.join(store, f"screenshot-{i}-1080x1920.png")
        screenshot(title, cards, rows).save(path)
        made.append(path)

    # launcher mipmaps + splash, royal burgundy
    for dn, sz in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        ddir = os.path.join(ROOT, f"android/app/src/main/res/mipmap-{dn}")
        os.makedirs(ddir, exist_ok=True)
        draw_icon(sz).save(os.path.join(ddir, "ic_launcher.png"))
        draw_icon(sz).save(os.path.join(ddir, "ic_launcher_round.png"))
        draw_icon(int(sz * 2.25), maskable=True).save(os.path.join(ddir, "ic_launcher_foreground.png"))
    for dn, sz in [("mdpi", 320), ("hdpi", 480), ("xhdpi", 720), ("xxhdpi", 960), ("xxxhdpi", 1280)]:
        for orient in ("port", "land"):
            ddir = os.path.join(ROOT, f"android/app/src/main/res/drawable-{orient}-{dn}")
            os.makedirs(ddir, exist_ok=True)
            w, h = (sz, int(sz * 1.78)) if orient == "port" else (int(sz * 1.78), sz)
            im = Image.new("RGB", (w, h), BURGUNDY)
            ic = draw_icon(min(w, h) // 2)
            im.paste(ic, ((w - ic.width) // 2, (h - ic.height) // 2))
            im.save(os.path.join(ddir, "splash.png"))
    splash_dir = os.path.join(ROOT, "android/app/src/main/res/drawable")
    os.makedirs(splash_dir, exist_ok=True)
    splash = Image.new("RGB", (1080, 1920), BURGUNDY)
    splash.paste(icon.resize((640, 640)), (220, 560))
    splash.save(os.path.join(splash_dir, "splash.png"))

    for name in ("icon-512.png", "icon-maskable-512.png", "feature-graphic-1024x500.png",
                 "screenshot-1-1080x1920.png", "screenshot-2-1080x1920.png",
                 "screenshot-3-1080x1920.png", "screenshot-4-1080x1920.png"):
        save_b64(os.path.join(store, name), b64_dir)
    print("assets built:")
    for p in made:
        print(" ", os.path.relpath(p, ROOT), os.path.getsize(p), "bytes")


if __name__ == "__main__":
    main()
