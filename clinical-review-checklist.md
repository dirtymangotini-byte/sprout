# clinical review checklist

purpose: list every clinical claim and safety message bundled with Sprout so a clinician can check it. clinical review is not a blocker for the first build. packs are seed data at version `2026.12-seed` and have not been reviewed yet.

where the copy lives:

- all safety copy, schedules, sources and dates are in `app/src/main/assets/packs/uk-eng/pack.json` and `app/src/main/assets/packs/usa/pack.json`.
- `tools/build_seed_packs.py` regenerates those two files. change the json or the generator; no app code change is needed for pack copy.
- after a change run `./gradlew testDebugUnitTest` (validates pack schema, source prefixes, required dates and rejects uk-who chart ids).
- app-level wording lives in `app/src/main/res/values/strings.xml` (the seven locale files mirror the keys). the keys to check are `disclaimer`, `about_disclaimer`, `privacy_body`, `note_health_visitor`, `note_gp`, `pdf_footer_fallback`, `pdf_preterm_note`, `pack_review_source_hint`, `section_wait_note` and `birth_*` / `allergy_*` field labels.
- when you change english safety copy, tell the maintainer so the other languages can be updated.

reviewer: ____________________  date: __________  pack versions: `uk-eng` __________  `usa` __________

## 1. wording rules (global)

- [ ] no pass/fail, “healthy”, “up to date”, “overdue”, “normal” or risk labels.
- [ ] no diagnosis, no dose calculator, no individual medical advice.
- [ ] the app is described as a parent-held companion, not the official nhs/state/red book record.
- [ ] every schedule, screening, review and growth item shows a source and review date.
- [ ] every emergency message gives a number and a link.
- [ ] vaccine wording is neutral and matches the named source schedule and its date.
- [ ] corrected age rules are described correctly and preterm wording is clear.

## 2. messages shown on every screen and in exports

- [ ] `disclaimer`: “parent record. not a diagnosis. speak to your health visitor, gp, or pediatrician if you are worried.” (en-us uses “pediatrician or doctor”).
- [ ] `about_disclaimer`: independent companion, not official nhs or state record, does not diagnose or calculate doses.
- [ ] `pdf_footer_fallback` and each pack `export.disclaimer`: parent-held summary, entered by a parent or carer, not an official medical record, confirm with the official record.
- [ ] `pdf_preterm_note`: born early, corrected age is used where the region pack says so.
- [ ] `pack_review_source_hint`: source and review dates are shown so families and clinicians can check them.
- [ ] `region_change_body`: old records keep their old region and pack version, values are not converted.

## 3. pack `uk-eng` (england, uk) version `2026.12-seed`

### 3.1 sources and dates

- [ ] `nhs-reviews`: baby reviews and the red book, nhs, source date 2026-12-29.
- [ ] `nhs-newborn-screening`: newborn screening overview, nhs, 2026-12-29.
- [ ] `govuk-immunisation-schedule`: complete routine immunisation schedule from 1 july 2026, gov.uk, source date 2026-07-01.
- [ ] `nhs-vitamin-d`: vitamin d, nhs, 2026-12-29.
- [ ] `who-2006`: who child growth standards, 2026-12-29.
- [ ] `who-2007`: who growth reference data for 5 to 19 years, 2026-12-29.
- [ ] `rcpch-0-4`, `rcpch-2-18`, `rcpch-licensing`: official uk-who chart links and licensing reference only. these must not be used as chart data or chart ids.
- [ ] confirm each url still matches its source, especially the gov.uk schedule date and the nhs emergency page.

### 3.2 emergency

- [ ] `emergency.number`: 999.
- [ ] `emergency.wording`: “call 999 or go to a&e for an emergency.” (en, es, ar supplied; other languages fall back to english).
- [ ] `emergency.link`: nhs urgent and emergency care services page.
- [ ] confirm whether 111 or another urgent route should also be named in this wording.

### 3.3 growth

- [ ] `growth.banner`: “this is the who standard, not the uk-who chart in your red book.” this wording is required for uk-eng.
- [ ] `growth.notice`: who charts only; licensed uk-who and uk 1990 charts not included; who 2007 weight-for-age ends at 10 years, later weight stays in the table.
- [ ] `growth.correctionWindowYears`: 2 (chart corrected age window).
- [ ] 18 chart references, all with `who2006*` or `who2007*` ids and source ids `who-2006` / `who-2007`:
  - who 2006 (0 to 5 years): weight-for-age, length/height-for-age, head circumference-for-age, bmi-for-age, weight-for-length, weight-for-height, female and male. confirm the age and length/height limits.
  - who 2007 (5 to 18 years): height-for-age, bmi-for-age, weight-for-age, female and male. confirm the 5 to 18 range and that weight-for-age ends at 10 years.
