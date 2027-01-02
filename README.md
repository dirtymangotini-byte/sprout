# Sprout

a free, private android app for your child’s red book records. Sprout is an independent parent-held companion. it is not the official nhs, state or clinician record, and it does not diagnose, label, or calculate doses.

repo: https://github.com/dirtymangotini-byte/sprout

## what it is

- android 10 and later (min sdk 29), kotlin, jetpack compose, material 3, light and dark themes.
- no ads, no account, no subscription, no analytics and no crash reporting.
- records live in an encrypted local database (sqlcipher). the key is held by the android keystore.
- the internet permission is used only for the optional update check, opening pack links in your browser, and direct phone-to-phone sockets on your local Wi-Fi during carer sharing. the update check sends no child data and no device id.
- aids/carers, children, logs, measurements, notes, allergies, birth details, health records and region history are stored with created/updated times and soft deletes.

the application id stays `com.dirtymangotini.babybook` after the rename from baby book, so installed copies keep their data across the update.

## status of this build

included:

- multi-child onboarding, a child switcher on every screen, and a separate language and region choice.
- quick logs for wet and dirty nappies, breast feeds, bottle feeds, sleep, medicine and notes. two taps or fewer for the common events.
- carer sharing over local Wi-Fi: pair two phones on the same Wi-Fi with a 6-digit code, then entries merge both ways. No server, no account and no internet. Each entry keeps the author who wrote it. The merge rule is: nothing is overwritten or deleted; each phone keeps its own entries and adds the other phone’s entries; if both phones changed the same entry, the newest change is shown and both versions stay in the history; pairing again never makes duplicates. A phone that goes offline mid-merge keeps a full state, and pairing again finishes the merge. If Wi-Fi pairing fails, the app says what stopped it and offers an encrypted backup file and passphrase instead. No paid relay is used.
- growth charts for weight, length/height and head size from bundled who 2006, who 2007 and cdc 2000 lms data. nine labelled centile lines (0.4th, 2nd, 9th, 25th, 50th, 75th, 91st, 98th, 99.6th) with line styles, child measurements as dots joined by a line, tap a dot for value, date, centile and z-score, corrected age notes for preterm children, and a clear switch note where the chart source changes.
- growth table with weight, length, height and head size, metric or imperial display, centile and z-score columns from the pack data, and add/delete.
- red book index with birth details, growth, immunisations, screening, reviews, milestones, allergies and notes.
- add, edit and undoable delete for immunisations, screening, reviews and milestones. immunisations record the date given or a not given reason. screening and reviews record the date and notes or the reason not done. milestones tick and record the age reached. each screen shows the region pack schedule with sources and review dates.
- region packs `uk-eng` (england, uk) and `usa`, with source and review dates shown in the app.
- clinician summary pdf, csv export, csv import with column matching, preview and one-step undo, and a passphrase-protected full backup with merge or keep-both restore.
- english (uk), english (us), spanish, french, german, polish, urdu and arabic, including right-to-left layouts.
- optional in-app update check against github releases, with a switch in settings.

not built yet (planned for later packs and builds):

- poo colour assist, photos and attachments, folder sync, family conditions and dental sections.
- widgets, wear os and tablet-specific layouts.

## regions and charts

region is a property of each child. language is a display setting. changing the language never changes a child’s region, and changing a child’s region keeps old records with their old region and pack version and does not convert values.

- `uk-eng`: uses who 2006 (0 to 5 years) and who 2007 (5 to 18 years) for length/height and weight, and who 2006 (0 to 5 years) for head size. the app shows the banner: “this is the who standard, not the uk-who chart in your red book.” no uk-who data, uk-who chart ids or uk 1990 chart data are bundled.
- `usa`: uses who 2006 (0 to 2 years) and cdc 2000 (2 to 18 years) for weight and length/height. head size uses who 2006 (0 to 2 years) and cdc 2000 (2 to 3 years), because the cdc head chart stops at 3 years. the who and cdc charts are not joined at 2 years and the app shows a switch note there. who 2007 weight-for-age ends at 10 years; later weight stays in the table.
- charts are drawn from the lms rows in `app/src/main/assets/charts/lms.json`. the file holds only l, m and s values from the official who 2006, who 2007 and cdc 2000 tables. the app calculates each centile and z-score when shown. `tools/build_chart_data.py` rebuilds the file from the official sources.
- preterm children use corrected age on charts and in the table calculation until the pack correction window ends. points before 50 weeks postmenstrual age stay in the table only. the app shows this note.
- every schedule, screening, review, milestone and growth item carries source ids and review dates. copy and sources live in `app/src/main/assets/packs/<region>/pack.json`, so a reviewer can change safety copy without changing app code.
- packs are seed data at version `2026.12-seed`. they have not been clinically reviewed yet. see [clinical-review-checklist.md](clinical-review-checklist.md).

