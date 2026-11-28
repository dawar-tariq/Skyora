# SKYORA — Glassmorphism Redesign Preview

Proposal artwork for the round-8 UI redesign. **Nothing here is compiled into the app** —
these are renderer output, not Compose screenshots. Approval gate: no Kotlin changes until
the design is signed off.

## Files

| File | Screen |
|---|---|
| `00-all-screens.png` | All 12 screens on one sheet |
| `00-hero.png` | Home · Settings · Onboarding-background · Widget reliability, larger |
| `01-home.png` | Home, day |
| `02-home-night.png` | Home, night |
| `03-onboarding-forecast.png` | Onboarding, page 1 |
| `04-onboarding-background.png` | Onboarding, page 4 (background updates) |
| `05-settings.png` | Settings |
| `06-search.png` | Search |
| `07-saved.png` | Saved cities |
| `08-city.png` | City detail (Leh) |
| `09-widgets.png` | Widget reliability |
| `10-permission.png` | Location permission |
| `11-splash.png` | Splash |
| `12-system.png` | Glass system spec sheet |

All screens are 360 × 780 dp at 3×.

## Design tokens

### Palette

| Token | Hex | Use |
|---|---|---|
| `INK` | `#071120` | Deepest backdrop |
| `MIDNIGHT` | `#09162A` | Night backdrop |
| `NAVY` | `#12263E` | Base surface |
| `NAVY_SOFT` | `#142B44` | Raised surface |
| `CYAN` | `#5BD8F5` | Primary accent, active state |
| `CYAN_SOFT` | `#8FE9FF` | Accent text on dark glass |
| `TEXT` | `#F3F8FF` | Primary text |
| `TEXT_2` | `#D3E1F0` | Secondary text |
| `TEXT_3` | `#ACC0D6` | Tertiary text |
| `WARNING` | `#FFC46B` | Degraded / attention |

Text ramp contrast, measured against the brightest rendered glass card (`#204D74`) and the
darkest (`#112C45`):

| Token | Day surface | Night surface |
|---|---|---|
| `TEXT` | 8.29 | 13.39 |
| `TEXT_2` | 6.65 | 10.75 |
| `TEXT_3` | 4.74 | 7.66 |

All three clear WCAG AA (4.5:1) on both. The earlier `#7C90A9` tertiary measured **2.70:1**
on the day surface and was replaced.

### AQI bands (CPCB)

| Band | Hex |
|---|---|
| Good | `#6FCF97` |
| Satisfactory | `#E8D06A` |
| Moderate | `#F5A55F` |
| Poor | `#F07167` |
| Very poor | `#B58BE8` |
| Severe | `#C1546E` |

### Glass stack

1. **Backdrop** — sky gradient plus sun/moon bloom; live, not a static asset.
2. **Blur** — 18–24 dp, sampled once per screen, never per card.
3. **Tint** — navy at 10–18% (resting 10, raised 14, sheet 18).
4. **Specular** — 2 dp white top edge, alpha 58 → 0.
5. **Hairline** — 1 px white at 18%.

Radii: 22–30 dp.

## Layout discipline

Content column ends at 680 dp; the floating nav occupies 696–754 dp of the 780 dp canvas.
Every screen in this set is laid out bottom-up against named anchors with text measured via
real font metrics — floating coordinates caused repeated overflow during drafting.

## Motion

Cards lift 1 dp and brighten on press (180 ms). `Remove animations` and
reduce-transparency are honoured, falling back to flat navy surfaces.

## Regenerating

Requires Pillow and numpy:

```bash
python3 -m venv /tmp/venv && /tmp/venv/bin/pip install pillow numpy
/tmp/venv/bin/python docs/design/glass-preview/render.py
```

Fonts: DejaVu Sans / DejaVu Sans Bold.
