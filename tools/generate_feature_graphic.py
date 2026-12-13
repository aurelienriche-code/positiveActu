"""Génère l'image de présentation Google Play (1024 × 500) : store/feature_graphic_1024x500.png.

Reprend le dégradé bleu et le mégaphone de l'icône. Usage, depuis la racine du projet :
    python tools/generate_feature_graphic.py
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
FOREGROUND = ROOT / "app/src/main/res/drawable-nodpi/ic_launcher_foreground.png"
OUTPUT = ROOT / "store/feature_graphic_1024x500.png"

W, H = 1024, 500
SS = 2  # suréchantillonnage pour des bords lisses
TOP, BOTTOM = (0x12, 0xAF, 0xFD), (0x04, 0x60, 0xE7)  # dégradé de l'icône
YELLOW = (0xFC, 0xD3, 0x4D)
FONT_BOLD = "C:/Windows/Fonts/segoeuib.ttf"
FONT_SEMI = "C:/Windows/Fonts/seguisb.ttf"
FONT_REG = "C:/Windows/Fonts/segoeui.ttf"


def font(path, size):
    try:
        return ImageFont.truetype(path, size * SS)
    except OSError:
        return ImageFont.truetype(FONT_REG, size * SS)


def main():
    w, h = W * SS, H * SS

    # Dégradé diagonal, comme l'icône (clair en haut à gauche, foncé en bas à droite).
    gw, gh = W // 4, H // 4
    mask = Image.new("L", (gw, gh))
    mask.putdata([round(255 * (0.35 * x / gw + 0.65 * y / gh)) for y in range(gh) for x in range(gw)])
    mask = mask.resize((w, h), Image.BILINEAR)
    canvas = Image.composite(Image.new("RGB", (w, h), BOTTOM), Image.new("RGB", (w, h), TOP), mask).convert("RGBA")

    # Halos discrets en arrière-plan.
    halo = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(halo)
    for cx, cy, r, a in [(250, 250, 230, 40), (930, 70, 170, 22), (1000, 470, 120, 16)]:
        d.ellipse([(cx - r) * SS, (cy - r) * SS, (cx + r) * SS, (cy + r) * SS], fill=(255, 255, 255, a))
    canvas = Image.alpha_composite(canvas, halo.filter(ImageFilter.GaussianBlur(30 * SS)))

    # Mégaphone, recadré sur son contenu, avec une ombre douce.
    fg = Image.open(FOREGROUND).convert("RGBA")
    fg = fg.crop(fg.getbbox())
    scale = 300 * SS / fg.height
    fg = fg.resize((round(fg.width * scale), round(fg.height * scale)), Image.LANCZOS)
    fx, fy = 70 * SS, (h - fg.height) // 2
    shadow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    shadow.paste((4, 40, 120, 90), (fx + 10 * SS, fy + 18 * SS), fg.split()[3])
    canvas = Image.alpha_composite(canvas, shadow.filter(ImageFilter.GaussianBlur(14 * SS)))
    canvas.alpha_composite(fg, (fx, fy))

    # Textes.
    d = ImageDraw.Draw(canvas)
    x = 520 * SS
    title_font = font(FONT_BOLD, 76)
    d.text((x, 150 * SS), "PositiveActu", font=title_font, fill="white")
    tag_font = font(FONT_SEMI, 32)
    d.text((x + 3 * SS, 255 * SS), "Chaque jour, des nouvelles", font=tag_font, fill=(255, 255, 255, 240))
    d.text((x + 3 * SS, 297 * SS), "qui font du bien.", font=tag_font, fill=(255, 255, 255, 240))

    # Pastille « sans pub · sans compte ».
    pill_font = font(FONT_SEMI, 22)
    label = "Sans pub · Sans compte"
    l, t, r, b = d.textbbox((0, 0), label, font=pill_font)
    px, py, pad_x, pad_y = x + 3 * SS, 362 * SS, 20 * SS, 9 * SS
    d.rounded_rectangle(
        [px, py, px + (r - l) + 2 * pad_x, py + (b - t) + 2 * pad_y],
        radius=40 * SS, fill=YELLOW,
    )
    d.text((px + pad_x - l, py + pad_y - t), label, font=pill_font, fill=(0x45, 0x1A, 0x03))

    OUTPUT.parent.mkdir(exist_ok=True)
    canvas.resize((W, H), Image.LANCZOS).convert("RGB").save(OUTPUT, optimize=True)
    print(f"Écrit : {OUTPUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
