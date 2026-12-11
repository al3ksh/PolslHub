"""Skladanie obrazu hero.png do README (okno desktopowe + telefon, ciemny gradient).

Uzycie: python tools/readme/compose_hero.py <katalog_zrzutow> [wyjscie.png]
Czas: POLSLHUB_QA_NOW=12:30 (ten sam dla obu zrzutow). Zrzuty (2x): wide_plan_obsidian_week.png, phone_obsidian_day.png
Generowanie: POLSLHUB_QA_DENSITY=2 POLSLHUB_QA_SCREENSHOT_DIR=<katalog> ./gradlew :composeApp:desktopTest
  --tests '*PlanWideVisualQaTest.renderWidePlanStates' --tests '*VisualQaRenderPhonePlanTest.renderPhoneScheduleDark'
"""
import sys, os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H = 2400, 1350
M = 100          # margines zewnetrzny (poziomo)
PHONE_K = 0.85   # telefon rysowany nieco mniejszy wzgledem okna
CLOCK = os.environ.get('POLSLHUB_QA_NOW', '12:30')
GAP = 90         # odstep miedzy oknem a telefonem
BEZEL = 14
TITLE = 44
SS = 2           # supersampling dla gladkich krawedzi

src = sys.argv[1] if len(sys.argv) > 1 else "."
out = sys.argv[2] if len(sys.argv) > 2 else "docs/screenshots/hero.png"
wide = Image.open(os.path.join(src, "wide_plan_obsidian_week.png")).convert("RGB")
phone = Image.open(os.path.join(src, "phone_obsidian_day.png")).convert("RGB")

# pasek statusu telefonu (rysowany w pikselach zrodla, 2x)
BAR = 48
bgc = phone.getpixel((400, 3))
padded = Image.new("RGB", (phone.width, phone.height + BAR), bgc)
padded.paste(phone, (0, BAR))
sd = ImageDraw.Draw(padded)
def font(sz):
    for f in ("segoeui.ttf", "arial.ttf", "DejaVuSans.ttf"):
        try:
            return ImageFont.truetype(f, sz)
        except OSError:
            pass
    return ImageFont.load_default()
fc = (225, 230, 240)
sd.text((40, BAR // 2 + 2), CLOCK, font=font(26), fill=fc, anchor="lm")
x = padded.width - 40
cy = BAR // 2 + 2
# bateria
sd.rounded_rectangle((x - 44, cy - 12, x, cy + 12), 6, outline=fc, width=2)
sd.rounded_rectangle((x - 40, cy - 8, x - 12, cy + 8), 3, fill=fc)
sd.rectangle((x + 2, cy - 4, x + 5, cy + 4), fill=fc)
x -= 70
# wifi (trzy luki + kropka)
for r in (22, 15, 8):
    sd.arc((x - r, cy + 12 - r, x + r, cy + 12 + r), 225, 315, fill=fc, width=3)
sd.ellipse((x - 3, cy + 9, x + 3, cy + 15), fill=fc)
x -= 56
# zasieg (cztery slupki)
for i in range(4):
    h = 8 + i * 5
    sd.rectangle((x - 40 + i * 11, cy + 12 - h, x - 40 + i * 11 + 7, cy + 12), fill=fc if i < 4 else None)
phone = padded

# skala: okno i telefon z (prawie) wspolna skala
s = (W - 2 * M - GAP - 2 * BEZEL) / (wide.width + phone.width * PHONE_K)
ww, wh = round(wide.width * s), round(wide.height * s)
sp = s * PHONE_K
pw, ph = round(phone.width * sp), round(phone.height * sp)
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
