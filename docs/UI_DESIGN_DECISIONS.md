# ExpenseAuto UI Design Decisions

## 1. Product Direction

Derived from ExpenseAuto's core purpose (an offline notification-driven personal ledger) using the `unslop` skill:

- **Product**: An offline personal expense ledger that turns bank notifications into an accurate balance and category log.
- **Character**: Calm, exact, ledger-quiet.
- **World**: A paper receipt book and ink pen on a clean desk.
- **Moments**: The balance summary card, the monthly trend chart (where line series carry semantic color), and the pending bank-alert review cards.
- **Signature**: Tabular rupee (`₹`) figures on hairline paper cards with monochrome icons and one restrained moss accent.

## 2. Unslop Audit & What Changed

1. **Removed loud colored chrome blocks**: Replaced the solid blue header banner and solid green hero card with quiet warm paper surfaces (`#FDFBF7`) over a `#F7F4EE` canvas separated by `1.dp` `#E2DBD0` hairlines.
2. **Removed rainbow icon tiles**: Replaced saturated per-category icon tiles with uniform neutral `#EFE9DF` icon boxes (`FlatIconTile`) and neutral `#5E554A` Material vector glyphs so semantic green/red numbers and chart lines carry the color.
3. **Eliminated shadows, gradients, and emojis**: Set all card, surface, and button elevations to `0.dp`, removed `Brush.verticalGradient` from the monthly chart, and replaced all UI emojis with vector icons.
4. **Standardized spacing, radii, and button heights**: Every screen uses `16.dp` horizontal margins, `16.dp` section gaps, `12.dp` item gaps, `8.dp` card/tile radius, `6.dp` button/input radius, and uniform `40.dp` action buttons.
5. **Restrained typography weights**: Tuned headings in `ui/theme/Type.kt` to weights `400`–`600` (no `700`–`900` weight spam) with `fontFeatureSettings = "tnum"` on numeric figures.

## 3. Warm Paper + Moss Color System & WCAG AA Contrast

| Role | Light Token | Hex | Dark Token | Hex | Light Contrast |
| --- | --- | --- | --- | --- | --- |
| Page background | `WarmBgLight` | `#F7F4EE` | `WarmBgDark` | `#161513` | 13.5:1 (with `#1F1B16`) |
| Card & bar surface | `WarmSurfaceLight` | `#FDFBF7` | `WarmSurfaceDark` | `#1C1A18` | 14.4:1 (with `#1F1B16`) |
| Inset / raised surface | `WarmRaisedLight` | `#EFE9DF` | `WarmRaisedDark` | `#262421` | 12.1:1 (with `#1F1B16`) |
| Hairline border | `WarmBorderLight` | `#E2DBD0` | `WarmBorderDark` | `#2E2A26` | 1dp structural divider |
| Primary text | `WarmTextPrimaryLight` | `#1F1B16` | `WarmTextPrimaryDark` | `#EFE9DE` | 14.4:1 on card |
| Secondary / muted text | `WarmTextSecondaryLight` | `#5E554A` | `WarmTextSecondaryDark` | `#AAA398` | 6.5:1 on card |
| Single accent (Moss) | `MossAccentLight` | `#2E5831` | `MossAccentDark` | `#81C784` | 8.1:1 with white text |
| Semantic income | `SemanticIncomeLight` | `#15803D` | `SemanticIncomeDark` | `#4CC38A` | 4.96:1 on card |
| Semantic expense | `SemanticExpenseLight` | `#DC2626` | `SemanticExpenseDark` | `#E5484D` | 4.68:1 on card |

`MainActivity` defaults to `ThemeMode.LIGHT` (Warm Paper + Moss) and supports switching to `ThemeMode.DARK` (Warm Dark) or `ThemeMode.SYSTEM` without Material You wallpaper overrides.

## 4. Accessibility & Reduced Motion

- **Touch targets**: Icon-only buttons (`HeaderIconAction`, chart month arrows, balance options, row delete, dialog close) enforce `48.dp` (`FlatTokens.TouchTargetMin`) hit targets and explicit `contentDescription` strings.
- **Reduced motion**: `rememberReducedMotion()` reads `Settings.Global.ANIMATOR_DURATION_SCALE` and switches animations to `snap()` when system animations are disabled.

## 5. Monthly Analytics Graph Fixes

- **Full transaction feed**: `DashboardViewModel` now exposes `allTransactions` on `DashboardUiState` so `SmoothMonthlyAnalyticsChart` plots every recorded month accurately instead of capping at the 10 most recent items.
- **Synchronized axes & no clipping**: Added a pinned left Y-axis with compact rupee scale labels (`₹0` to rounded ceilings via `roundUpNice`), horizontal plot padding so edge day nodes are not clipped, and X-axis day ticks drawn inside the same `Canvas` at exact point coordinates.
- **Signed Net view & cleaner baseline**: `ChartFilter.NET` now plots both positive and negative daily net values around a dashed `₹0` baseline instead of clamping negatives to zero; `ChartFilter.ALL` shows Expenses and Income with a concise legend, zero-activity days omit redundant circles, and empty months show an inline status badge.

