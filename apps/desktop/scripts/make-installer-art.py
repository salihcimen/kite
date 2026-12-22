"""Draws the installer images into build/.

installerSidebar.bmp   164x314  welcome / finish page side panel
uninstallerSidebar.bmp 164x314  uninstaller side panel
installerHeader.bmp    150x57   top-right header image of the inner pages

Uses build/mark.png and build/wordmark.png (copies of assets/brand/png/mark-512.png and wordmark.png).
No text besides the wordmark, because the installer runs in English or Turkish.
Drawn 4x larger and scaled down with LANCZOS (anti-aliasing).
Run:  python scripts/make-installer-art.py
"""
import math
import os
import random

from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
BUILD = os.path.join(HERE, '..', 'build')
SS = 4  # supersampling

BG0 = (1, 10, 19)
BG1 = (10, 20, 40)
BG_HEADER = (10, 20, 40)  # same as MUI_BGCOLOR in installer.nsh (0A1428)
GOLD1 = (240, 230, 210)
GOLD2 = (200, 170, 110)
GOLD3 = (200, 155, 60)
GOLD4 = (120, 90, 40)
GOLD5 = (70, 55, 20)
TEAL = (10, 200, 185)

FONT_DIR = os.path.join(os.environ.get('WINDIR', r'C:\Windows'), 'Fonts')


def font(name, size):
    return ImageFont.truetype(os.path.join(FONT_DIR, name), size)