## safety and wording

- no pass/fail labels, no “healthy”, “up to date”, “overdue” or “normal” scores, no diagnosis and no dose calculator.
- every screen carries the parent-record disclaimer.
- the app shows pack wording in the chosen language when the pack has it, and falls back to english otherwise.
- an emergency banner/screen with the region emergency wording is planned with the poo and illness guides. the emergency copy is already in each pack.

## languages and right to left

- languages: english (uk), english (us), spanish, french, german, polish, urdu and arabic.
- every user-facing string is in `app/src/main/res/values*/strings.xml` and `app/src/main/res/values*/strings_sync.xml`. there is one english source of truth and seven locale files with the same keys.
- the language picker is in settings and uses androidx per-app languages.
- dates, times and numbers use the selected language’s formats.
- `ar` and `ur` use right-to-left layouts. screens use start/end padding and mirror icons through composition locals. growth charts keep a left-to-right age axis, which is standard for charts.
- add a language: add a `values-xx/strings.xml` with the same keys, add it to `AppLanguages` in `app/src/main/java/com/dirtymangotini/babybook/AppLanguage.kt`, add it to `res/xml/locales_config.xml`, and add the folder to `EXPECTED_LOCALES` and `StringsParityTest`.

## accessibility

the target is wcag 2.2 aa for app content.

- material 3 components are used where possible. custom buttons and rows have at least 48dp touch targets (`MinTouchTarget`).
- decorative icons use `contentDescription = null`. meaningful controls have screen reader labels in string resources.
- screen headings use the heading semantics in `ScreenTitle` and `SectionTitle`.
- switches use whole-row toggleable semantics. radio choices use radio role and selected state. bottom navigation uses tab role and selected state.
- text uses theme typography, no hard-coded font sizes, no single-line clipping and no fixed-height text containers. all screens scroll so 200% text can be reached.
- meaning is never carried by colour alone. selected chips, switches and radio buttons use shape and position as well as colour. chart centile lines use line labels and solid, dashed or dotted line styles as well as colour. every chart has a text description and the tapped point details appear as text.
- light and dark palettes are checked by unit tests in `core:design` for text contrast of at least 4.5:1.

automated checks in ci:

- `python3 tools/check_accessibility.py`: hard-coded text, icon descriptions, minimum touch targets on custom controls, locale key parity and placeholders.
- `python3 tools/check_layouts.py`: scrollability, headings, active child on each screen, fixed sizes, font sizes, rtl patterns, chart canvas requirements and manifest settings.
- `./gradlew :core:model:test :core:packs:test :core:charts:test :core:sync:test testDebugUnitTest lintDebug`: unit tests in the pure jvm core modules (including palette contrast, lms tables, chart resolver, pack validation, sync merge rules, pairing codes and the sharing flow), android unit tests, compose UI tests and screenshot tests, and android lint.

compose UI tests cover the pairing screen along with the growth charts, the record screens (empty state, add, validation, edit, delete) and the chart point details. screenshot tests render the charts and record screens to checked-in png baselines under `app/src/test/screenshots`. `docs/screenshots` and the release `screenshots.zip` show only core features at normal text size; the large text and right-to-left journey checks still run and still fail the build if they break.

not yet verified on a physical device: screen reader order and labels, 200% font scale on real screens and contrast on a real display. the emulator journey checks large text and right-to-left layouts on every run without publishing those screenshots. these need a device or emulator pass before claiming full conformance.

## carer sharing and its merge rule

two parents or carers can enter data for the same children on two phones, free.

- both phones must be on the same Wi-Fi network. nothing goes through a server or the internet and no account is needed.
- one phone opens `Settings > Share and backup > Carer sharing` and taps `Show a code`. the other phone opens the same page, types the 6-digit code and taps `Find and pair`. phones find each other on the local network and connect directly.
- both phones send their full set of children, carers, records and change events to each other and merge them. each entry keeps the carer who wrote it.
- **merge rule:** nothing is overwritten or deleted. each phone keeps its own entries and adds the other phone’s entries. an entry is matched by its unique id, so pairing again never makes duplicates. every change event from both phones stays in the history. if both phones changed the same entry, the newest change (later time, then event id) is shown and both versions stay in the history.
- a bundle is applied in one transaction only after the whole bundle arrives. if a phone goes offline mid-merge, nothing it already had is lost and the next pairing finishes the merge without duplicates.
- re-pairing is always safe: the same merge runs again and already shared entries are kept once.
- if Wi-Fi pairing does not work, the app says what stopped it (no answer, wrong code, lost connection, port in use, bad data) and offers the encrypted backup file and passphrase instead. no paid relay or paid service is used.

