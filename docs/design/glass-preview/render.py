"""
Pixel mockups for the SKYORA glass redesign.

This is a design preview, not the app: it draws the proposed system (navy
gradient sky, frosted glass cards, specular top edge, cyan bloom, AQI bands)
so the layout and material can be approved before any Kotlin is written.

Geometry is 1080x2340 at 3x, i.e. a 360x780 dp phone.
"""
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import numpy as np
import math, os, sys

W, H = 1080, 2340
S = 3  # px per dp

FONTS = "/usr/share/fonts/truetype/dejavu"
def font(size_px, bold=False):
    return ImageFont.truetype(os.path.join(FONTS, "DejaVuSans-Bold.ttf" if bold else "DejaVuSans.ttf"), size_px)

def dp(v): return int(v * S)

# ---- palette (matches ui/theme/Color.kt, extended with glass tokens) ----
INK        = (7, 17, 32)
MIDNIGHT   = (9, 22, 42)
NAVY       = (18, 38, 62)
NAVY_SOFT  = (20, 43, 68)
CYAN       = (91, 216, 245)
CYAN_SOFT  = (143, 233, 255)
TEXT       = (243, 248, 255)
TEXT_2     = (211, 225, 240)
TEXT_3     = (172, 192, 214)
WARNING    = (255, 196, 107)
AQI_OK     = (111, 207, 151)
AQI_SAT    = (232, 208, 106)
AQI_MOD    = (245, 165, 95)


