"""Maakt het app-icoon: een klembord met afvinklijst op een paars-blauwe achtergrond."""
from PIL import Image, ImageDraw, ImageFilter
import os, sys

S = 4
W = 432 * S
OUT = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/res"
SIZES = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}


def bg():
    im = Image.new("RGB", (W, W))
    a, b = (124, 140, 255), (74, 52, 190)
    px = im.load()
    for y in range(W):
        for x in range(W):
            t = (x + y) / (2 * W)
            px[x, y] = tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))
    glow = Image.new("L", (W, W), 0)
    ImageDraw.Draw(glow).ellipse((-W * 0.3, -W * 0.4, W * 0.7, W * 0.5), fill=60)
    glow = glow.filter(ImageFilter.GaussianBlur(W * 0.12))
    return Image.composite(Image.new("RGB", (W, W), (255, 255, 255)), im, glow)


def fg():
    m = Image.new("L", (W, W), 0)
    d = ImageDraw.Draw(m)
    u = 4 * S  # 1 dp
    # klembord
    x0, y0, x1, y1 = 33 * u, 30 * u, 75 * u, 82 * u
    d.rounded_rectangle((x0, y0, x1, y1), radius=7 * u, fill=255)
    # klem bovenaan (uitgespaard randje + klem)
    d.rounded_rectangle((44 * u, 25 * u, 64 * u, 35 * u), radius=3 * u, fill=0)
    d.rounded_rectangle((46 * u, 26.5 * u, 62 * u, 34 * u), radius=2.5 * u, fill=255)
    # drie regels: tekstbalk + vakje, eerste twee afgevinkt
    for i, checked in enumerate([True, True, False]):
        cy = 46 * u + i * 11 * u
        d.rounded_rectangle((39 * u, cy - 1.6 * u, 56 * u, cy + 1.6 * u), radius=1.6 * u, fill=0)
        bx0, by0, bx1, by1 = 61 * u, cy - 4 * u, 69 * u, cy + 4 * u
        d.rounded_rectangle((bx0, by0, bx1, by1), radius=2 * u, fill=0)
        if not checked:
            d.rounded_rectangle((bx0 + 1.6 * u, by0 + 1.6 * u, bx1 - 1.6 * u, by1 - 1.6 * u),
                                radius=1 * u, fill=255)
        else:
            d.line([(bx0 + 1.8 * u, cy), (bx0 + 3.6 * u, cy + 2.2 * u), (bx1 - 1.4 * u, cy - 2.6 * u)],
                   fill=255, width=int(1.6 * u), joint="curve")
    im = Image.new("RGBA", (W, W), (255, 255, 255, 0))
    im.putalpha(m)
    return im


b, f = bg(), fg()
for name, px in SIZES.items():
    d = os.path.join(OUT, "mipmap-" + name)
    os.makedirs(d, exist_ok=True)
    b.resize((px, px), Image.LANCZOS).save(os.path.join(d, "ic_launcher_bg.png"))
    f.resize((px, px), Image.LANCZOS).save(os.path.join(d, "ic_launcher_fg.png"))
# voorbeeld
prev = b.convert("RGBA")
prev.alpha_composite(f)
mask = Image.new("L", (W, W), 0)
ImageDraw.Draw(mask).ellipse((W * 0.08, W * 0.08, W * 0.92, W * 0.92), fill=255)
prev.putalpha(mask)
prev.resize((256, 256), Image.LANCZOS).save("/tmp/icon_preview.png")
