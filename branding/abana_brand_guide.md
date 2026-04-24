# ABANA Brand Implementation Guide

> A developer reference for replicating the ABANA brand identity on a website.

---

## 1. Brand Overview

| Property       | Value                                                                 |
|----------------|-----------------------------------------------------------------------|
| Brand Name     | ABANA / أبانا                                                         |
| Founded        | 1977                                                                  |
| Industry       | Technology, Digital Transformation, Business Solutions                |
| Market         | Government & Private Sectors — Saudi Arabia                           |
| Tagline (EN)   | "Your Strategic Technology Partner for Digital Transformation"        |
| Tagline (AR)   | "شريكك التقني نحو التحول الرقمي"                                       |
| Website        | https://www.abana.com.sa                                              |

---

## 2. Color Palette

Use these colors consistently across all UI elements.

```css
:root {
  /* Primary */
  --color-primary:        #1A6B3C;  /* Deep Saudi Green — logo, CTAs, headers */
  --color-primary-dark:   #114D2B;  /* Hover states, footer background */
  --color-primary-light:  #2E9158;  /* Accent highlights, icons */

  /* Neutrals */
  --color-white:          #FFFFFF;  /* Page background, card surfaces */
  --color-off-white:      #F5F7F5;  /* Section alternate backgrounds */
  --color-text-primary:   #1A1A1A;  /* Body text */
  --color-text-secondary: #5A6472;  /* Subtitles, captions */
  --color-border:         #DDE3DD;  /* Dividers, card borders */

  /* Accent */
  --color-gold:           #C89B2A;  /* Awards, highlights, badges */
}
```

> **Why green?** Green represents Saudi Arabia's national identity, trust, reliability, and keenness — all central to ABANA's brand promise.

---

## 3. Typography

ABANA's website uses a clean, professional bilingual type system.

```css
/* Load fonts */
@import url('https://fonts.googleapis.com/css2?family=Cairo:wght@400;600;700&family=Inter:wght@400;500;600;700&display=swap');

:root {
  /* Arabic (RTL) */
  --font-arabic:    'Cairo', sans-serif;

  /* English (LTR) */
  --font-english:   'Inter', sans-serif;

  /* Scale */
  --text-xs:    0.75rem;   /* 12px */
  --text-sm:    0.875rem;  /* 14px */
  --text-base:  1rem;      /* 16px */
  --text-lg:    1.125rem;  /* 18px */
  --text-xl:    1.25rem;   /* 20px */
  --text-2xl:   1.5rem;    /* 24px */
  --text-3xl:   1.875rem;  /* 30px */
  --text-4xl:   2.25rem;   /* 36px */
  --text-hero:  3rem;      /* 48px — hero sections */
}
```

### Usage Rules
- Use **Cairo** for all Arabic text and **Inter** for English.
- Hero headings: `var(--text-hero)`, `font-weight: 700`, color `var(--color-primary)`.
- Section headings: `var(--text-3xl)`, `font-weight: 600`.
- Body copy: `var(--text-base)`, `font-weight: 400`, color `var(--color-text-primary)`.
- Never mix fonts in the same sentence.

---

## 4. Logo Usage

```
Logo variants:
  - Primary:    Green logo on white background
  - Reversed:   White logo on green background (for dark headers/footers)
  - Monochrome: Single-color version for embossing or black-and-white print

Minimum size:    120px wide (web), 30mm (print)
Clear space:     At least 1× the height of the "A" letterform on all sides
Do NOT:
  - Recolor the logo
  - Stretch or distort
  - Add drop shadows
  - Place on low-contrast backgrounds
  - Use below minimum size
```

---

## 5. Layout & Spacing

```css
:root {
  --spacing-xs:   4px;
  --spacing-sm:   8px;
  --spacing-md:   16px;
  --spacing-lg:   24px;
  --spacing-xl:   40px;
  --spacing-2xl:  64px;
  --spacing-3xl:  96px;

  --container-max: 1280px;
  --section-padding: var(--spacing-3xl) var(--spacing-xl);

  --border-radius-sm:  4px;
  --border-radius-md:  8px;
  --border-radius-lg:  16px;
  --border-radius-pill: 999px;
}
```

- Use a **12-column grid** with `gap: 24px`.
- Max container width: `1280px`, centered with `margin: 0 auto`.
- Sections alternate between `--color-white` and `--color-off-white` backgrounds.

---

## 6. Components

### Primary Button
```css
.btn-primary {
  background-color: var(--color-primary);
  color: var(--color-white);
  padding: 12px 28px;
  border-radius: var(--border-radius-pill);
  font-weight: 600;
  font-size: var(--text-base);
  border: none;
  cursor: pointer;
  transition: background-color 0.2s ease;
}
.btn-primary:hover {
  background-color: var(--color-primary-dark);
}
```