def lerp(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def sky(phase="day"):
    """Vertical sky gradient with a soft horizon glow, like SkyoraBackdrop."""
    arr = np.zeros((H, W, 3), dtype=np.float32)
    # Daylight values taken from SkyPalettes.kt (the real backdrop), not invented:
    # the day sky starts at #5AA8D8 and darkens toward #0D2A44 at the horizon.
    # The first pass used a navy (#0B1E3A) for "day", which made every preview
    # look like night and led to a wrong (over-dense) tint decision.
    top, bottom = {
        "day":   ((0x5A, 0xA8, 0xD8), (0x1B, 0x4E, 0x76)),
        "night": ((6, 13, 28), (12, 27, 50)),
        "dusk":  ((0x2E, 0x4A, 0x6B), (0x6E, 0x66, 0x5F)),
    }[phase]
    for y in range(H):
        t = y / H
        arr[y, :, :] = np.array(lerp(top, bottom, t ** 0.9), dtype=np.float32)
    # horizon bloom behind the hero
    yy, xx = np.mgrid[0:H, 0:W]
    cx, cy, r = W * 0.78, H * 0.30, W * 0.95
    d = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / r
    glow = np.clip(1 - d, 0, 1) ** 2.2
    tint = np.array((40, 120, 150), dtype=np.float32) if phase != "dusk" else np.array((120, 80, 60), dtype=np.float32)
    arr += glow[..., None] * tint * 0.42
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")


def rounded_mask(size, radius, blur=0):
    m = Image.new("L", size, 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([0, 0, size[0] - 1, size[1] - 1], radius=radius, fill=255)
    if blur:
        m = m.filter(ImageFilter.GaussianBlur(blur))
    return m


def glass(base, box, radius=24, tint=0.70, blur=18, border=1.0):
    """
    Frosted panel, matching GlassCard in Compose.

    `tint` here is the *body alpha* used by SkyoraGlass (0.72 resting / 0.78
    raised / 0.84 sheet), not the decorative overlay percentage from the
    original proposal: the renderer composites MIDNIGHT over the live backdrop
    at that alpha, exactly as Modifier.glassFill does. The backdrop is already
    smooth gradients, so no gaussian blur is applied - that is what the Compose
    build does too, and blurring identical content would only misrepresent it.
    """
    x0, y0, x1, y1 = [int(v) for v in box]
    w, h = x1 - x0, y1 - y0
    region = base.crop((x0, y0, x1, y1))
    region = np.asarray(region).astype(np.float32)
    # SkyoraGlass.body(): MIDNIGHT at `tint` over whatever is behind the card.
    body = np.array(MIDNIGHT, dtype=np.float32)
    region = body * tint + region * (1 - tint)
    region = np.clip(region, 0, 255).astype(np.uint8)
    panel = Image.fromarray(region, "RGB")

    mask = rounded_mask((w, h), dp(radius))
    base.paste(panel, (x0, y0), mask)

    d = ImageDraw.Draw(base, "RGBA")
    # specular top edge: bright at the top, fading before the corners
    top = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    td = ImageDraw.Draw(top)
    for i in range(dp(2)):
        alpha = int(58 * (1 - i / max(1, dp(2))))
        td.line([(dp(radius * 0.7), i), (w - dp(radius * 0.7), i)], fill=(255, 255, 255, alpha))
    top = top.filter(ImageFilter.GaussianBlur(1.2))
    base.paste(Image.alpha_composite(base.crop((x0, y0, x1, y1)).convert("RGBA"), top).convert("RGB"), (x0, y0), mask)
    # hairline
    d.rounded_rectangle([x0, y0, x1 - 1, y1 - 1], radius=dp(radius), outline=(190, 224, 255, 46), width=max(1, dp(0.6)))
    return base


def text(d, xy, s, size=15, color=TEXT, bold=False, anchor="la"):
    d.text((int(xy[0]), int(xy[1])), s, font=font(dp(size), bold), fill=color, anchor=anchor)


def wrap_lines(d, s, size, maxw):
    """Word-wrap using the real font metrics, so nothing can overflow a card."""
    f = font(dp(size))
    words, lines, cur = s.split(), [], ""
    for w_ in words:
        test = (cur + " " + w_).strip()
        if d.textlength(test, font=f) <= maxw:
            cur = test
        else:
            if cur:
                lines.append(cur)
            cur = w_
    if cur:
        lines.append(cur)
    return lines


def para(d, xy, s, size=13, color=TEXT_2, maxw=None, line_h=None, anchor="la", bold=False):
    """Draw wrapped text and return the y after the last line."""
    x, y = xy
    maxw = maxw if maxw is not None else (W - dp(48) if anchor == "la" else W - dp(72))
    line_h = line_h or dp(size * 1.55)
    for line in wrap_lines(d, s, size, maxw):
        if anchor == "ma":
            text(d, (x, y), line, size, color, bold=bold, anchor="ma")
        elif anchor == "ra":
            text(d, (x, y), line, size, color, bold=bold, anchor="ra")
        else:
            text(d, (x, y), line, size, color, bold=bold)
        y += line_h
    return y


def pill(d, box, radius, fill, outline=None, width=1):
    d.rounded_rectangle([int(v) for v in box], radius=dp(radius) if radius > 8 else radius,
                        fill=fill, outline=outline, width=width)


def dot(d, cx, cy, r, color):
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color)


def status_bar(img, light=True):
    d = ImageDraw.Draw(img)
    c = TEXT if light else (20, 30, 44)
    text(d, (dp(26), dp(16)), "9:41", 14, c, bold=True)
    # wifi + battery glyphs, drawn as simple marks
    x = W - dp(86)
    for i, hgt in enumerate([6, 9, 12, 15]):
        d.rounded_rectangle([x + i * dp(5), dp(22) + dp(15 - hgt), x + i * dp(5) + dp(3), dp(37)],
                            radius=dp(1.5), fill=c)
    bx, by = W - dp(46), dp(21)
    d.rounded_rectangle([bx, by, bx + dp(24), by + dp(12)], radius=dp(3.5), outline=c, width=dp(1.2))
    d.rounded_rectangle([bx + dp(2), by + dp(2), bx + dp(18), by + dp(10)], radius=dp(2), fill=c)
    d.rounded_rectangle([bx + dp(25), by + dp(4), bx + dp(27), by + dp(8)], radius=dp(1), fill=c)


def home_indicator(img):
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([W // 2 - dp(64), H - dp(22), W // 2 + dp(64), H - dp(16)],
                        radius=dp(3), fill=(255, 255, 255, 120))


def chevron(d, cx, cy, size, color, direction="left"):
    w = dp(size)
    if direction == "left":
        d.line([(cx + w * 0.25, cy - w * 0.5), (cx - w * 0.25, cy), (cx + w * 0.25, cy + w * 0.5)],
               fill=color, width=dp(1.8), joint="curve")
    else:
        d.line([(cx - w * 0.25, cy - w * 0.5), (cx + w * 0.25, cy), (cx - w * 0.25, cy + w * 0.5)],
               fill=color, width=dp(1.8), joint="curve")


# ---------- shared pieces ----------

def section_header(d, x, y, title, action=None, on_backdrop=False, img=None):
    """
    Section label. On the bare sky the label gets a glass plate, matching
    SkyoraSectionHeader(onBackdrop = true) in the app: over the daylight
    palette, TEXT_3 directly on the backdrop measured 1.85:1.
    """
    if on_backdrop and img is not None:
        wid = d.textlength(title.upper(), font=font(dp(11), True)) + dp(20)
        glass(img, (x - dp(10), y - dp(4), x - dp(10) + wid, y + dp(17)),
              radius=10, tint=0.80)
        d = ImageDraw.Draw(img, "RGBA")
    text(d, (x, y), title.upper(), 11, TEXT_3, bold=True)
    if action:
        text(d, (W - x, y), action, 11, CYAN, anchor="ra")


def nav_bar(img, active="Home"):
    """Floating glass bottom bar — the redesign's signature chrome."""
    x0, y0, x1, y1 = dp(16), H - dp(84), W - dp(16), H - dp(26)
    glass(img, (x0, y0, x1, y1), radius=30, tint=0.80, blur=22)
    d = ImageDraw.Draw(img)
    items = ["Home", "Saved", "Search", "Settings"]
    gap = (x1 - x0) / len(items)
    for i, label in enumerate(items):
        cx = x0 + gap * (i + 0.5)
        on = label == active
        cy = y0 + dp(21)
        col = CYAN if on else TEXT_3
        # simple glyphs
        if label == "Home":
            d.polygon([(cx - dp(9), cy + dp(1)), (cx, cy - dp(8)), (cx + dp(9), cy + dp(1))], outline=col, width=dp(1.6))
            d.line([(cx - dp(6), cy), (cx - dp(6), cy + dp(8)), (cx + dp(6), cy + dp(8)), (cx + dp(6), cy)], fill=col, width=dp(1.6))
        elif label == "Saved":
            d.rounded_rectangle([cx - dp(8), cy - dp(8), cx + dp(8), cy + dp(8)], radius=dp(3), outline=col, width=dp(1.6))
            d.line([(cx - dp(4), cy - dp(2)), (cx + dp(4), cy - dp(2))], fill=col, width=dp(1.4))
            d.line([(cx - dp(4), cy + dp(3)), (cx + dp(4), cy + dp(3))], fill=col, width=dp(1.4))
        elif label == "Search":
            d.ellipse([cx - dp(8), cy - dp(9), cx + dp(4), cy + dp(3)], outline=col, width=dp(1.6))
            d.line([(cx + dp(3), cy + dp(2)), (cx + dp(9), cy + dp(8))], fill=col, width=dp(1.6))
        else:
            d.ellipse([cx - dp(8), cy - dp(8), cx + dp(8), cy + dp(8)], outline=col, width=dp(1.6))
            d.ellipse([cx - dp(2.5), cy - dp(2.5), cx + dp(2.5), cy + dp(2.5)], fill=col)
        text(d, (cx, y1 - dp(13)), label, 10, col, anchor="ms")
        if on:
            d.rounded_rectangle([cx - dp(8), y1 - dp(4), cx + dp(8), y1 - dp(2)], radius=dp(1), fill=CYAN)


def glow_dot(d, cx, cy, r, color):
    """Cyans with a soft bloom, for live/attention markers."""
    for k in range(3, 0, -1):
        a = int(28 / k)
        dot(d, cx, cy, r + k * dp(1.6), (*color, a) if len(color) == 3 else color)


def icon_round(d, cx, cy, r, fill=(255, 255, 255, 18), outline=(190, 224, 255, 44)):
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=fill, outline=outline, width=dp(0.8))


# ---------- screens ----------

def screen_home(phase="day", aqi=True):
    img = sky(phase)
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(img)

    # header, on its own glass plate (matches HomeHeader in HomeScreen.kt):
    # over a bright day sky the city name measured 2.6:1 on bare backdrop.
    night = phase == "night"
    stamp = "21:40" if night else "14:02"
    glass(img, (dp(16), dp(42), W - dp(16), dp(112)), radius=24, tint=0.80)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(32), dp(52)), "Srinagar", 20, TEXT, bold=True)
    text(d, (dp(32), dp(78)), f"Updated just now · {stamp}", 11, TEXT_3)
    glass(img, (W - dp(100), dp(60), W - dp(58), dp(102)), radius=21, tint=0.70)
    glass(img, (W - dp(52), dp(60), W - dp(10), dp(102)), radius=21, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    d.ellipse([W - dp(88), dp(74), W - dp(76), dp(86)], outline=CYAN_SOFT, width=dp(1.6))
    d.line([(W - dp(78), dp(84)), (W - dp(72), dp(90))], fill=CYAN_SOFT, width=dp(1.6))
    d.ellipse([W - dp(40), dp(74), W - dp(28), dp(86)], outline=CYAN_SOFT, width=dp(1.6))
    dot(d, W - dp(34), dp(80), dp(2), CYAN_SOFT)

    # ---- vertical rhythm, in dp, ending above the floating nav bar (696) ----
    hy0, hh = 124, 216            # hero, clear of the header plate
    glass(img, (dp(16), dp(hy0), W - dp(16), dp(hy0 + hh)), radius=30, tint=0.74, blur=26)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(38), dp(hy0 + 24)), "PARTLY CLOUDY", 11, CYAN_SOFT, bold=True)
    text(d, (dp(36), dp(hy0 + 44)), "24°", 72, TEXT, bold=True)
    text(d, (dp(40), dp(hy0 + 128)), "Feels like 26°    H 27°    L 15°", 12, TEXT_2)
    ax, ay = W - dp(110), dp(hy0 + 88)
    glow = (176, 196, 232) if night else (255, 214, 140)
    for k in range(5):
        d.ellipse([ax - dp(44) + k * dp(2), ay - dp(44) + k * dp(2),
                   ax + dp(44) - k * dp(2), ay + dp(44) - k * dp(2)],
                  outline=(*glow, 16 + k * 8), width=dp(1.2))
    if night:
        d.ellipse([ax - dp(24), ay - dp(24), ax + dp(24), ay + dp(24)], fill=(232, 240, 252, 240))
        d.ellipse([ax - dp(4), ay - dp(26), ax + dp(30), ay + dp(6)], fill=(*NAVY, 255))  # crescent bite
    else:
        d.ellipse([ax - dp(24), ay - dp(24), ax + dp(24), ay + dp(24)], fill=(255, 206, 122, 235))
    d.ellipse([ax - dp(4), ay + dp(4), ax + dp(56), ay + dp(40)],
              fill=(214, 232, 250, 225) if not night else (150, 172, 205, 210))
    d.ellipse([ax + dp(16), ay - dp(12), ax + dp(68), ay + dp(28)],
              fill=(238, 246, 255, 232) if not night else (176, 196, 228, 215))
    d.line([dp(38), dp(hy0 + 156), W - dp(38), dp(hy0 + 156)], fill=(190, 224, 255, 32), width=dp(1))
    for i, (h_, t_) in enumerate([("14", "24°"), ("15", "25°"), ("16", "24°"), ("17", "22°")]):
        cx = dp(56) + i * dp(80)
        text(d, (cx, dp(hy0 + 166)), h_, 9, TEXT_3, anchor="ma")
        dot(d, cx, dp(hy0 + 186), dp(3.5), CYAN if i == 1 else (200, 225, 245, 90))
        text(d, (cx, dp(hy0 + 194)), t_, 12, TEXT, anchor="ma")

    # hourly strip
    section_header(d, dp(24), dp(352), "Next 24 hours", "Details")
    sy = dp(370)
    glass(img, (dp(16), sy, W - dp(16), sy + dp(100)), radius=26, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    for i, (h_, t_, p_) in enumerate([("Now", "24°", ""), ("15", "25°", ""), ("16", "24°", "20%"), ("17", "23°", "35%"), ("18", "21°", "50%")]):
        cx = dp(52) + i * dp(66)
        on = i == 0
        if on:
            pill(d, (cx - dp(26), sy + dp(8), cx + dp(26), sy + dp(92)), 18, (91, 216, 245, 30),
                 outline=(91, 216, 245, 90), width=dp(1))
        text(d, (cx, sy + dp(20)), h_, 9, CYAN_SOFT if on else TEXT_3, anchor="ma")
        dot(d, cx, sy + dp(44), dp(4.5),
            (200, 225, 245, 150) if night else ((255, 206, 122, 230) if i < 3 else (200, 225, 245, 120)))
        text(d, (cx, sy + dp(54)), t_, 12, TEXT, anchor="ma")
        if p_:
            text(d, (cx, sy + dp(72)), p_, 9, CYAN, anchor="ma")

    # AQI card — bottom edge must stay above 696
    section_header(d, dp(24), dp(480), "Air quality")
    ay0 = dp(496)
    glass(img, (dp(16), ay0, W - dp(16), ay0 + dp(168)), radius=26, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    dcx, dcy, r = dp(74), ay0 + dp(84), dp(42)
    d.arc([dcx - r, dcy - r, dcx + r, dcy + r], start=-90, end=200, fill=AQI_MOD, width=dp(5))
    d.arc([dcx - r, dcy - r, dcx + r, dcy + r], start=200, end=270, fill=(190, 224, 255, 40), width=dp(5))
    text(d, (dcx, dcy - dp(6)), "118", 19, AQI_MOD, anchor="mm", bold=True)
    text(d, (dcx, dcy + dp(11)), "AQI", 7.5, TEXT_3, anchor="mm")
    dot(d, dp(136), ay0 + dp(24), dp(4), AQI_MOD)
    text(d, (dp(146), ay0 + dp(16)), "Moderate", 14, AQI_MOD, bold=True)
    text(d, (dp(136), ay0 + dp(36)), "Indian AQI (CPCB)", 9, TEXT_3)
    text(d, (dp(136), ay0 + dp(50)), "Main pollutant: PM2.5", 9, TEXT_2)
    text(d, (dp(136), ay0 + dp(64)), "Sensitive groups may notice it", 8, TEXT_3)
    bands = [(0, 50, AQI_OK), (50, 100, AQI_SAT), (100, 200, AQI_MOD), (200, 300, (240, 113, 103)),
             (300, 400, (181, 139, 232)), (400, 500, (193, 84, 110))]
    # spectrum rail spans the full card width, under the dial row
    rx0, rx1, ry = dp(36), W - dp(36), ay0 + dp(128)
    total = rx1 - rx0
    for lo, hi, col in bands:
        x0 = rx0 + total * lo / 500
        x1 = rx0 + total * hi / 500
        a = 235 if lo < 118 else 80
        pill(d, (x0, ry, x1 - dp(2), ry + dp(5)), 3, (*col, a), None)
    mx = rx0 + total * 118 / 500
    d.rounded_rectangle([mx - dp(1.5), ry - dp(5), mx + dp(1.5), ry + dp(10)], radius=dp(1.5), fill=TEXT)
    text(d, (dp(36), ay0 + dp(142)), "PM2.5 62 · PM10 88 · NO₂ 21 · O₃ 40 (µg/m³)", 7.5, TEXT_3)

    nav_bar(img, "Home")
    home_indicator(img)
    return img


def screen_onboarding(page=0):
    """
    Measured layout: every block's height is computed with real font metrics,
    then the group is vertically centred inside the 140..652 content band.
    Footer is pinned: dots 660 · CTA 686-734 · page label 744.
    """
    img = sky("night")
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(img)
    text(d, (W - dp(24), dp(60)), "Skip", 12, TEXT_2, anchor="ra")

    titles = ["Accurate Weather Forecasts", "Your Location, Your Weather", "Save Your Favorite Cities",
              "Weather That Stays Current", "Never Miss the Weather"]
    bodies = [
        "Real-time conditions, hourly detail and a 7-day outlook for any city in the world.",
        "Enable optional location access for precise local forecasts. You're always in control.",
        "Keep the places you care about in one place and switch between them instantly.",
        "SKYORA refreshes your widget and checks for rain while the app is closed — and some phones pause that to save battery.",
        "Turn on a daily summary and rain alerts now — change them any time in Settings.",
    ]
    maxw = W - dp(64)
    t_size = 26
    while d.textlength(titles[page], font=font(dp(t_size), True)) > maxw and t_size > 17:
        t_size -= 1
    t_lines = wrap_lines(d, titles[page], t_size, maxw)
    b_size = 13 if page == 3 else 14
    b_lines = wrap_lines(d, bodies[page], b_size, maxw)
    t_h = dp(t_size * 1.25)
    b_line_h = t_size * 0 + round(b_size * 1.55, 1)

    art_h = dp(150) if page == 0 else (dp(222) if page == 3 else dp(176))

    # page-4 card is measured, not estimated
    if page == 3:
        card_body = ("Xiaomi / Redmi / POCO: Settings › Apps › Manage apps › SKYORA › "
                     "Battery saver → No restrictions, enable Autostart.")
        card_lines = wrap_lines(d, card_body, 8.5, W - dp(76))
        card_line_h = dp(12.5)
        card_h = dp(19) + dp(14) + len(card_lines) * card_line_h + dp(5) + dp(32) + dp(18)
        card_gap = dp(16)
    else:
        card_h, card_gap, card_lines = 0, 0, []

    content_h = art_h + dp(30) + len(t_lines) * t_h + dp(10) + len(b_lines) * dp(b_line_h) + card_gap + card_h
    top = dp(140) + max(0, (dp(652) - dp(140) - content_h) // 2)

    # ---- art ----
    art_top = top
    if page == 0:
        card_bottom = art_top + dp(142)
        glass(img, (W // 2 - dp(112), art_top, W // 2 + dp(112), card_bottom), radius=28, tint=0.74)
        d = ImageDraw.Draw(img, "RGBA")
        text(d, (W // 2 - dp(92), art_top + dp(18)), "SRINAGAR", 9, TEXT_2)
        text(d, (W // 2 - dp(94), art_top + dp(31)), "24°", 34, TEXT, bold=True)
        for i, t in enumerate(["09", "12", "15", "18"]):
            cx = W // 2 - dp(78) + i * dp(52)
            text(d, (cx, art_top + dp(96)), t, 8, TEXT_3, anchor="ma")
            dot(d, cx, art_top + dp(112), dp(4.5), (91, 216, 245, 230) if i == 2 else (255, 206, 122, 200))
            text(d, (cx, art_top + dp(122)), f"{24 + i}°", 10, TEXT, anchor="ma")
    elif page == 3:
        d.arc([W // 2 - dp(124), art_top + dp(2), W // 2 + dp(124), art_top + dp(218)],
              start=-62, end=44, fill=(91, 216, 245, 145), width=dp(1.6))
        glass(img, (W // 2 - dp(96), art_top + dp(30), W // 2 + dp(96), art_top + dp(190)), radius=24, tint=0.74)
        d = ImageDraw.Draw(img, "RGBA")
        text(d, (W // 2 - dp(76), art_top + dp(46)), "SKYORA", 9, CYAN_SOFT, bold=True)
        for i in range(4):
            cx = W // 2 - dp(58) + i * dp(38)
            dot(d, cx, art_top + dp(80), dp(5), CYAN if i == 2 else (200, 225, 245, 80))
            pill(d, (cx - dp(10), art_top + dp(98), cx + dp(10), art_top + dp(102)), 3, (200, 225, 245, 60))
        pill(d, (W // 2 + dp(20), art_top + dp(150), W // 2 + dp(88), art_top + dp(174)), 12,
             (*NAVY_SOFT, 240), outline=(190, 224, 255, 60), width=dp(0.8))
        text(d, (W // 2 + dp(34), art_top + dp(156)), "!", 10, WARNING, bold=True)
        text(d, (W // 2 + dp(42), art_top + dp(156)), "battery", 8, TEXT_2)
    else:
        cx, cy = W // 2, art_top + art_h // 2
        for k in range(4):
            d.ellipse([cx - dp(52) - k * dp(22), cy - dp(52) - k * dp(22),
                       cx + dp(52) + k * dp(22), cy + dp(52) + k * dp(22)],
                      outline=(91, 216, 245, 46 - k * 9), width=dp(1))
        d.ellipse([cx - dp(20), cy - dp(27), cx + dp(20), cy + dp(12)], fill=CYAN)
        d.ellipse([cx - dp(8), cy - dp(11), cx + dp(8), cy + dp(3)], fill=MIDNIGHT)

    # ---- title + body ----
    ty = art_top + art_h + dp(30)
    for i, line in enumerate(t_lines):
        text(d, (W // 2, ty + i * t_h), line, t_size, TEXT, bold=True, anchor="ma")
    body_top = ty + len(t_lines) * t_h + dp(10)
    para(d, (W // 2, body_top), bodies[page], b_size, TEXT_2, maxw=maxw, anchor="ma")
    yy = body_top + len(b_lines) * dp(b_line_h)

    # ---- page-4 card ----
    if page == 3:
        cy0 = yy + card_gap
        btn_top = cy0 + dp(19) + dp(14) + len(card_lines) * card_line_h + dp(5)
        glass(img, (dp(20), cy0, W - dp(20), cy0 + card_h), radius=22, tint=0.74)
        d = ImageDraw.Draw(img, "RGBA")
        text(d, (dp(38), cy0 + dp(8)), "Let it update in the background", 12, TEXT, bold=True)
        para(d, (dp(38), cy0 + dp(22)), card_body, 8.5, TEXT_2, maxw=W - dp(76), line_h=card_line_h)
        pill(d, (dp(38), btn_top, W - dp(38), btn_top + dp(32)), 16, (255, 255, 255, 14),
             outline=(91, 216, 245, 120), width=dp(1))
        text(d, (W // 2, btn_top + dp(16)), "Open auto-start settings  ↗", 10, CYAN_SOFT, anchor="mm")
        text(d, (dp(38), btn_top + dp(37)), "SKYORA can't change this, or see whether it changed.", 6.5, TEXT_3)

    # ---- footer (fixed) ----
    dots_y = dp(660)
    widths = [dp(26) if i == page else dp(7) for i in range(5)]
    total = sum(widths) + dp(9) * 4
    x = W // 2 - total // 2
    for i, w_ in enumerate(widths):
        pill(d, (x, dots_y, x + w_, dots_y + dp(8)), 4, CYAN if i == page else (190, 224, 255, 70))
        x += w_ + dp(9)
    pill(d, (dp(24), dp(686), W - dp(24), dp(734)), 24, (*CYAN, 235), None)
    text(d, (W // 2, dp(710)), "Get Started" if page == 4 else "Next", 14, (8, 24, 38), anchor="mm", bold=True)
    text(d, (W // 2, dp(742)), f"Page {page + 1} of 5", 9.5, TEXT_3, anchor="ma")
    home_indicator(img)
    return img


def screen_settings():
    """
    780 dp. Content ends at 680, nav floats 696..754.
      56 title · 104 unit 96 · 220 hdr · 240 widget 112 · 372 hdr
      392 notifications 176 · 588 hdr · 608 data 72
    """
    img = sky("night")
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(img)
    glass(img, (dp(16), dp(42), W - dp(16), dp(94)), radius=20, tint=0.80)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(34), dp(54)), "Settings", 22, TEXT, bold=True)

    y = dp(112)
    glass(img, (dp(16), y, W - dp(16), y + dp(96)), radius=24, tint=0.74)
    d = ImageDraw.Draw(img, "RGBA")
    pill(d, (dp(34), y + dp(22), dp(86), y + dp(74)), 22, (91, 216, 245, 40),
         outline=(91, 216, 245, 120), width=dp(1))
    text(d, (dp(60), y + dp(48)), "°C", 16, CYAN_SOFT, anchor="mm", bold=True)
    text(d, (dp(102), y + dp(30)), "Temperature", 13, TEXT, bold=True)
    text(d, (dp(102), y + dp(50)), "Celsius · wind in km/h", 10, TEXT_3)
    chevron(d, W - dp(40), y + dp(48), 14, TEXT_3, "right")

    y = dp(220)
    section_header(d, dp(30), y, "Widgets", on_backdrop=True, img=img)
    y = dp(240)
    glass(img, (dp(16), y, W - dp(16), y + dp(112)), radius=24, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(34), y + dp(18)), "Widget reliability", 13, TEXT, bold=True)
    text(d, (dp(34), y + dp(38)), "Background updates are behind — open to see why.", 9.5, WARNING)
    dot(d, W - dp(50), y + dp(24), dp(4), CYAN)
    text(d, (dp(34), y + dp(66)), "Manual refresh", 12, TEXT_2)
    text(d, (W - dp(34), y + dp(66)), "Refresh widgets now", 11, CYAN_SOFT, anchor="ra")
    text(d, (dp(34), y + dp(90)), "Battery · Optimized — Android may delay a refresh", 9, TEXT_3)

    y = dp(372)
    section_header(d, dp(30), y, "Notifications", on_backdrop=True, img=img)
    y = dp(392)
    glass(img, (dp(16), y, W - dp(16), y + dp(176)), radius=24, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    rows = [("Daily forecast", "A summary of today at your chosen time", True),
            ("Rain alerts", "When rain is likely within a few hours", True),
            ("Air quality alerts", "When Indian AQI reaches Poor or worse", False)]
    for i, (t1, t2, on) in enumerate(rows):
        ry = y + dp(16) + i * dp(50)
        text(d, (dp(34), ry), t1, 12, TEXT)
        text(d, (dp(34), ry + dp(16)), t2, 9, TEXT_3)
        sx = W - dp(94)
        pill(d, (sx, ry + dp(1), sx + dp(44), ry + dp(25)), 12,
             (91, 216, 245, 200) if on else (255, 255, 255, 26))
        knob_x = sx + dp(30) if on else sx + dp(4)
        d.ellipse([knob_x, ry + dp(4), knob_x + dp(18), ry + dp(22)],
                  fill=(8, 24, 38) if on else TEXT_2)
    text(d, (dp(34), y + dp(158)), "Off by default — in many cities they'd fire daily.", 8, TEXT_3)

    y = dp(588)
    section_header(d, dp(30), y, "Data & about", on_backdrop=True, img=img)
    y = dp(608)
    glass(img, (dp(16), y, W - dp(16), y + dp(72)), radius=24, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    for i, (label, sub) in enumerate([("Clear cache", "Weather data by Open-Meteo"),
                                      ("Licence & attribution", "CAMS · Open-Meteo · CC BY 4.0")]):
        ry = y + dp(12) + i * dp(32)
        text(d, (dp(34), ry), label, 11.5, TEXT)
        text(d, (dp(34), ry + dp(15)), sub, 8.5, TEXT_3)
        chevron(d, W - dp(38), ry + dp(9), 11, TEXT_3, "right")

    nav_bar(img, "Settings")
    home_indicator(img)
    return img


def screen_search():
    img = sky("day")
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(img)
    glass(img, (dp(16), dp(44), W - dp(16), dp(96)), radius=20, tint=0.80)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(34), dp(56)), "Search", 22, TEXT, bold=True)
    y = dp(116)
    glass(img, (dp(16), y, W - dp(16), y + dp(52)), radius=26, tint=0.80)
    d = ImageDraw.Draw(img, "RGBA")
    d.ellipse([dp(36), y + dp(18), dp(50), y + dp(32)], outline=TEXT_3, width=dp(1.6))
    d.line([(dp(48), y + dp(31)), (dp(56), y + dp(39))], fill=TEXT_3, width=dp(1.6))
    text(d, (dp(66), y + dp(15)), "Search a city", 13, TEXT_3)

    y += dp(72)
    section_header(d, dp(30), y, "Recent", on_backdrop=True, img=img)
    y += dp(22)
    glass(img, (dp(16), y, W - dp(16), y + dp(150)), radius=24, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    recents = [("Leh", "Ladakh, India", 32), ("Mumbai", "Maharashtra, India", 29), ("Delhi", "India", 33)]
    for i, (city, region, temp) in enumerate(recents):
        ry = y + dp(16) + i * dp(46)
        icon_round(d, dp(42), ry + dp(16), dp(16), (*CYAN, 26), (*CYAN, 90))
        text(d, (dp(42), ry + dp(16)), city[0], 13, CYAN_SOFT, anchor="mm", bold=True)
        text(d, (dp(66), ry), city, 13, TEXT)
        text(d, (dp(66), ry + dp(18)), region, 9, TEXT_3)
        text(d, (W - dp(34), ry + dp(2)), f"{temp}°", 18, TEXT, anchor="ra", bold=True)
    y += dp(170)
    section_header(d, dp(30), y, "Popular", on_backdrop=True, img=img)
    y += dp(22)
    chips = ["Gulmarg", "Pahalgam", "Jammu", "Katua"]
    cx, cy = dp(20), y
    d = ImageDraw.Draw(img, "RGBA")
    for c in chips:
        w_ = d.textlength(c, font=font(dp(12))) + dp(36)
        if cx + w_ > W - dp(20):
            cx, cy = dp(20), cy + dp(44)
        glass(img, (cx, cy, cx + w_, cy + dp(34)), radius=17, tint=0.74)
        d = ImageDraw.Draw(img, "RGBA")
        text(d, (cx + w_ / 2, cy + dp(17)), c, 11, TEXT_2, anchor="mm")
        cx += w_ + dp(10)
    text(d, (dp(24), H - dp(120)), "City search by Open-Meteo", 9, TEXT_3)
    nav_bar(img, "Search")
    home_indicator(img)
    return img


def screen_saved():
    img = sky("dusk")
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(img)
    glass(img, (dp(16), dp(44), W - dp(16), dp(112)), radius=20, tint=0.80)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(34), dp(54)), "Saved Cities", 22, TEXT, bold=True)
    text(d, (dp(34), dp(84)), "Three places, always current", 11, TEXT_3)
    icon_round(d, W - dp(34), dp(70), dp(18), (*CYAN, 40), (*CYAN, 140))
    text(d, (W - dp(34), dp(68)), "+", 16, CYAN_SOFT, anchor="mm", bold=True)

    y = dp(124)
    cards = [("Srinagar", "Partly cloudy", "24°", "H 27°  L 15°", AQI_SAT, "AQI 118"),
             ("Leh", "Clear", "18°", "H 21°  L 6°", AQI_OK, "AQI 42"),
             ("Mumbai", "Rain showers", "29°", "H 31°  L 25°", AQI_MOD, "AQI 132")]
    for i, (city, cond, temp, range_, aqi_col, aqi) in enumerate(cards):
        hy = dp(96)                      # one height, one grid for every card
        glass(img, (dp(16), y, W - dp(16), y + hy), radius=26, tint=0.70)
        d = ImageDraw.Draw(img, "RGBA")
        text(d, (dp(36), y + dp(14)), city, 17, TEXT, bold=True)
        text(d, (dp(36), y + dp(38)), cond, 11, TEXT_2)
        text(d, (W - dp(36), y + dp(8)), temp, 30, TEXT, anchor="ra", bold=True)
        text(d, (dp(36), y + dp(56)), range_, 9, TEXT_3)
        dot(d, dp(40), y + dp(77), dp(3.5), aqi_col)
        text(d, (dp(50), y + dp(71)), aqi + " · CPCB", 9, aqi_col)
        # drag handle
        for k in range(2):
            d.line([(W - dp(22), y + dp(28) + k * dp(5)), (W - dp(12), y + dp(28) + k * dp(5))], fill=TEXT_3, width=dp(1.2))
        y += hy + dp(12)
    text(d, (dp(24), H - dp(120)), "Reorder by dragging the handle · swipe to remove", 9, TEXT_3)
    nav_bar(img, "Saved")
    home_indicator(img)
    return img


def screen_city():
    img = sky("day")
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(img)
    chevron(d, dp(34), dp(78), 16, TEXT_2)
    # Title plate, matching the app: the city name sits over the brightest part
    # of the day sky, where it measured 2.6:1 on the bare backdrop.
    glass(img, (dp(52), dp(50), W - dp(16), dp(110)), radius=24, tint=0.80)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(68), dp(60)), "Leh", 20, TEXT, bold=True)
    text(d, (dp(68), dp(86)), "Ladakh, India", 10, TEXT_3)

    hy0 = dp(122)
    glass(img, (dp(16), hy0, W - dp(16), hy0 + dp(196)), radius=30, tint=0.74, blur=26)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(38), hy0 + dp(24)), "CLEAR SKY", 10, CYAN_SOFT, bold=True)
    text(d, (dp(36), hy0 + dp(44)), "18°", 68, TEXT, bold=True)
    text(d, (dp(40), hy0 + dp(124)), "Feels like 17°   H 21°   L 6°", 11, TEXT_2)
    ax, ay = W - dp(110), hy0 + dp(84)
    for k in range(5):
        d.ellipse([ax - dp(40) + k * dp(2), ay - dp(40) + k * dp(2), ax + dp(40) - k * dp(2), ay + dp(40) - k * dp(2)],
                  outline=(255, 214, 140, 20 + k * 8), width=dp(1.2))
    d.ellipse([ax - dp(22), ay - dp(22), ax + dp(22), ay + dp(22)], fill=(255, 206, 122, 235))
    text(d, (dp(38), hy0 + dp(158)), "Local time 14:02 · IST", 9, TEXT_3)
    pill(d, (W - dp(160), hy0 + dp(146), W - dp(38), hy0 + dp(174)), 14, (255, 255, 255, 12), outline=(190, 224, 255, 50))
    text(d, (W - dp(99), hy0 + dp(160)), "Set as home", 9, CYAN_SOFT, anchor="mm")

    # Section headers live inside their cards in the app, so they are drawn
    # inside the card here too rather than on the bare sky.
    y = hy0 + dp(214)
    glass(img, (dp(16), y, W - dp(16), y + dp(132)), radius=26, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(38), y + dp(16)), "NEXT 24 HOURS", 11, TEXT_3, bold=True)
    text(d, (W - dp(38), y + dp(16)), "Details", 11, CYAN, anchor="ra")
    for i, (h, t) in enumerate([("Now", "18°"), ("17", "17°"), ("18", "15°"), ("19", "13°"), ("20", "11°")]):
        cx = dp(52) + i * dp(66)
        text(d, (cx, y + dp(46)), h, 10, TEXT_3, anchor="ma")
        dot(d, cx, y + dp(74), dp(5), (255, 206, 122, 220) if i < 3 else (200, 225, 245, 110))
        text(d, (cx, y + dp(86)), t, 12, TEXT, anchor="ma")

    y += dp(148)
    glass(img, (dp(16), y, W - dp(16), y + dp(190)), radius=26, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(38), y + dp(16)), "7-DAY OUTLOOK", 11, TEXT_3, bold=True)
    days = [("Today", "Clear", 21, 6), ("Thu", "Sunny", 20, 5), ("Fri", "Cloudy", 16, 4),
            ("Sat", "Snow", 9, -1), ("Sun", "Clear", 12, 0)]
    for i, (day, cond, hi, lo) in enumerate(days):
        ry = y + dp(40) + i * dp(30)
        text(d, (dp(38), ry), day, 11, TEXT if i == 0 else TEXT_2)
        text(d, (dp(110), ry), cond, 10, TEXT_3)
        # range bar
        bx0, bx1 = dp(210), W - dp(96)
        frac0 = (lo + 5) / 30; frac1 = (hi + 5) / 30
        pill(d, (bx0, ry + dp(7), bx1, ry + dp(11)), 3, (255, 255, 255, 20))
        pill(d, (bx0 + (bx1 - bx0) * frac0, ry + dp(7), bx0 + (bx1 - bx0) * frac1, ry + dp(11)), 3,
             (91, 216, 245, 190) if i < 2 else (190, 224, 255, 120))
        text(d, (W - dp(34), ry), f"{hi}°", 11, TEXT, anchor="ra")
    nav_bar(img, "Home")
    home_indicator(img)
    return img


def screen_widgets():
    img = sky("night")
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(img)
    chevron(d, dp(28), dp(68), 14, TEXT_2)
    text(d, (dp(46), dp(54)), "Widget reliability", 20, TEXT, bold=True)
    text(d, (dp(24), dp(88)), "What SKYORA can see about background refresh.", 10, TEXT_3)

    y = dp(120)
    # health hero
    glass(img, (dp(16), y, W - dp(16), y + dp(116)), radius=26, tint=0.74)
    d = ImageDraw.Draw(img, "RGBA")
    d.arc([dp(34), y + dp(18), dp(104), y + dp(88)], start=-90, end=150, fill=WARNING, width=dp(5))
    text(d, (dp(69), y + dp(48)), "2 h", 15, WARNING, anchor="mm", bold=True)
    text(d, (dp(69), y + dp(62)), "ago", 7, TEXT_3, anchor="mm")
    text(d, (dp(120), y + dp(24)), "Refreshing with retries", 14, WARNING, bold=True)
    text(d, (dp(120), y + dp(46)), "The widget is showing cached data.", 10, TEXT_2)
    pill(d, (dp(120), y + dp(70), dp(226), y + dp(100)), 15, (91, 216, 245, 220))
    text(d, (dp(173), y + dp(85)), "Refresh now", 10, (8, 24, 38), anchor="mm", bold=True)

    y += dp(134)
    section_header(d, dp(24), y, "If updates feel late")
    y += dp(22)
    glass(img, (dp(16), y, W - dp(16), y + dp(170)), radius=24, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(34), y + dp(18)), "Xiaomi / Redmi / POCO", 12, TEXT, bold=True)
    for i, line in enumerate(["Settings › Apps › Manage apps › SKYORA ›", "Battery saver → No restrictions, and enable", "Autostart."]):
        text(d, (dp(34), y + dp(38) + i * dp(16)), line, 10, TEXT_2)
    pill(d, (dp(34), y + dp(98), W - dp(34), y + dp(134)), 18, (255, 255, 255, 12), outline=(91, 216, 245, 110))
    text(d, (W // 2, y + dp(116)), "Open auto-start settings  ↗", 11, CYAN_SOFT, anchor="mm")
    text(d, (dp(34), y + dp(146)), "These screens differ by device; SKYORA can't change them for you.", 8, TEXT_3)

    y += dp(190)
    section_header(d, dp(24), y, "System")
    y += dp(22)
    glass(img, (dp(16), y, W - dp(16), y + dp(150)), radius=24, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    rows = [("Battery optimization", "Optimized"), ("Background usage", "Allowed"),
            ("Widgets on home screen", "2"), ("Last successful update", "2 h ago")]
    for i, (l, v) in enumerate(rows):
        ry = y + dp(24) + i * dp(35)
        text(d, (dp(34), ry), l, 11, TEXT_2)
        col = WARNING if i == 0 else TEXT
        text(d, (W - dp(34), ry), v, 11, col, anchor="ra")
        if i < 3:
            d.line([(dp(34), ry + dp(24)), (W - dp(34), ry + dp(24))], fill=(190, 224, 255, 26), width=dp(1))
    home_indicator(img)
    return img


def screen_permission():
    """780 dp tall. Budget: header 44 · art 200 · text 120 · card 150 · CTAs 96."""
    img = sky("night")
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(img)
    cx, cy = W // 2, dp(228)
    for k in range(4):
        d.ellipse([cx - dp(50) - k * dp(24), cy - dp(50) - k * dp(24),
                   cx + dp(50) + k * dp(24), cy + dp(50) + k * dp(24)],
                  outline=(91, 216, 245, 50 - k * 9), width=dp(1.2))
    d.ellipse([cx - dp(24), cy - dp(32), cx + dp(24), cy + dp(12)], fill=CYAN_SOFT)
    d.ellipse([cx - dp(9), cy - dp(14), cx + dp(9), cy + dp(2)], fill=MIDNIGHT)

    text(d, (W // 2, dp(370)), "Your Location,", 25, TEXT, bold=True, anchor="ma")
    text(d, (W // 2, dp(402)), "Your Weather", 25, TEXT, bold=True, anchor="ma")
    para(d, (W // 2, dp(444)),
         "Optional location access gives precise local forecasts. You can still search any city without it.",
         13, TEXT_2, maxw=W - dp(88), anchor="ma")

    gy = dp(518)
    glass(img, (dp(20), gy, W - dp(20), gy + dp(144)), radius=24, tint=0.74)
    d = ImageDraw.Draw(img, "RGBA")
    rows = [("Local forecast", "Conditions where you actually are", True),
            ("Approximate is fine", "Coarser fix, less precise", False),
            ("Only while using the app", "No background location, ever", True)]
    for i, (t1, t2, on) in enumerate(rows):
        ry = gy + dp(15) + i * dp(44)
        text(d, (dp(40), ry), t1, 12, TEXT)
        text(d, (dp(40), ry + dp(17)), t2, 8.5, TEXT_3)
        sx = W - dp(96)
        pill(d, (sx, ry + dp(3), sx + dp(40), ry + dp(25)), 11,
             (91, 216, 245, 200) if on else (255, 255, 255, 24))
        knob_x = sx + dp(26) if on else sx + dp(4)
        d.ellipse([knob_x, ry + dp(6), knob_x + dp(16), ry + dp(22)], fill=(8, 24, 38) if on else TEXT_2)

    # CTAs: primary 706..752, link 762
    pill(d, (dp(20), dp(674), W - dp(20), dp(722)), 24, (*CYAN, 235), None)
    text(d, (W // 2, dp(698)), "Allow location", 14, (8, 24, 38), anchor="mm", bold=True)
    text(d, (W // 2, dp(738)), "Choose a city instead", 10.5, TEXT_2, anchor="mm")
    home_indicator(img)
    return img


def screen_splash():
    img = sky("night")
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(img)
    cx, cy = W // 2, dp(560)
    # halo
    for k in range(6):
        d.ellipse([cx - dp(64) - k * dp(14), cy - dp(64) - k * dp(14), cx + dp(64) + k * dp(14), cy + dp(64) + k * dp(14)],
                  outline=(91, 216, 245, 22 - k * 3), width=dp(1))
    # glass mark
    glass(img, (cx - dp(64), cy - dp(64), cx + dp(64), cy + dp(64)), radius=30, tint=0.0, blur=24)
    d = ImageDraw.Draw(img, "RGBA")
    d.ellipse([cx - dp(34), cy - dp(34), cx + dp(34), cy + dp(34)], fill=(91, 216, 245, 220))
    d.ellipse([cx - dp(12), cy - dp(12), cx + dp(14), cy + dp(16)], fill=(9, 22, 42, 235))
    text(d, (cx, cy + dp(92)), "SKYORA", 28, TEXT, bold=True, anchor="ma")
    text(d, (cx, cy + dp(126)), "Weather for a better tomorrow", 11, TEXT_3, anchor="ma")
    for i in range(3):
        dot(d, cx - dp(16) + i * dp(16), cy + dp(166), dp(3), (91, 216, 245, 200 - i * 60))
    home_indicator(img)
    return img


def spec_sheet():
    """Material + typography sheet, laid out to a fixed 780 dp budget."""
    img = Image.blend(Image.new("RGB", (W, H), MIDNIGHT), sky("night"), 0.6)
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(img)
    text(d, (dp(24), dp(52)), "SKYORA", 22, TEXT, bold=True)
    text(d, (dp(24), dp(84)), "Glass system · as built", 11, CYAN)
    text(d, (dp(24), dp(102)), "Additive: no feature, screen or setting is removed.", 8.5, TEXT_3)

    # 1 layers
    y = dp(126)
    text(d, (dp(24), y), "1 · THE STACK", 9, TEXT_3, bold=True)
    glass(img, (dp(16), y + dp(18), W - dp(16), y + dp(136)), radius=22, tint=0.74)
    d = ImageDraw.Draw(img, "RGBA")
    steps = [("Backdrop", "sky gradient + sun/moon bloom, live"),
             ("Body", "midnight 70–80%, 20–30% sky visible"),
             ("Specular", "white top edge, 58 → 0 by 42%"),
             ("Hairline", "1 px, white 18%"),
             ("No blur", "procedural sky needs none")]
    for i, (a, b) in enumerate(steps):
        ry = y + dp(30) + i * dp(21)
        pill(d, (dp(34), ry + dp(2), dp(50), ry + dp(12)), 5, (91, 216, 245, 45))
        text(d, (dp(42), ry + dp(7)), str(i + 1), 7, CYAN_SOFT, anchor="mm")
        text(d, (dp(58), ry), a, 10, TEXT, bold=True)
        text(d, (dp(126), ry + dp(1)), b, 8.5, TEXT_3)

    # 2 elevation
    y = dp(280)
    text(d, (dp(24), y), "2 · ELEVATION", 9, TEXT_3, bold=True)
    for i, (label, tint, blur_) in enumerate([("rest 70%", 0.70, 18), ("raised 74%", 0.74, 22), ("sheet 80%", 0.80, 26)]):
        x0 = dp(16) + i * dp(116)
        glass(img, (x0, y + dp(16), x0 + dp(106), y + dp(76)), radius=20, tint=tint, blur=blur_)
        d = ImageDraw.Draw(img, "RGBA")
        text(d, (x0 + dp(53), y + dp(46)), label, 8, TEXT_2, anchor="mm")

    # 3 type
    y = dp(376)
    text(d, (dp(24), y), "3 · TYPE", 9, TEXT_3, bold=True)
    text(d, (dp(24), y + dp(16)), "24°", 44, TEXT, bold=True)
    text(d, (dp(150), y + dp(30)), "Hero 44–54sp, −1 tracking", 8.5, TEXT_3)
    text(d, (dp(24), y + dp(68)), "Partly cloudy", 16, TEXT)
    text(d, (dp(150), y + dp(72)), "Title 16–18sp", 8.5, TEXT_3)
    text(d, (dp(24), y + dp(92)), "NEXT 24 HOURS", 8.5, CYAN_SOFT, bold=True)
    text(d, (dp(150), y + dp(92)), "Section 8.5sp caps, +0.12em", 8.5, TEXT_3)

    # 4 AQI bands
    y = dp(492)
    text(d, (dp(24), y), "4 · CPCB BANDS", 9, TEXT_3, bold=True)
    bands = [("Good", AQI_OK), ("Satisf.", AQI_SAT), ("Moderate", AQI_MOD),
             ("Poor", (240, 113, 103)), ("V.poor", (181, 139, 232)), ("Severe", (193, 84, 110))]
    x = dp(16)
    for name, col in bands:
        w_ = dp(53)
        pill(d, (x, y + dp(16), x + w_, y + dp(46)), 10, (*col, 40), outline=(*col, 150), width=dp(1))
        pill(d, (x, y + dp(22), x + dp(3.5), y + dp(40)), 2, col)
        text(d, (x + w_ / 2, y + dp(33)), name, 7, col, anchor="mm")
        x += w_ + dp(3.5)

    # 5 motion + 6 invariants
    y = dp(576)
    text(d, (dp(24), y), "5 · MOTION", 9, TEXT_3, bold=True)
    glass(img, (dp(16), y + dp(16), W - dp(16), y + dp(84)), radius=20, tint=0.70)
    d = ImageDraw.Draw(img, "RGBA")
    text(d, (dp(34), y + dp(28)), "Cards lift 1 dp and brighten on press (180 ms).", 9, TEXT_2)
    text(d, (dp(34), y + dp(44)), "No blur pass: the procedural sky is already smooth.", 9, TEXT_2)
    text(d, (dp(34), y + dp(62)), "Remove animations + high contrast flatten it to navy.", 9, CYAN_SOFT)

    y = dp(682)
    text(d, (dp(24), y), "6 · WHAT DOES NOT CHANGE", 9, TEXT_3, bold=True)
    text(d, (dp(24), y + dp(18)), "Same data, screens and honesty rules — AQI still labelled", 8.5, TEXT_2)
    text(d, (dp(24), y + dp(32)), "as calculated, no fake alerts, no new permissions.", 8.5, TEXT_2)
    text(d, (dp(24), y + dp(50)), "TEXT_3 worst case 4.67:1 over every day sky stop.", 8.5, CYAN_SOFT)
    home_indicator(img)
    return img


def contact_sheet(images, labels, out, cols=4, scale=0.34):
    th = int(H * scale); tw = int(W * scale)
    pad = 18
    rows = math.ceil(len(images) / cols)
    sheet = Image.new("RGB", (cols * (tw + pad) + pad, rows * (th + pad + 26) + pad), (10, 14, 22))
    d = ImageDraw.Draw(sheet)
    for i, (im, label) in enumerate(zip(images, labels)):
        r, c = divmod(i, cols)
        x = pad + c * (tw + pad); y = pad + r * (th + pad + 26)
        sheet.paste(im.resize((tw, th), Image.LANCZOS), (x, y))
        d.rounded_rectangle([x, y, x + tw, y + th], radius=12, outline=(60, 80, 105), width=2)
        d.text((x + tw // 2, y + th + 8), label, font=font(15), fill=(190, 210, 230), anchor="ma")
    sheet.save(out, quality=94)
    return out


if __name__ == "__main__":
    outdir = os.path.dirname(os.path.abspath(__file__))
    os.makedirs(outdir, exist_ok=True)
    screens = {
        "01-home.png": screen_home("day"),
        "02-home-night.png": screen_home("night"),
        "03-onboarding-forecast.png": screen_onboarding(0),
        "04-onboarding-background.png": screen_onboarding(3),
        "05-settings.png": screen_settings(),
        "06-search.png": screen_search(),
        "07-saved.png": screen_saved(),
        "08-city.png": screen_city(),
        "09-widgets.png": screen_widgets(),
        "10-permission.png": screen_permission(),
        "11-splash.png": screen_splash(),
        "12-system.png": spec_sheet(),
    }
    made = []
    for name, im in screens.items():
        path = os.path.join(outdir, name)
        im.save(path, quality=95)
        made.append((path, name))
        print("wrote", path)
    contact_sheet(
        [im for name, im in screens.items()],
        [name.replace(".png", "").replace("-", " ") for name in screens],
        os.path.join(outdir, "00-all-screens.png"),
    )
    print("wrote contact sheet")
