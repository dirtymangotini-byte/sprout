# baby book

a free, private android app for your child’s red book records. baby book is an independent parent-held companion. it is not the official nhs, state or clinician record, and it does not diagnose, label, or calculate doses.

repo: https://github.com/dirtymangotini-byte/baby-red-book

## what it is

- android 10 and later (min sdk 29), kotlin, jetpack compose, material 3, light and dark themes.
- no ads, no account, no subscription, no analytics and no crash reporting.
- records live in an encrypted local database (sqlcipher). the key is held by the android keystore.
- the internet permission is used only for the optional update check and for opening pack links in your browser. the update check sends no child data and no device id.
- aids/carers, children, logs, measurements, notes, allergies, birth details and region history are stored with created/updated times and soft deletes.

## status of this build

version 0.1.0 is the first working build.

included:

- multi-child onboarding, a child switcher on every screen, and a separate language and region choice.
- quick logs for wet and dirty nappies, breast feeds, bottle feeds, sleep, medicine and notes. two taps or fewer for the common events.
- growth table with weight, length, height and head size, metric or imperial display, and add/delete.
- red book index with birth details, growth, pack schedule previews, allergies and notes.
- region packs `uk-eng` (england, uk) and `usa`, with source and review dates shown in the app.
- clinician summary pdf, csv export, csv import with column matching, preview and one-step undo, and a passphrase-protected full backup with merge or keep-both restore.
- english (uk), english (us), spanish, french, german, polish, urdu and arabic, including right-to-left layouts.
- optional in-app update check against github releases, with a switch in settings.

not built yet (planned for later packs and builds):

- growth chart drawing and centile curves. this build keeps the measurement table and shows each pack’s chart banner and notice. chart data and lms maths are already in `core:charts` and the packs.
- recording screens for immunisations, screening, reviews and milestones. their pack schedules are shown now.
- poo colour assist, photos and attachments, nearby/folder sync, family conditions and dental sections.
- widgets, wear os and tablet-specific layouts.

## regions and charts

region is a property of each child. language is a display setting. changing the language never changes a child’s region, and changing a child’s region keeps old records with their old region and pack version and does not convert values.

- `uk-eng`: uses who 2006 (0 to 5 years) and who 2007 (5 to 18 years). the app shows the banner: “this is the who standard, not the uk-who chart in your red book.” no uk-who data, uk-who chart ids or uk 1990 chart data are bundled.
- `usa`: uses who 2006 (0 to 2 years) and cdc 2000 (2 to 18 years). the who and cdc charts are not joined across 2 years.
- every schedule, screening, review and growth item carries source ids and review dates. copy and sources live in `app/src/main/assets/packs/<region>/pack.json`, so a reviewer can change safety copy without changing app code.
- packs are seed data at version `2026.12-seed`. they have not been clinically reviewed yet. see [clinical-review-checklist.md](clinical-review-checklist.md).

## safety and wording

- no pass/fail labels, no “healthy”, “up to date”, “overdue” or “normal” scores, no diagnosis and no dose calculator.
- every screen carries the parent-record disclaimer.
- the app shows pack wording in the chosen language when the pack has it, and falls back to english otherwise.
- an emergency banner/screen with the region emergency wording is planned with the poo and illness guides. the emergency copy is already in each pack.

## languages and right to left

- languages: english (uk), english (us), spanish, french, german, polish, urdu and arabic.
- every user-facing string is in `app/src/main/res/values*/strings.xml`. there is one english source of truth and seven locale files with the same keys.
- the language picker is in settings and uses androidx per-app languages.
- dates, times and numbers use the selected language’s formats.
- `ar` and `ur` use right-to-left layouts. screens use start/end padding and mirror icons through composition locals.
- add a language: add a `values-xx/strings.xml` with the same keys, add it to `AppLanguages` in `app/src/main/java/com/dirtymangotini/babybook/AppLanguage.kt`, add it to `res/xml/locales_config.xml`, and add the folder to `EXPECTED_LOCALES` and `StringsParityTest`.

## accessibility

the target is wcag 2.2 aa for app content.