### Outlined Button
```css
.btn-outline {
  background-color: transparent;
  color: var(--color-primary);
  border: 2px solid var(--color-primary);
  padding: 10px 26px;
  border-radius: var(--border-radius-pill);
  font-weight: 600;
  transition: all 0.2s ease;
}
.btn-outline:hover {
  background-color: var(--color-primary);
  color: var(--color-white);
}
```

### Service Card
```css
.service-card {
  background: var(--color-white);
  border: 1px solid var(--color-border);
  border-radius: var(--border-radius-lg);
  padding: var(--spacing-xl);
  transition: box-shadow 0.2s ease, transform 0.2s ease;
}
.service-card:hover {
  box-shadow: 0 8px 32px rgba(26, 107, 60, 0.12);
  transform: translateY(-4px);
}
.service-card .icon {
  color: var(--color-primary);
  font-size: 2rem;
  margin-bottom: var(--spacing-md);
}
```

### Navigation Bar
```css
.navbar {
  background-color: var(--color-white);
  border-bottom: 2px solid var(--color-primary);
  height: 72px;
  display: flex;
  align-items: center;
  padding: 0 var(--spacing-xl);
  position: sticky;
  top: 0;
  z-index: 100;
}
.navbar a {
  color: var(--color-text-primary);
  font-weight: 500;
}
.navbar a:hover,
.navbar a.active {
  color: var(--color-primary);
}
```

---

## 7. Bilingual (RTL / LTR) Support

ABANA's website fully supports Arabic (RTL) and English (LTR).

```html
<!-- Arabic page -->
<html lang="ar" dir="rtl">

<!-- English page -->
<html lang="en" dir="ltr">
```

```css
/* RTL adjustments */
[dir="rtl"] body {
  font-family: var(--font-arabic);
  text-align: right;
}
[dir="ltr"] body {
  font-family: var(--font-english);
  text-align: left;
}

/* Flip icons and arrows for RTL */
[dir="rtl"] .arrow-icon {
  transform: scaleX(-1);
}
```

- Always use **logical CSS properties** (`margin-inline-start` instead of `margin-left`) for RTL/LTR compatibility.
- Use a language toggle in the navbar linking `/ar` ↔ `/en`.

---

## 8. Hero Section Pattern

```html
<section class="hero">
  <div class="hero__content">
    <h1>Elevating Your Business with Innovative Solutions</h1>
    <p>Your Strategic Technology Partner for Digital Transformation</p>
    <a href="/solutions" class="btn-primary">Explore Solutions</a>
  </div>
  <div class="hero__visual">
    <!-- Animated graphic / illustration -->
  </div>
</section>
```

```css
.hero {
  background: linear-gradient(135deg, var(--color-primary-dark) 0%, var(--color-primary) 100%);
  color: var(--color-white);
  min-height: 85vh;
  display: flex;
  align-items: center;
  padding: var(--section-padding);
}
.hero h1 {
  font-size: var(--text-hero);
  font-weight: 700;
  max-width: 640px;
}
```

---

## 9. Iconography & Imagery

- Use **line-style icons** (e.g., Phosphor Icons, Lucide, or Heroicons) in `var(--color-primary)`.
- Images should portray: Saudi business environments, enterprise technology, government facilities, teamwork.
- Avoid generic stock photos. Prefer authentic, local imagery.
- Apply a subtle green-tinted overlay on hero images:
  ```css
  .hero-image-overlay {
    background: linear-gradient(to right, rgba(26,107,60,0.75), rgba(26,107,60,0.2));
  }
  ```

---

## 10. Brand Voice (Copywriting Guidance)

| Attribute   | Description                                      | Example                                              |
|-------------|--------------------------------------------------|------------------------------------------------------|
| Confident   | Authoritative, backed by 5+ decades              | "We deliver. Always."                                |
| Trustworthy | Reliable partner language                        | "Your most trusted technology partner"               |
| Professional| No slang, clean and precise                      | "Comprehensive and customized solutions"             |
| Local       | Saudi-first, Vision 2030 aligned                 | "Driving business growth across the Kingdom"         |
| Forward     | Innovation and digital future focus              | "Your digital transformation journey begins here"    |

---

## 11. Do's and Don'ts

| ✅ Do                                              | ❌ Don't                                           |
|----------------------------------------------------|----------------------------------------------------|
| Use the defined green palette consistently         | Use random greens or blues                         |
| Support both Arabic RTL and English LTR            | Build English-only without RTL support             |
| Use rounded pill-style buttons                     | Use sharp square buttons                           |
| Alternate section backgrounds (white / off-white)  | Use busy or colorful section backgrounds           |
| Use hover transitions on interactive elements      | Leave cards and buttons with no interactive state  |
| Reference Vision 2030 and Saudi market context     | Use overly global/generic messaging                |

---

*Last updated: April 2026 — based on abana.com.sa brand identity*