- [ ] chart line set: 0.4th, 2nd, 9th, 25th, 50th, 75th, 91st, 98th, 99.6th, shown with line labels and solid, dashed or dotted styles. confirm the centile labels match this list.
- [ ] lms data: `app/src/main/assets/charts/lms.json` holds the who 2006 and who 2007 l, m and s rows used for weight-for-age, length/height-for-age and head circumference-for-age, rebuilt by `tools/build_chart_data.py` from the official who files. no centile or z-score is stored in the file.
- [ ] no uk-who or uk 1990 values, curve data, chart ids or branding are bundled as chart data. the source links above are references to the official charts only.

### 3.4 reviews (`reviews`) and corrected age (`reviewCorrectionRules`)

- [ ] `new-baby`: new baby review, age window from the pack; confirm wording and who carries it out.
- [ ] `six-to-eight-weeks`: 6 to 8 week review.
- [ ] `nine-to-twelve-months`: 9 to 12 month review.
- [ ] `two-to-two-and-a-half-years`: 2 to 2.5 year review.
- [ ] `school-entry`: school entry review.
- [ ] check each age window, title, details, questions and cohort rule against the nhs source and the red book.
- [ ] `reviewCorrectionRules`: corrected age for reviews up to which gestation and for how many years; confirm thresholds.

### 3.5 immunisations (`immunisations`)

check each age band, title, details, cohort rule and source against the gov.uk schedule dated 2026-07-01:

- [ ] `8-weeks`
- [ ] `12-weeks`
- [ ] `16-weeks`
- [ ] `1-year`
- [ ] `18-months`
- [ ] `3-years-4-months`
- [ ] `annual-flu` (check eligible age groups and cohort rule)
- [ ] `hpv` (check eligible age and cohort rule)
- [ ] `3-in-1-menacwy` (check eligible age and cohort rule)

confirm there is no dose calculator, no “overdue” wording and no claim that a vaccine is required or optional beyond what the source says.

### 3.6 screening and checks (`screening`)

- [ ] `newborn-physical-exam`: newborn physical examination.
- [ ] `six-to-eight-week-exam`: 6 to 8 week physical examination.
- [ ] `blood-spot`: newborn blood spot test.
- [ ] `hearing`: newborn hearing screening.
- [ ] `pulse-oximetry`: newborn pulse oximetry screening (confirm which babies and wording).
- [ ] `vision-school-entry`: vision screening at school entry (confirm age and coverage in england).

### 3.7 vitamin d (`vitaminD`)

- [ ] `vitamin-d-baby`: babies (confirm age range and dose wording is not a calculator).
- [ ] `vitamin-d-child`: children (confirm age range and wording).

### 3.8 milestones (`milestones`)

- [ ] seed pack now has four parent-recorded milestone groups (firsts 0 to 3 months, 4 to 6 months, 7 to 12 months, 12 to 24 months). check every label, age range, disclaimer and the `nhs-baby-development` source.
- [ ] the milestone screen records a tick and a date reached, shows parent-recorded age reached, and never gives pass/fail or screening wording.

### 3.9 other fields

- [ ] `labels.nappy` and other pack labels are region words only, not clinical advice.
- [ ] `poo` fields are empty in this seed; if poo colour copy is added later, it must be reviewed before release.
- [ ] `export.title`, `export.disclaimer`, `export.pageSize` and `export` labels.

## 4. pack `usa` version `2026.12-seed`

### 4.1 sources and dates

- [ ] `aap-periodicity`: aap periodicity schedule, 2026-12-29.
- [ ] `cdc-milestones`: cdc milestones, 2026-12-29.
- [ ] `cdc-schedule`: child and adolescent immunisation schedule, cdc, 2026-12-29.
- [ ] `hrsa-newborn-screening`: newborn screening process, hrsa, 2026-12-29.
- [ ] `cdc-vitamin-d`: vitamin d, cdc, 2026-12-29.
- [ ] `who-2006`: who child growth standards, 2026-12-29.
- [ ] `cdc-2000`: cdc growth charts, 2026-12-29.
- [ ] `state-newborn-screening`: state newborn screening links, hrsa, 2026-12-29.
- [ ] confirm each url and the schedule edition/date with the aap, cdc and hrsa sources.

### 4.2 emergency

- [ ] `emergency.number`: 911.
- [ ] `emergency.wording`: “call 911 for an emergency.” (en, es, ar supplied; others fall back to english).
- [ ] `emergency.link`: 911.gov.
- [ ] confirm whether poison control (1-800-222-1222) should be added for the usa.

### 4.3 growth

