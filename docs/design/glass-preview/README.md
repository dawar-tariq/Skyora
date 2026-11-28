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

### Glass stack (as built)

1. **Backdrop** — sky gradient plus sun/moon bloom; live, not a static asset.
2. **Body** — darkest navy (`#09162A`) at 72 / 78 / 84% for resting, raised and
   sheet. The remaining 28 / 22 / 16% is what the sky shows through. No gaussian
   blur is used: the backdrop is procedural gradients and circles, so a blurred
   sample would look identical to what is already underneath, at real cost per
   frame. See "Tint: measured, not eyeballed" below.
3. **Specular** — white wash from the top edge, alpha 58 → 0 by 42% of the height.
4. **Hairline** — 1 px white at 18%.

Radii: 22–30 dp.

#### Tint: measured, not eyeballed

The proposal sheet specified 10 / 14 / 18% navy tints. Those were rendered, then
measured against the real `SkyPalettes` values rather than a flat placeholder.
The brightest daylight sky stop is `#88949C` (overcast day); at a 10% tint the
tertiary text colour lands at **2.89:1** — it looks like glass and fails WCAG AA.

Solving for the least tint that keeps every card above 4.5:1 puts the floor at a
**70% navy body**, i.e. 30% of the sky showing through. That is what shipped:

| Level | Body alpha | Sky visible | Worst-case `TEXT_3` |
|---|---|---|---|
| resting | 0.70 | 30% | 4.67:1 |
| raised | 0.74 | 26% | 5.20:1 |
| sheet | 0.80 | 20% | 6.15:1 |

Worst case is measured across every daylight sky stop in `SkyPalettes.kt` with
the sun bloom composited over them (the bloom is decisive: it brightens the
backdrop behind the card). Sweeping the ramp with the glow included: 0.68
lands at 4.39:1 — below AA — and 0.70 at 4.67:1. So 0.70 is the glassiest
value that passes, and it is the resting level. An earlier solve that ignored
the bloom produced 0.72/0.78/0.84; those numbers are superseded by the table
above.

The glass still reads as glass — the sky shifts through it as the day moves —
but it is calibrated against the app's real palette instead of a mock-up.

## Layout discipline

Content column ends at 680 dp; the floating nav occupies 696–754 dp of the 780 dp canvas.
Every screen in this set is laid out bottom-up against named anchors with text measured via
real font metrics — floating coordinates caused repeated overflow during drafting.

## Motion

Cards lift 1 dp and brighten on press (180 ms). Both are driven by one animation
spec so they arrive together.

Reduce-transparency and reduce-motion are read from the platform in
`MainActivity`: `ANIMATOR_DURATION_SCALE == 0` (Remove animations) drives both,
and high-contrast text also flattens the glass to opaque navy. When flattened,
cards keep their layout and simply stop being see-through.

## Status

Built on branch `arena/70508a78-skyora`. The logo (`ic_brand_mark`) is untouched:
the redesign changes surfaces, type and navigation only.

## Verification

Contrast is measured on the rendered output, not asserted. Every screen's plate
regions were sampled and checked against the text ramp:

| Screen | worst `TEXT` | worst `TEXT_2` | worst `TEXT_3` |
|---|---|---|---|
| home (day) | 9.32 | 7.48 | 5.34 |
| home (night) | 9.39 | 7.54 | 5.37 |
| onboarding | 10.31 | 8.28 | 5.90 |
| settings | 11.11 | 8.92 | 6.36 |
| search | 9.01 | 7.23 | 5.16 |
| saved | 12.27 | 9.85 | 7.02 |
| city | 9.38 | 7.53 | 5.37 |
| widgets | 11.28 | 9.05 | 6.46 |
| permission | 11.11 | 8.92 | 6.36 |
| splash | 11.11 | 8.92 | 6.36 |

All above 4.5:1. Bare-backdrop text (screen titles, section labels, the city
name) is given a glass plate precisely because it measured 1.85-2.60:1 without
one.

## Regenerating

Requires Pillow and numpy:

```bash
python3 -m venv /tmp/venv && /tmp/venv/bin/pip install pillow numpy
/tmp/venv/bin/python docs/design/glass-preview/render.py
```

Fonts: DejaVu Sans / DejaVu Sans Bold.
