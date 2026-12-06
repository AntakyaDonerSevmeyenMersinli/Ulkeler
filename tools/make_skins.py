"""Ulke askerleri, liderler ve orgut uyeleri icin 64x64 Minecraft skin'leri uretir.
Kullanim: python3 tools/make_skins.py   (Pillow gerekir)"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "ulkeler", "textures", "entity")

COUNTRY = {  # id: ana renk (WorldModel.ROSTER ile ayni sirada)
    "demirkale": (104, 112, 122),
    "altinkrallik": (214, 170, 40),
    "kizilkonfederasyon": (156, 30, 30),
    "ozgurovalar": (72, 150, 52),
    "karakartal": (92, 94, 108),
    "kutsalvaha": (30, 140, 152),
    "mavitaht": (46, 86, 190),
    "zumrutkrallik": (30, 150, 84),
    "bakirkrallik": (200, 110, 44),
}
SKIN = [(232, 190, 156), (186, 138, 98), (118, 80, 56)]
HAIR = [(60, 40, 22), (22, 22, 24), (150, 100, 45)]
BOOT = (30, 26, 24)
WHITE = (236, 236, 236)


def dark(c, f):
    return tuple(max(0, min(255, int(x * f))) for x in c)


def new():
    return Image.new("RGBA", (64, 64), (0, 0, 0, 0))


def rect(im, x, y, w, h, c):
    for i in range(x, x + w):
        for j in range(y, y + h):
            im.putpixel((i, j), c + (255,))


def base_body(im, shirt, pants, skin, band):
    rect(im, 16, 16, 24, 16, shirt)           # govde
    rect(im, 16, 29, 24, 2, (40, 30, 20))     # kemer
    rect(im, 0, 16, 16, 16, pants)            # sag bacak
    rect(im, 0, 28, 16, 4, BOOT)
    rect(im, 16, 48, 16, 16, pants)           # sol bacak
    rect(im, 16, 60, 16, 4, BOOT)
    rect(im, 40, 16, 16, 16, shirt)           # sag kol
    rect(im, 40, 29, 16, 3, skin)
    rect(im, 48, 16, 4, 4, skin)
    rect(im, 40, 22, 16, 2, band)
    rect(im, 32, 48, 16, 16, shirt)           # sol kol
    rect(im, 32, 61, 16, 3, skin)
    rect(im, 40, 48, 4, 4, skin)
    rect(im, 32, 54, 16, 2, band)


def head(im, skin, hair):
    rect(im, 0, 0, 32, 16, skin)
    rect(im, 8, 0, 8, 8, hair)                # tepe
    rect(im, 24, 8, 8, 5, hair)               # ense
    rect(im, 8, 8, 8, 2, hair)                # kakul
    rect(im, 0, 8, 8, 3, hair)
    rect(im, 16, 8, 8, 3, hair)
    im.putpixel((9, 12), WHITE + (255,))      # gozler
    im.putpixel((10, 12), (50, 70, 140, 255))
    im.putpixel((13, 12), (50, 70, 140, 255))
    im.putpixel((14, 12), WHITE + (255,))
    rect(im, 11, 14, 2, 1, dark(skin, 0.7))   # agiz


def soldier(color, v):
    im = new()
    skin, hair = SKIN[v], HAIR[v]
    base_body(im, color, dark(color, 0.55), skin, WHITE)
    rect(im, 21, 22, 2, 2, dark(color, 0.8))  # ceplar
    rect(im, 25, 22, 2, 2, dark(color, 0.8))
    head(im, skin, hair)
    helmet = dark(color, 0.75)
    rect(im, 40, 0, 8, 8, helmet)             # kask (ust katman)
    for x0 in (32, 40, 48, 56):
        rect(im, x0, 8, 8, 4, helmet)
        rect(im, x0, 11, 8, 1, dark(helmet, 0.6))
    return im


def leader(color):
    im = new()
    suit, pants = (28, 28, 38), (22, 22, 30)
    skin, hair = SKIN[0], (30, 30, 30)
    base_body(im, suit, pants, skin, color)
    rect(im, 22, 20, 4, 6, WHITE)             # gomlek
    rect(im, 23, 20, 2, 9, color)             # kravat, ulkenin renginde
    rect(im, 20, 20, 2, 2, suit)
    head(im, skin, hair)
    return im


def rebel(v):
    im = new()
    skin = SKIN[v]
    vest = [(58, 64, 42), (92, 82, 60), (52, 62, 72)][v]
    base_body(im, vest, (40, 42, 34), skin, WHITE)
    rect(im, 21, 22, 2, 3, dark(vest, 0.7))
    rect(im, 25, 22, 2, 3, dark(vest, 0.7))
    cloth = (26, 26, 28)
    rect(im, 0, 0, 32, 16, cloth)             # kar maskesi (tum bas)
    rect(im, 8, 11, 8, 2, skin)               # goz yarigi
    im.putpixel((9, 12), WHITE + (255,))
    im.putpixel((10, 12), (40, 40, 40, 255))
    im.putpixel((13, 12), (40, 40, 40, 255))
    im.putpixel((14, 12), WHITE + (255,))
    rect(im, 40, 0, 8, 8, cloth)              # bere
    for x0 in (32, 40, 48, 56):
        rect(im, x0, 8, 8, 3, cloth)
    return im


def main():
    os.makedirs(OUT, exist_ok=True)
    n = 0
    for cid, col in COUNTRY.items():
        for v in range(3):
            soldier(col, v).save(os.path.join(OUT, f"soldier_{cid}_{v}.png"))
            n += 1
        leader(col).save(os.path.join(OUT, f"leader_{cid}.png"))
        n += 1
    for v in range(3):
        rebel(v).save(os.path.join(OUT, f"rebel_{v}.png"))
        n += 1
    print(n, "skin uretildi ->", os.path.abspath(OUT))


if __name__ == "__main__":
    main()
