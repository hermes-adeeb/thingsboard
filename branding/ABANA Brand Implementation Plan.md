# ABANA Brand Implementation Plan

## Context

The marketing team provided `branding/abana_brand_guide.md` defining the ABANA brand identity (green color palette, Cairo/Inter fonts, bilingual RTL/LTR, custom logo). This plan rebrands the ThingsBoard frontend from its default blue/indigo theme to the ABANA green identity. ThingsBoard open-source has no runtime white-labeling, so all changes are at the source level in `ui-ngx/`.

---

## Step 1: Update Color Palette (Foundation)

### `ui-ngx/src/scss/constants.scss`
Replace the 5 color variables:
```
$tb-primary-color:       #305680 --> #1A6B3C   (ABANA primary green)
$tb-secondary-color:     #527dad --> #2E9158   (ABANA light green)
$tb-hue3-color:          #a7c1de --> #8FD4A8   (light green tint)
$tb-dark-primary-color:  #9fa8da --> #5DBF7E   (bright green for dark theme)
$tb-primary-color-light: #7986cb --> #3CA866   (medium green)
```

### `ui-ngx/src/theme.scss`
Replace `$tb-mat-indigo` palette with green-based Material M2 palette:
| Slot | New Value |
|------|-----------|
| 50 | #E8F5E9 |
| 100 | #C8E6C9 |
| 200 | #A5D6A7 |
| 300 | `$tb-primary-color-light` |
| 400 | #2E9158 |
| 500 | `$tb-primary-color` |
| 600 | `$tb-secondary-color` |
| 700 | #114D2B |
| 800 | #0D3D22 |
| 900 | #082D18 |
| A100 | `$tb-hue3-color` |
| A200 | #4CAF50 |
| A400 | #2E7D32 |
| A700 | #1B5E20 |

Contrast: slots 50-200, A100 use `rgba(black, 0.87)`. All others use `white`.

Same approach for `$tb-dark-mat-indigo`.

Replace accent palette from deep-orange to gold (#C89B2A) for the `$tb-accent` palette.

### Global `#305680` replacement
80 occurrences across 33 files in `ui-ngx/src/`. Bulk find-and-replace `#305680` -> `#1A6B3C` across all file types (`.scss`, `.ts`, `.html`, `.svg`, `.json`).

### Other hardcoded colors in `styles.scss`
- Link color `#106cc8` -> `#1A6B3C`
- Hover border `#4054b2` -> `#114D2B`

---

## Step 2: Font Integration (Cairo + Inter)

### `ui-ngx/src/index.html`
Add Google Fonts import in `<head>`:
```html
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&family=Cairo:wght@400;600;700&display=swap" rel="stylesheet">
```

### `ui-ngx/src/styles.scss`
Update font-family on body:
```scss
font-family: 'Inter', 'Cairo', 'Roboto', sans-serif;
```

### `ui-ngx/src/theme.scss`
Update Material typography config `$font-family` to `'Inter', 'Cairo', sans-serif`.

---

## Step 3: Logo Replacement

### Replace SVG files (keep same filenames)
- `ui-ngx/src/assets/logo_title_white.svg` - Replace content with ABANA text-based SVG placeholder (white text "ABANA" on transparent)
- `ui-ngx/src/assets/logo_white.svg` - Same, icon-only variant

No code changes needed since all references use these same paths.

### Login page logo link
**`ui-ngx/src/app/modules/login/pages/login/login.component.html:23`**
Change `link="https://thingsboard.io" target="_blank"` to `link="https://www.abana.com.sa" target="_blank"`.

---

## Step 4: Page Title, Favicon, Loading Spinner

### `ui-ngx/src/index.html`
- Title: `ThingsBoard` -> `ABANA`
- Favicon: `thingsboard.ico` -> `abana.ico` (create a green placeholder `.ico`)
- Loading spinner color: `rgb(43,160,199)` -> `#1A6B3C`
- Background: keep `#eee` or adjust to `#F5F7F5` (ABANA off-white)

### `ui-ngx/src/environments/environment.ts` and `environment.prod.ts`
- `appTitle: 'ThingsBoard'` -> `appTitle: 'ABANA'`

---

## Step 5: RTL Support for Arabic

### `ui-ngx/src/app/core/settings/settings.utils.ts` (after line 40)
Add `dir` attribute based on detected language:
```typescript
const rtlLangs = ['ar', 'fa', 'he', 'ur'];
const langBase = detectedSupportedLang.split('_')[0];
document.documentElement.dir = rtlLangs.includes(langBase) ? 'rtl' : 'ltr';
```

### `ui-ngx/src/styles.scss`
Add `[dir="rtl"]` overrides for:
- Font-family switch to Cairo-first
- Text alignment
- Flipped margins/paddings on sidebars, toolbars
- Arrow icon mirroring

Angular Material components already respect `dir="rtl"` on `<html>`, so most layout flipping is automatic.

---

## Step 6: Login Page Polish

### `ui-ngx/src/app/modules/login/pages/login/login.component.scss`
- Background `#eee` -> `#F5F7F5` (ABANA off-white)

The sign-in button (`color="accent"`) will automatically pick up the new gold accent palette from Step 1.

---

## Files to Modify (Summary)

| File | Change |
|------|--------|
| `ui-ngx/src/scss/constants.scss` | Color variables |
| `ui-ngx/src/theme.scss` | Material palette + typography |
| `ui-ngx/src/styles.scss` | Font-family, link colors, RTL overrides |
| `ui-ngx/src/index.html` | Title, favicon, fonts, spinner color |
| `ui-ngx/src/environments/environment.ts` | App title |
| `ui-ngx/src/environments/environment.prod.ts` | App title |
| `ui-ngx/src/app/core/settings/settings.utils.ts` | RTL direction |
| `ui-ngx/src/app/modules/login/pages/login/login.component.html` | Logo link |
| `ui-ngx/src/app/modules/login/pages/login/login.component.scss` | Background color |
| `ui-ngx/src/assets/logo_title_white.svg` | Replace with ABANA logo |
| `ui-ngx/src/assets/logo_white.svg` | Replace with ABANA logo |
| `ui-ngx/src/thingsboard.ico` -> `ui-ngx/src/abana.ico` | Favicon |
| 33 files with `#305680` | Bulk color replacement |

---

## Verification

1. Build frontend: `cd ui-ngx && yarn start`
2. Check login page: green theme, ABANA logo, gold sign-in button
3. Check home page sidebar: green navigation, ABANA logo
4. Check dashboard pages: green accents on widgets, cards
5. Switch locale to Arabic (`ar_AE`): verify RTL layout, Cairo font
6. Check dark theme if applicable
7. Verify loading spinner is green on initial page load
8. Check browser tab shows "ABANA" title and new favicon
