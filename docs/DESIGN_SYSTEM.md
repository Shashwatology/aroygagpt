# Aarogya Edge Design System (Phase III)

## 1. Visual Identity
- **Warm Ivory Surfaces**: `#FAF7F0` primary canvas (`ivory`), `#FFFDF8` elevated cards (`paper`), `#F1ECE0` quiet secondary panels (`parchment`).
- **Deep Forest Green Brand**: `#164234` primary actions, headers, and focus accents (`#9CC5B0` in dark mode).
- **Muted Olive Accents**: `#5E6B47` secondary badges and botanical line accents (`#E6EAD9` soft container).
- **Hairline Borders & Zero Glow**: `1.dp` `#D7D2C5` borders, `0.dp` card shadow elevation, restrained `10.dp–14.dp` corner radii.
- **Urgent Alert Palette**: `#FDF0F0` background with `#9E2A2B` border and `#6B1415` ink reserved strictly for emergency/destructive privacy actions.

## 2. Typography & Multilingual Legibility
- **Editorial Serif Headings** (`FontFamily.Serif`): Screen titles and primary greeting headlines (`headlineLarge` 30sp/40sp, `headlineMedium` 24sp/33sp, `titleLarge` 20sp/28sp).
- **Functional Sans-Serif Body** (`FontFamily.SansSerif`): `bodyLarge` 16sp with `25sp` line height (`~1.56x`) so Devanagari matras and conjuncts render cleanly without vertical clipping.
- **Accessibility Scaling**: Supports Android system font scaling up to 200% plus an in-app **Comfortable reading size** (`1.14x`) and **High-contrast surfaces** toggle.

## 3. Custom Line Icons & Botanical Motif
- Consistent `1.75dp` stroke Canvas line icons (`ui/Graphics.kt`: `Home`, `Chat`, `Scan`, `Library`, `More`, `Leaf`, `Shield`, `Language`, `Model`, `History`, `Accessibility`, `Info`, `Document`, `Alert`).
- Restrained `BotanicalAccent` line/sage-fill leaf motif used only in Onboarding and Home headers.

## 4. Responsive Architecture
- **Compact Phones (`320dp–599dp`)**: Single-column scroll (`ScreenColumn`), wrapping `FlowRow` action groups, bottom `NavigationBar`.
- **Tablets, Foldables & Landscape (`>= 600dp`)**: Side `NavigationRail` + centered `720.dp` max-width reading column (`BoxWithConstraints`).
- **System Insets & Semantics**: `statusBarsPadding()`, `navigationBarsPadding()`, `imePadding()`, `semantics { heading() }`, and accessible button touch targets.
