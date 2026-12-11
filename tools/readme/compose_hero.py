"""Skladanie obrazu hero.png do README (okno desktopowe + telefon, ciemny gradient).

Uzycie: python tools/readme/compose_hero.py <katalog_zrzutow> [wyjscie.png]
Zrzuty (2x): wide_plan_obsidian_week.png, phone_obsidian_day.png
Generowanie: POLSLHUB_QA_DENSITY=2 POLSLHUB_QA_SCREENSHOT_DIR=<katalog> ./gradlew :composeApp:desktopTest
  --tests '*PlanWideVisualQaTest.renderWidePlanStates' --tests '*VisualQaRenderPhonePlanTest.renderPhoneScheduleDark'
"""
import sys, os
from PIL import Image, ImageDraw, ImageFilter

W, H = 2400, 1400
M = 100          # margines zewnetrzny
GAP = 90         # odstep miedzy oknem a telefonem
BEZEL = 14
TITLE = 44
SS = 2           # supersampling dla gladkich krawedzi

src = sys.argv[1] if len(sys.argv) > 1 else "."
out = sys.argv[2] if len(sys.argv) > 2 else "docs/screenshots/hero.png"
wide = Image.open(os.path.join(src, "wide_plan_obsidian_week.png")).convert("RGB")
phone = Image.open(os.path.join(src, "phone_obsidian_day.png")).convert("RGB")

# wspolna skala (px na dp): 2440+824 px zrodla + ramka telefonu musza zmiescic sie w szerokosci
s = (W - 2 * M - GAP - 2 * BEZEL) / (wide.width + phone.width)
ww, wh = round(wide.width * s), round(wide.height * s)
pw, ph = round(phone.width * s), round(phone.height * s)
wide = wide.resize((ww, wh), Image.LANCZOS)
phone = phone.resize((pw, ph), Image.LANCZOS)

# tlo: ciemny gradient ukosny + miekka poswiata
bg = Image.new("RGB", (W, H))
px = bg.load()
c1, c2 = (14, 20, 36), (5, 7, 13)
for y in range(H):
    for x in range(W):
        t = (x / W * 0.45 + y / H * 0.55)
        px[x, y] = tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))
glow = Image.new("RGB", (W, H), (0, 0, 0))
ImageDraw.Draw(glow).ellipse((W * 0.45, -H * 0.3, W * 1.1, H * 0.6), fill=(38, 70, 140))
glow = glow.filter(ImageFilter.GaussianBlur(260))
from PIL import ImageChops
bg = ImageChops.add(bg, glow.point(lambda v: int(v * 0.55)))
canvas = bg.convert("RGBA")

def rounded_mask(size, r):
    m = Image.new("L", (size[0] * SS, size[1] * SS), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, m.width - 1, m.height - 1), r * SS, fill=255)
    return m.resize(size, Image.LANCZOS)

def shadow(box, r, blur, off, alpha):
    x0, y0, x1, y1 = box
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(layer).rounded_rectangle((x0, y0 + off, x1, y1 + off), r, fill=(0, 0, 0, alpha))
    return layer.filter(ImageFilter.GaussianBlur(blur))

# --- okno ---
total_h = TITLE + wh
wx = M
wy = (H - total_h) // 2
R_WIN = 22
wbox = (wx, wy, wx + ww, wy + total_h)
canvas = Image.alpha_composite(canvas, shadow(wbox, R_WIN, 50, 30, 190))
win = Image.new("RGBA", (ww, total_h), (11, 14, 22, 255))
d = ImageDraw.Draw(win)
d.rectangle((0, 0, ww, TITLE), fill=(17, 21, 31))
d.line((0, TITLE - 1, ww, TITLE - 1), fill=(30, 36, 50))
# przyciski okna w stylu Windows (kreski po prawej)
cx = ww - 36
d.line((cx - 7, TITLE // 2, cx + 7, TITLE // 2), fill=(150, 158, 175), width=2)            # zamknij (X)
d.line((cx - 6, TITLE // 2 - 6, cx + 6, TITLE // 2 + 6), fill=(150, 158, 175), width=2)
d.line((cx - 6, TITLE // 2 + 6, cx + 6, TITLE // 2 - 6), fill=(150, 158, 175), width=2)
cx -= 62
d.rectangle((cx - 6, TITLE // 2 - 6, cx + 6, TITLE // 2 + 6), outline=(150, 158, 175), width=2)
cx -= 62
d.line((cx - 7, TITLE // 2, cx + 7, TITLE // 2), fill=(150, 158, 175), width=2)
d.text((20, TITLE // 2 - 7), "PolslHub", fill=(165, 172, 190))
win.paste(wide, (0, TITLE))
mask = rounded_mask((ww, total_h), R_WIN)
canvas.paste(win, (wx, wy), mask)
# cienka obwodka okna
ol = Image.new("RGBA", (ww * SS, total_h * SS), (0, 0, 0, 0))
ImageDraw.Draw(ol).rounded_rectangle((0, 0, ol.width - 1, ol.height - 1), R_WIN * SS, outline=(255, 255, 255, 38), width=SS * 2)
canvas.alpha_composite(ol.resize((ww, total_h), Image.LANCZOS), (wx, wy))

# --- telefon ---
fw, fh = pw + 2 * BEZEL, ph + 2 * BEZEL
fx = W - M - fw
fy = (H - fh) // 2
R_PH = 62
pbox = (fx, fy, fx + fw, fy + fh)
canvas = Image.alpha_composite(canvas, shadow(pbox, R_PH, 45, 28, 200))
frame = Image.new("RGBA", (fw * SS, fh * SS), (0, 0, 0, 0))
fd = ImageDraw.Draw(frame)
fd.rounded_rectangle((0, 0, frame.width - 1, frame.height - 1), R_PH * SS, fill=(24, 27, 36, 255), outline=(70, 78, 98, 255), width=SS * 2)
canvas.alpha_composite(frame.resize((fw, fh), Image.LANCZOS), (fx, fy))
R_SCR = R_PH - BEZEL
canvas.paste(phone, (fx + BEZEL, fy + BEZEL), rounded_mask((pw, ph), R_SCR))
# dziurka kamery
cam = Image.new("RGBA", (40 * SS, 40 * SS), (0, 0, 0, 0))
ImageDraw.Draw(cam).ellipse((0, 0, cam.width - 1, cam.height - 1), fill=(8, 9, 13, 255))
canvas.alpha_composite(cam.resize((20, 20), Image.LANCZOS), (fx + fw // 2 - 10, fy + BEZEL + 16))

os.makedirs(os.path.dirname(out) or ".", exist_ok=True)
canvas.convert("RGB").save(out, optimize=True)
print(out, canvas.size)