- [ ] `growth.banner`: “the who chart stops at 2 years. the cdc chart starts at 2 years. points are not joined across the change.”
- [ ] `growth.notice`: who 2006 from birth to 2 years and cdc 2000 from 2 to 18 years; the two charts are not joined; head size on the cdc chart is from 2 to 3 years only; bmi is charted only from 2 years. check the full notice text against the cdc guidance.
- [ ] `growth.correctionWindowYears`: 2 (chart corrected age window).
- [ ] 16 chart references:
  - who 2006 (0 to 2 years): weight-for-age, length-for-age, head circumference-for-age, weight-for-length, female and male.
  - cdc 2000: weight-for-age (2 to 18 years), height-for-age (2 to 18 years), head circumference-for-age (2 to 3 years), bmi-for-age (2 to 18 years), female and male.
- [ ] lms data: `app/src/main/assets/charts/lms.json` holds the who 2006 and cdc 2000 l, m and s rows for weight-for-age, length/height-for-age and head circumference-for-age. confirm the cdc head chart stops at 3 years and the cdc rows match the official lms files.
- [ ] no chart joins points across the who/cdc change at 2 years. the switch note is shown at 2 years.
- [ ] check source dates and the “who 2006 / cdc 2000” labels.

### 4.4 reviews (`reviews`)

check each age window, title, details, questions and cohort rule against the aap periodicity schedule:

- [ ] `3-to-5-days`
- [ ] `1-month`
- [ ] `2-months`
- [ ] `4-months`
- [ ] `6-months`
- [ ] `9-months`
- [ ] `12-months`
- [ ] `15-months`
- [ ] `18-months`
- [ ] `24-months`
- [ ] `30-months`
- [ ] `3-years`
- [ ] `4-years`
- [ ] `5-years`
- [ ] `6-to-18-years` (annual visits)
- [ ] `reviewCorrectionRules`: check whether any preterm correction rules apply in this pack and whether they are sourced.

### 4.5 immunisations (`immunisations`)

check each band, title, details, cohort rule and source against the cdc schedule:

- [ ] `birth-to-2-years`
- [ ] `2-to-6-years`
- [ ] `7-to-10-years`
- [ ] `11-to-12-years`
- [ ] `13-to-15-years`
- [ ] `16-to-18-years`
- [ ] confirm no dose calculator, no “overdue” wording and neutral vaccine wording.

### 4.6 screening and checks (`screening`)

- [ ] `newborn-blood-spot`: newborn blood spot screening.
- [ ] `newborn-pulse-oximetry`: newborn pulse oximetry screening.
- [ ] `newborn-hearing`: newborn hearing screening.
- [ ] `developmental-9-months`: developmental screening at 9 months.
- [ ] `developmental-18-months`: developmental screening at 18 months.
- [ ] `autism-18-months`: autism screening at 18 months.
- [ ] `autism-24-months`: autism screening at 24 months.
- [ ] `developmental-30-months`: developmental screening at 30 months.
- [ ] confirm each screening item reflects the aap periodicity schedule and hrsa/cdc wording.

### 4.7 vitamin d (`vitaminD`)

- [ ] `vitamin-d-under-12-months`: infants under 12 months.
- [ ] `vitamin-d-12-to-24-months`: children 12 to 24 months.
- [ ] confirm wording and that no dose is calculated.

### 4.8 milestones (`milestones`)

- [ ] seed pack now has four parent-recorded milestone groups (firsts 0 to 3 months, 4 to 6 months, 7 to 12 months, 12 to 24 months). check every label, age range, disclaimer and the `cdc-milestones` source.
- [ ] the milestone screen records a tick and a date reached, shows parent-recorded age reached, and never gives pass/fail or screening wording.

### 4.9 other fields

- [ ] `labels.nappy`: “diaper” and other region words.
- [ ] `poo` fields are empty in this seed; review any future poo colour copy before release.
- [ ] `export.title`, `export.disclaimer`, `export.pageSize`.

## 5. app behaviour that touches clinical meaning

- [ ] preterm/corrected age: `AgeRules` uses due date or gestation weeks; chart correction window from the pack; review correction from `reviewCorrectionRules`; pdf notes when corrected age is used.
- [ ] region change does not convert measurements and keeps old region and pack version.
- [ ] growth table stores metric thousandths; display converts to kg/cm or lb/in. check rounding shown to parents is acceptable.
- [ ] chart drawing and the growth table centile/z-score use the pack lms rows at the chart age. check that preterm correction stops at the pack window, points before 50 weeks postmenstrual age stay in the table only, and no colour-only meaning is used.
- [ ] immunisation, screening and review records store a done/not done state, date or reason, and optional notes. milestones store a tick and date reached. all are parent records and are not a schedule or dose calculator.
- [ ] csv import maps columns, skips unusable rows and reports counts; it does not overwrite records.
- [ ] update prompt is optional and never blocks the app.

## 6. sign-off

reviewer name: ______________________________

date: ______________________________

notes or corrections (attach a list of json keys and new wording):

______________________________________________________________________________

______________________________________________________________________________

reviewed by (second reviewer if needed): ______________________________  date: __________