def lerp(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def vgradient(w, h, top, bottom):
    im = Image.new('RGB', (w, h))
    d = ImageDraw.Draw(im)
    for y in range(h):
        d.line([(0, y), (w, y)], fill=lerp(top, bottom, y / max(1, h - 1)))
    return im


def glow(size, center, radius, color, strength):
    """Soft radial glow layer (RGBA)."""
    layer = Image.new('RGBA', size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    cx, cy = center
    d.ellipse([cx - radius, cy - radius, cx + radius, cy + radius], fill=color + (int(255 * strength),))
    return layer.filter(ImageFilter.GaussianBlur(radius * 0.55))


def spaced(d, xy, text, fnt, fill, spacing, anchor_center=True):
    """Letter-spaced text (like League headings)."""
    widths = [d.textlength(ch, font=fnt) for ch in text]
    total = sum(widths) + spacing * (len(text) - 1)
    x, y = xy
    if anchor_center:
        x -= total / 2
    for ch, w in zip(text, widths):
        d.text((x, y), ch, font=fnt, fill=fill)
        x += w + spacing
    return total


def hex_ring(d, cx, cy, r, color, width):
    pts = [(cx + r * math.cos(math.radians(60 * i - 90)), cy + r * math.sin(math.radians(60 * i - 90))) for i in range(7)]
    d.line(pts, fill=color, width=width, joint='curve')


def diamond(d, cx, cy, r, fill=None, outline=None, width=1):
    pts = [(cx, cy - r), (cx + r, cy), (cx, cy + r), (cx - r, cy)]
    d.polygon(pts, fill=fill, outline=outline, width=width)


def ornament_rule(d, cx, y, half, s):
    """Gold line with a diamond in the middle."""
    for i in range(half):
        t = 1 - i / half
        c = lerp(BG1, GOLD4, t)
        d.point((cx - i, y), fill=c)
        d.point((cx + i, y), fill=c)
    d.line([(cx - half, y), (cx + half, y)], fill=None)
    diamond(d, cx, y, 4 * s, fill=BG0, outline=GOLD3, width=max(1, s))
    diamond(d, cx, y, 1.6 * s, fill=GOLD2)


def sidebar(subtitle_lines, accent):
    W, H = 164 * SS, 314 * SS
    im = vgradient(W, H, BG0, BG1).convert('RGBA')

    # background: soft teal and gold glows
    im.alpha_composite(glow((W, H), (W * 0.5, H * 0.34), W * 0.55, accent, 0.18))
    im.alpha_composite(glow((W, H), (W * 0.5, H * 1.05), W * 0.9, GOLD4, 0.35))

    # fine texture: random star dust
    rnd = random.Random(7)
    dust = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    dd = ImageDraw.Draw(dust)
    for _ in range(70):
        x, y = rnd.uniform(0, W), rnd.uniform(0, H)
        r = rnd.uniform(0.6, 1.8) * SS
        a = int(rnd.uniform(40, 130))
        dd.ellipse([x - r, y - r, x + r, y + r], fill=GOLD2 + (a,))
    im.alpha_composite(dust.filter(ImageFilter.GaussianBlur(SS * 0.6)))

    d = ImageDraw.Draw(im)
    cx, cy = W / 2, H * 0.33

    # hexagon rings around the mark
    rings = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rings)
    hex_ring(rd, cx, cy, 62 * SS, GOLD5 + (255,), 1 * SS)
    hex_ring(rd, cx, cy, 54 * SS, GOLD4 + (255,), 1 * SS)
    rd.ellipse([cx - 44 * SS, cy - 44 * SS, cx + 44 * SS, cy + 44 * SS], outline=GOLD3 + (255,), width=int(1.5 * SS))
    rd.ellipse([cx - 40 * SS, cy - 40 * SS, cx + 40 * SS, cy + 40 * SS], outline=GOLD5 + (255,), width=1 * SS)
    for i in range(6):  # small diamonds on the ring
        a = math.radians(60 * i - 90)
        diamond(rd, cx + 54 * SS * math.cos(a), cy + 54 * SS * math.sin(a), 3 * SS, fill=BG0 + (255,), outline=GOLD3 + (255,), width=SS)
    im.alpha_composite(rings)

    # Kite mark (from branding/kite, copied to build/mark.png)
    icon = Image.open(os.path.join(BUILD, 'mark.png')).convert('RGBA')
    isz = int(70 * SS)
    icon = icon.resize((isz, isz), Image.LANCZOS)
    im.alpha_composite(glow((W, H), (cx, cy), 30 * SS, accent, 0.35))
    im.alpha_composite(icon, (int(cx - isz / 2), int(cy - isz / 2)))

    # title
    d = ImageDraw.Draw(im)
    title = font('constanb.ttf', 19 * SS)
    ty = H * 0.555
    paste_wordmark(im, cx, ty + 12 * SS, 20 * SS)
    ornament_rule(d, cx, ty + 53 * SS, 52 * SS, SS)

    sub = font('segoeui.ttf', int(9.5 * SS))
    for i, line in enumerate(subtitle_lines):
        spaced(d, (cx, ty + 64 * SS + i * 14 * SS), line, sub, GOLD2, 0.6 * SS)

    # border: thin gold line on the right, corner ornaments
    d.line([(W - SS, 0), (W - SS, H)], fill=GOLD4, width=SS)
    d.rectangle([3 * SS, 3 * SS, W - 4 * SS, H - 4 * SS], outline=GOLD5, width=SS)
    for (x, y, sx, sy) in [(3, 3, 1, 1), (160, 3, -1, 1), (3, 310, 1, -1), (160, 310, -1, -1)]:
        x, y = x * SS, y * SS
        d.line([(x, y), (x + 16 * SS * sx, y)], fill=GOLD3, width=int(1.5 * SS))
        d.line([(x, y), (x, y + 16 * SS * sy)], fill=GOLD3, width=int(1.5 * SS))

    return im.convert('RGB').resize((164, 314), Image.LANCZOS)


def wordmark(height):
    wm = Image.open(os.path.join(BUILD, 'wordmark.png')).convert('RGBA')
    bbox = wm.getbbox()
    wm = wm.crop(bbox)
    return wm.resize((int(wm.width * height / wm.height), int(height)), Image.LANCZOS)


def paste_wordmark(im, cx, cy, height):
    wm = wordmark(height)
    im.alpha_composite(wm, (int(cx - wm.width / 2), int(cy - wm.height / 2)))


def header():
    W, H = 150 * SS, 57 * SS
    im = Image.new('RGBA', (W, H), BG_HEADER + (255,))
    im.alpha_composite(glow((W, H), (W * 0.78, H * 0.5), H * 0.9, TEAL, 0.16))
    d = ImageDraw.Draw(im)
    icon = Image.open(os.path.join(BUILD, 'mark.png')).convert('RGBA')
    isz = 44 * SS
    icon = icon.resize((isz, isz), Image.LANCZOS)
    ix, iy = W - isz - 8 * SS, (H - isz) // 2
    im.alpha_composite(icon, (ix, iy))
    wm = wordmark(14 * SS)
    im.alpha_composite(wm, (ix - 6 * SS - wm.width, (H - wm.height) // 2))
    return im.convert('RGB').resize((150, 57), Image.LANCZOS)


if __name__ == '__main__':
    sidebar([], TEAL).save(os.path.join(BUILD, 'installerSidebar.bmp'))
    sidebar([], (232, 64, 87)).save(os.path.join(BUILD, 'uninstallerSidebar.bmp'))
    header().save(os.path.join(BUILD, 'installerHeader.bmp'))
    print('ok')
