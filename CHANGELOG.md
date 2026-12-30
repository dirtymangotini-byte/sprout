# Changelog

All notable changes to Sprout are listed here. The format follows Keep a Changelog.

## [Unreleased]

## [0.1.25] - 2026-12-30

### Added

- In-app updates: the Updates page has a button that checks for the latest version, downloads it inside Sprout and opens the Android installer. Every newer release is offered, optional or not, and a check now runs when the app opens.
- The update section, the Today banner and the start-up prompt all download, verify and install the update inside Sprout. The app never sends you to GitHub for an update.

### Changed

- New fresh leaf style with a cool paper background, deep leaf green, indigo and amber accents, outlined cards with a leaf corner, serif headings and a floating bottom bar.
- Release APK is much smaller: R8 code and resource shrinking are on, release builds ship arm64 and armv7 only, and unused library code and resources are stripped.
- Today quick log buttons save all five core logs in one tap: breast feed, bottle feed, wet nappy, dirty nappy and sleep.
- Every section now has its own coloured header band, border and layout tone. The active child is a compact header chip that opens the child picker.
- Helper text, descriptions, disclaimers and source notes are hidden behind info buttons until opened, with shorter labels throughout.

## [0.1.24] - 2026-12-30

### Fixed

- Wet nappy, dirty nappy and nappy log prompts now use sentence case inside the label, and keep the German noun capital.

## [0.1.23] - 2026-12-30

### Changed

- Every label, heading, button and message is now in sentence case in all eight languages, and region pack content follows the same rule.
- A calm, warm light theme with ivory surfaces, terracotta primary, sage secondary and soft iris accents. The dark theme is removed.
- Settings is now a short page with three groups: Child and region, App, and Data and about. Each group opens its own small page and every option has its own icon.
- The Today screen now starts with a quick log grid for breast feed, bottle feed, wet and dirty nappy, sleep, the red book and growth.
- Deleting a log, measurement, note or allergy now shows an undo message instead of a confirmation dialog. Deleting a child still asks first.

### Fixed

- Growth chart labels and axis numbers keep clear of the right edge at 200% text.
- Bottom navigation labels no longer wrap or overlap at 200% text.
- Content no longer sits under the floating add button at large text sizes.

## [0.1.22] - 2026-12-30

## [0.1.21] - 2026-12-30

## [0.1.20] - 2026-12-30

## [0.1.19] - 2026-12-30

## [0.1.18] - 2026-12-30

## [0.1.17] - 2026-12-30

## [0.1.16] - 2026-12-30

## [0.1.15] - 2026-12-30

## [0.1.14] - 2026-12-30

## [0.1.13] - 2026-12-30

## [0.1.12] - 2026-12-30

## [0.1.11] - 2026-12-30

## [0.1.10] - 2026-12-30

## [0.1.9] - 2026-12-30

## [0.1.8] - 2026-12-30

## [0.1.7] - 2026-12-30

## [0.1.6] - 2026-12-30

## [0.1.5] - 2026-12-30

## [0.1.4] - 2026-12-30

## [0.1.3] - 2026-12-29

## [0.1.2] - 2026-12-29

## [0.1.1] - 2026-12-29

### Changed

- renamed the app and repository to Sprout. the application id stays `com.dirtymangotini.babybook`, so existing installs keep their data.
- region pack chart lines now use the nine standard centiles: 0.4th, 2nd, 9th, 25th, 50th, 75th, 91st, 98th and 99.6th.

### Added

- growth charts drawn from bundled WHO 2006, WHO 2007 and CDC 2000 LMS data for weight, length/height and head size. nine labelled centile lines with line styles, child dots joined by a line, tap a dot for value, date, centile and z-score, corrected age notes for preterm children, and the switch note at 5 years (uk-eng) or 2 years (usa).
- centile and z-score columns in the growth table, calculated from the region pack data.
- add, edit and undoable delete for immunisations, screening, reviews and milestones. immunisations record the date given or a not given reason. milestones tick and record the age reached.
- seed milestone groups in both region packs, with sources and a parent-note disclaimer.
- compose UI tests and screenshot tests for the growth charts and record screens.
- expanded accessibility and layout checks for charts and record screens.

## [0.1.0] - 2026-12-29

### Added

- first build of Sprout: a private, offline red book companion for android.
- multi-child onboarding with region choice for england (uk) and the united states.
- quick logs for wet and dirty nappies, breast feeds, bottle feeds, sleep, growth, medicine and notes.
- red book sections for birth details, growth, immunisations, screening, reviews, milestones, health and allergies, and notes.
- region packs `uk-eng` and `usa` with source and review dates shown in the app.
- english (uk), english (us), spanish, french, german, polish, urdu and arabic with right-to-left layouts.
- clinician summary pdf, csv export, encrypted full backup and restore, and csv import with a preview and undo.
- in-app update check against github releases, optional and off by one switch.