## downloads and updates

- every green push to `main` publishes a release tagged `vX.Y.Z` with:
  - `sprout-X.Y.Z.apk` (release build, signed with the committed debug keystore);
  - `sprout-X.Y.Z.apk.sha256`;
  - release notes from the `CHANGELOG.md` `Unreleased` section, including `versionCode: N`.
- a rolling prerelease named `android-latest` is replaced on every release with the newest apk and sha256. it is a prerelease so github’s `/releases/latest` endpoint keeps returning the newest versioned release.
- the in-app update check reads `https://api.github.com/repos/dirtymangotini-byte/sprout/releases/latest`, compares its `versionCode:` line with the installed build, ignores prereleases, and only opens the release page when you tap. it runs at most once a day and can be switched off in settings.
- `versionCode` = major * 1000000 + minor * 1000 + patch.
- `version.properties` holds the minimum `base=major.minor`. the workflow takes the latest `vX.Y.Z` tag, uses the base for the first release, otherwise the next patch above both the tag and the base.
- the release workflow commits the updated changelog with `[skip ci]`, creates the tag and publishes. `GITHUB_TOKEN` needs `contents: write`, which the workflow requests. if the repository or organisation forces read-only workflow tokens, enable read and write permissions for workflows in repository settings.

the signing keystore is a debug keystore committed on purpose so anyone can build and verify a release apk. it is public and is not a secret and is not suitable for google play.

## build locally

requirements: jdk 17 and android sdk platform 35 / build-tools 35.0.0. set `ANDROID_HOME` or create `local.properties` with `sdk.dir=...` (not committed).

```sh
./gradlew :core:model:test :core:packs:test :core:charts:test :core:sync:test testDebugUnitTest lintDebug assembleDebug
```

modules:

- `:app`: compose ui, navigation, view model, resources, bundled packs and chart data.
- `:core:model`: enums, age rules, unit conversion, copy rules.
- `:core:packs`: pack models, validator, codec, schedule resolver.
- `:core:charts`: lms tables and z-score/centile maths.
- `:core:data`: room + sqlcipher database, daos, settings store, repository, update checker, carer sharing store.
- `:core:exchange`: backup encryption, csv codec/import/export, pdf exporter.
- `:core:sync`: event merge rules, pairing codes, the local Wi-Fi transport and the sharing flow.
- `:core:design`: palette, contrast, theme, shared components.

the pack generator is `tools/build_seed_packs.py`. running it rewrites the two bundled pack json files. the packs are the editable data files for copy and sources. the chart data generator is `tools/build_chart_data.py`. running it downloads the official who and cdc files and rewrites `app/src/main/assets/charts/lms.json`.

## tests and checks

```sh
python3 tools/check_accessibility.py
python3 tools/check_layouts.py
python3 tools/check_links.py   # informational live check of pack source links
./gradlew :core:model:test :core:packs:test :core:charts:test :core:sync:test testDebugUnitTest lintDebug
```

to record or update screenshot baselines on a linux machine:

```sh
./gradlew testDebugUnitTest -Pscreenshot.record=true
```

unit tests cover age and corrected age rules, unit conversion, pack validation, lms maths and table interpolation, chart resolver output, sync merge rules, pairing codes, the two-way sharing flow over real loopback sockets (including wrong code, re-pairing and a drop mid-merge), database encryption key handling and repository backup/import, backup crypto, csv/pdf, palette contrast, bundled pack assets, chart data assets and locale string parity. compose ui tests cover the pairing screen along with the growth and record screens, and screenshot tests run on robolectric in the same task.

## data sources

- who child growth standards 0 to 5 years (2006): https://www.who.int/tools/child-growth-standards/standards
- who growth reference data 5 to 19 years (2007): https://www.who.int/tools/growth-reference-data-for-5to19-years
- cdc 2000 growth charts, lms parameters: https://www.cdc.gov/growthcharts/zscore.htm

## privacy and security

see [PRIVACY.md](PRIVACY.md) and [SECURITY.md](SECURITY.md).

## license

mit. see [LICENSE](LICENSE).

Sprout is not a medical device. if you are worried about your child, contact your local health service or emergency number.
