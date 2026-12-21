"""Skladanie obrazu look.png do README (cztery telefony: ustawienia, oceny, wolny dzien, wyglad).

Uzycie: python tools/readme/compose_look.py <katalog_zrzutow> [wyjscie.png]
Zrzuty (2x): phone_obsidian_settings.png, grades_light_blue.png, phone_obsidian_empty_day.png, wyglad_light_green.png
Generowanie (wersja widoczna w Ustawieniach: -Ppolslhub.version=X.Y.Z): POLSLHUB_QA_SCREENSHOT_DIR=<katalog> ./gradlew :composeApp:desktopTest
  --tests '*Look18VisualQaRenderTest' --tests '*VisualQaRender*'
"""
import os
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter

W, H = 2400, 1180
SHOTS = ("phone_obsidian_settings.png", "grades_light_blue.png", "phone_obsidian_empty_day.png", "wyglad_light_green.png")
PW, PH = 460, 980       # ekran telefonu
CUT = {"wyglad_light_green.png": 1000}  # nizej jest przycisk probny, ktorego nie ma w aplikacji
TOP = 26                # wolne miejsce nad trescia ekranu
BEZEL, R, SS = 12, 58, 2

src = sys.argv[1] if len(sys.argv) > 1 else "."
out = sys.argv[2] if len(sys.argv) > 2 else "docs/screenshots/look.png"


def rounded(size, r, fill, outline=None, width=0):
    img = Image.new("RGBA", (size[0] * SS, size[1] * SS), (0, 0, 0, 0))
    ImageDraw.Draw(img).rounded_rectangle((0, 0, img.width - 1, img.height - 1), r * SS, fill=fill, outline=outline, width=width * SS)
    return img.resize(size, Image.LANCZOS)


def screen(name):
    """Zrzut na szerokosc telefonu; brakujaca wysokosc dopelnia tlo ekranu."""
    shot = Image.open(os.path.join(src, name)).convert("RGB")
    bg = shot.getpixel((4, shot.height // 2))
    if name in CUT:
        shot = shot.crop((0, 0, shot.width, CUT[name]))
    shot = shot.resize((PW, round(shot.height * PW / shot.width)), Image.LANCZOS)
    full = Image.new("RGB", (PW, PH), bg)
    # pasek nawigacji zostaje przy dolnej krawedzi, reszta przy gornej
    room = PH - TOP
    if shot.height > room:
        nav = 90
        full.paste(shot.crop((0, 0, PW, room - nav)), (0, TOP))
        full.paste(shot.crop((0, shot.height - nav, PW, shot.height)), (0, PH - nav))
    else:
        full.paste(shot, (0, TOP))
    return full


ramp = Image.linear_gradient("L").resize((W, H))
canvas = Image.composite(Image.new("RGB", (W, H), (8, 8, 8)), Image.new("RGB", (W, H), (30, 30, 31)), ramp)
glow = Image.new("RGB", (W, H))
ImageDraw.Draw(glow).ellipse((W * 0.2, -H * 0.5, W * 0.8, H * 0.5), fill=(34, 34, 36))
canvas = ImageChops.add(canvas, glow.filter(ImageFilter.GaussianBlur(220))).convert("RGBA")

fw, fh = PW + 2 * BEZEL, PH + 2 * BEZEL
gap = (W - len(SHOTS) * fw) // (len(SHOTS) + 1)
y = (H - fh) // 2
for i, name in enumerate(SHOTS):
    x = gap + i * (fw + gap)
    shade = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(shade).rounded_rectangle((x, y + 24, x + fw, y + fh + 24), R, fill=(0, 0, 0, 190))
    canvas = Image.alpha_composite(canvas, shade.filter(ImageFilter.GaussianBlur(36)))
    canvas.alpha_composite(rounded((fw, fh), R, (26, 26, 27, 255), (84, 84, 88, 255), 1), (x, y))
    canvas.paste(screen(name), (x + BEZEL, y + BEZEL), rounded((PW, PH), R - BEZEL, (255, 255, 255, 255)).getchannel("A"))

os.makedirs(os.path.dirname(out) or ".", exist_ok=True)
canvas.convert("RGB").save(out, optimize=True)
print(out, canvas.size)