- material 3 components are used where possible. custom buttons and rows have at least 48dp touch targets (`MinTouchTarget`).
- decorative icons use `contentDescription = null`. meaningful controls have screen reader labels in string resources.
- screen headings use the heading semantics in `ScreenTitle` and `SectionTitle`.
- switches use whole-row toggleable semantics. radio choices use radio role and selected state. bottom navigation uses tab role and selected state.
- text uses theme typography, no hard-coded font sizes, no single-line clipping and no fixed-height text containers. all screens scroll so 200% text can be reached.
- meaning is never carried by colour alone. selected chips, switches and radio buttons use shape and position as well as colour. chart lines will use labels/patterns as well as colour when chart drawing lands.
- light and dark palettes are checked by unit tests in `core:design` for text contrast of at least 4.5:1.

automated checks in ci:

- `python3 tools/check_accessibility.py`: hard-coded text, icon descriptions, minimum touch targets on custom controls, locale key parity and placeholders.
- `python3 tools/check_layouts.py`: scrollability, headings, active child on each screen, fixed sizes, font sizes, rtl patterns, manifest settings.
- `./gradlew testDebugUnitTest lintDebug`: unit tests (including palette contrast and pack validation) and android lint.

not yet verified on a physical device: screen reader order and labels, 200% font scale on real screens, rtl screenshots and contrast on a real display. these need a device or emulator pass before claiming full conformance.

## downloads and updates

- every green push to `main` publishes a release tagged `vX.Y.Z` with:
  - `baby-book-X.Y.Z.apk` (release build, signed with the committed debug keystore);
  - `baby-book-X.Y.Z.apk.sha256`;
  - release notes from the `CHANGELOG.md` `Unreleased` section, including `versionCode: N`.
- a rolling prerelease named `android-latest` is replaced on every release with the newest apk and sha256. it is a prerelease so github’s `/releases/latest` endpoint keeps returning the newest versioned release.
- the in-app update check reads `https://api.github.com/repos/dirtymangotini-byte/baby-red-book/releases/latest`, compares its `versionCode:` line with the installed build, ignores prereleases, and only opens the release page when you tap. it runs at most once a day and can be switched off in settings.
- `versionCode` = major * 1000000 + minor * 1000 + patch.
- `version.properties` holds the minimum `base=major.minor`. the workflow takes the latest `vX.Y.Z` tag, uses the base for the first release, otherwise the next patch above both the tag and the base.
- the release workflow commits the updated changelog with `[skip ci]`, creates the tag and publishes. `GITHUB_TOKEN` needs `contents: write`, which the workflow requests. if the repository or organisation forces read-only workflow tokens, enable read and write permissions for workflows in repository settings.

the signing keystore is a debug keystore committed on purpose so anyone can build and verify a release apk. it is public and is not a secret and is not suitable for google play.

## build locally

requirements: jdk 17 and android sdk platform 35 / build-tools 35.0.0. set `ANDROID_HOME` or create `local.properties` with `sdk.dir=...` (not committed).

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

modules:

- `:app`: compose ui, navigation, view model, resources, bundled packs.
- `:core:model`: enums, age rules, unit conversion, copy rules.
- `:core:packs`: pack models, validator, codec, schedule resolver.
- `:core:charts`: lms z-score/centile maths.
- `:core:data`: room + sqlcipher database, daos, settings store, repository, update checker.
- `:core:exchange`: backup encryption, csv codec/import/export, pdf exporter.
- `:core:sync`: event merge rules.
- `:core:design`: palette, contrast, theme, shared components.

the pack generator is `tools/build_seed_packs.py`. running it rewrites the two bundled pack json files. the packs are the editable data files for copy and sources.

## tests and checks

```sh
python3 tools/check_accessibility.py
python3 tools/check_layouts.py
python3 tools/check_links.py   # informational live check of pack source links
./gradlew testDebugUnitTest lintDebug
```

unit tests cover age and corrected age rules, unit conversion, pack validation, lms maths, sync merge, database encryption key handling and repository backup/import, backup crypto, csv/pdf, palette contrast, bundled pack assets and locale string parity.

## privacy and security

see [PRIVACY.md](PRIVACY.md) and [SECURITY.md](SECURITY.md).

## license

mit. see [LICENSE](LICENSE).

baby book is not a medical device. if you are worried about your child, contact your local health service or emergency number.
