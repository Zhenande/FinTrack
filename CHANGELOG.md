# Changelog

This file records changes made in this workspace. The application behavior described in `REQUIREMENTS.md` predates this log entry.

## 2027-01-01 — Category detail reports

- Added subcategory expense totals, percentages, and an interactive donut chart to category history.
- Added transaction filtering by subcategory, including Uncategorized. Combined orders show the matching amount and original payment while filtered.

## 2027-01-01 — Add Transaction keypad

- Dismiss the amount keypad with Done or by tapping outside the amount field. Use the separate Save button to submit the transaction.

## 2027-01-01 — Shared dropdown design

- Adopted the Stitch dropdown style across selection and action menus. Wallet, category, and subcategory menus expand inline in Add Transaction.

## 2027-01-01 — Transaction category picker

- List only top-level categories in the Category picker. Choose a child under Sub-category for a regular transaction or in the order item editor for a combined Shopee order.

## 2027-01-01 — Expanded Shopee transactions

- Matched the combined transaction layout in Stitch with an order badge and full-width item rows inside the outlined history group. Added smaller category icons, dividers, and right-aligned item amounts.

## 2027-01-01 — Numeric input

- Remove leading zeros from typed and pasted numbers in calculator amounts, Insights, and AI review context. Positive whole-number fields ignore an initial zero. A single zero remains available where valid, including wallet opening balances and calculator operands.

## 2027-01-01 — Shopee combined orders

- Added Shopee sub-category allocation to expense entry, order item editing, expandable transaction history, and the Pending Allocation queue.
- Added reconciled sub-category spending, budget consumption, classification attribution, and linked Excel worksheets.
- Added non-destructive Room migration 4 → 5 and backup version 4. Versions 1–3 remain readable.

## 2027-01-01 — Financial Insights and Spending Control

- Added selective monthly budgets, recurring rules and overrides, optional expense classifications, and configurable financial groups.
- Added monthly review notes and revision-aware completeness confirmation, deterministic spending analysis, and comparable historical trends.
- Added an eleven-sheet Excel workbook, localized manual AI prompt, and Android share action.
- Added Room migration 3 → 4 and backup version 3 with compatibility for versions 1 and 2.

## 2027-01-01 — Categories redesign

- Restyled Categories and Archived Categories with segmented Expense and Income tabs, a count badge, grouped rows, and a docked Add category button on the active list.
- Redesigned the add and edit form with a live preview, parent dropdown, icon and color grids, and docked Save and Cancel buttons.

## 2027-01-01 — Quick Transaction notification redesign

- Restyled the expanded notification with the Stitch Quick access header, rounded wallet shortcuts, and green add buttons in light and dark modes.
- Added a Manage link to Quick Transaction settings and kept the wallet picker available from the collapsed notification and the overflow footer.

## 2026-12-31 — Stitch launcher icon

- Applied the Stitch wallet and rising-chart artwork to the standard, round, and themed Android launcher icons.

## 2026-12-31 — Stitch transaction details

- Restyled Transaction Details with the Stitch summary card, icon-led metadata, and rounded Edit, Duplicate, and Delete actions.
- Added an on-screen Back button and a scrollable layout for larger text.

## 2026-12-31 — Debug sample ledger

- Added a debug-only empty-ledger seeder that preserves existing wallets, transactions, categories, and preferences without clearing or overwriting data.
- Seeded the emulator app with four wallets and thirteen current and historical transactions across income, expense, and transfer flows.
- Added Room instrumented coverage for one-time seeding and repeat-run idempotency.

## 2027-01-01 — More redesign

- Grouped the More screen into Manage, Preferences, and Local data with outlined icon rows and dividers.
- Showed the current theme, language, and currency display inline and moved the installed version to the About row.

## 2027-01-01 — Wallet redesign

- Updated Wallets to follow Stitch with a prominent total balance, outlined wallet cards, a separate action row, and a full-width Add wallet button.
- Adapted wallet balance and action placement for narrower layouts and larger text. Wallet cards retain their credit details and management actions.

## 2027-01-01 — Reports redesign

- Updated Reports to follow the Stitch layout with paired wallet and period selectors, a balance card, signed cash-flow totals, and card layouts for the trend and category charts.
- Kept period and wallet navigation, chart interval inspection, category history, Excel export, and AI financial review available through the redesigned screen.

## 2027-01-01 — Transactions list redesign

- Updated Transactions to follow the Stitch layout, with outlined controls, a wallet card, date and category tabs, and grouped rows with signed amounts.
- Centered the circular Add transaction action in the main navigation bar. Kept Total Wallet as the label for the existing wallet scope and used the app's light and dark theme tokens.

## 2027-01-01 — Add Transaction redesign

- Implemented the Stitch layout in Compose with a segmented type control, an amount card, grouped transaction fields, and a calculator dock with a Done action.
- Moved category creation into the category menu and time selection into the date picker. The screen uses the app's light and dark themes and English and Vietnamese resources.

## 2026-12-31 — Bottom navigation labels

- Kept the Transactions label and other bottom navigation labels on one line by fitting the text to each tab's width.

## 2026-12-31 — Quick transactions and customizable categories

- Added a silent Quick Transaction notification with ordered wallet shortcuts, a wallet picker, contextual permission handling, and direct navigation to the existing Add Transaction form.
- Added optional starter categories, persistent empty lists, drag and accessible menu ordering, safe deletion with reassignment, and category creation from a transaction draft.
- Added the non-destructive Room 2 → 3 migration and backward-compatible backup fields for category setup and shortcut preferences.

## 2026-12-31 — Manual AI financial review

- Added a Reports workflow for privacy-controlled AI workbooks, a versioned copyable prompt, and previewing and importing JSON responses in English or Vietnamese.
- Added local review revisions, source matching and outdated-review indicators, monthly comparisons, and verified ledger metrics alongside AI assessments.
- Added the non-destructive Room 1 → 2 migration and version 2 backup support. Version 1 backups remain readable and preserve local AI review records when restored.

## 2026-12-30 — Excel financial reports

- Added an English and Vietnamese export dialog to Reports with wallet scope, calendar presets, custom ranges, and selectable workbook sections.
- Added formatted XLSX output for summary, transactions, categories, wallets, timeline, and optional internal transfer history. The export reads a consistent Room snapshot, preserves whole-VND amounts, and saves through the Android document picker with Open and Share actions.
- Debug assembly, lint, JVM tests, and isolated Android tests passed. The emulator saved a custom-range workbook through the document picker.

## 2026-12-30 — Protect local data during Android tests

- Isolated instrumented tests in a dedicated application package after Gradle test cleanup removed the normal app from the emulator. The debug Run configuration continues to use the existing app identity.
- Added regression coverage for reopening a file-backed ledger, preserving edited transactions and transfers, reloading saved preferences, and running category initialization repeatedly.
- Established a project rule against silent data resets during startup, development builds, deployments, and migrations.

## 2026-12-30 — Compact transaction browsing and reports

### Changed

- Added wallet icons, an aggregate divider, and a selected checkmark to the shared, width-matched wallet selector. Applied it to transaction entry, history, and reports.
- Replaced the inline transaction summaries and filters with contextual search and a filter sheet. Added date and collapsible category grouping with a saved grouping preference.
- Added day, week, month, year, and custom report periods, plus separate current balance and period totals. Updated the category donut and income/expense trend with exact totals, accessible category rows, and scoped category history.

### Verification

- Debug assembly, lint, all 36 JVM tests, and all 12 Android emulator tests passed. Verified the rendered screens at the default font size and exercised larger text in Compose tests.

## 2026-12-30 — Inline monetary input and calculator

### Changed

- Added a shared amount field with inline grouping, the configured VND symbol or code, and a bottom calculator keypad for transaction amounts, opening balances, and credit limits.
- Added exact expression evaluation with standard precedence, half-up rounding at currency precision, and checks for incomplete input, invalid precision, division by zero, and overflow. FinTrack continues to use whole-number VND in its current forms.
- Connected the non-positive transaction validation path to the existing typed validation reason and preserved its message.

### Verification

- Debug assembly, lint, all 30 JVM tests, and all 7 Android 17 emulator tests passed. The new Compose tests cover the keypad, hardware input, selection and deletion, validation, focus changes, and dismissal.

## 2026-12-29 — Repository engineering foundation

### Added

- Installed 18 selected Android and Compose Agent Skills from the two approved repositories under `.agents/skills/`, with pinned source revisions, shared references, and license texts.
- Established project engineering rules in `AGENTS.md` and added architecture, coding, design-system, financial-rules, and skill-maintenance documentation.
- Added a severity-ranked architecture audit and an independently verifiable, approval-gated migration plan.

### Verification

- No application source, database schema, dependency, or financial behavior changed.
- Debug assembly, lint, and Android-test APK compilation passed. A fresh JVM run passed 18 tests; connected Pixel 7 Pro emulator testing passed 3 instrumented tests.
- No manual end-to-end flow was run, and the proposed architecture migration has not begun.

## 2026-12-29 — GitHub project setup

### Changed

- Initialized Git on `main`, linked `origin` to the FinTrack GitHub repository, and retained its README-only initial commit as the base history.
- Expanded Android and financial-data ignore rules and added Git workflow guidance to `AGENTS.md`.
- Prepared the existing source, resources, tests, Gradle wrapper/configuration, and Room schema for the initial project import.

### Verification

- Reviewed local and remote history, eligible files, ignore behavior, credential indicators, file sizes, and project Agent Skills before staging.
- No application source or behavior changed for this Git setup; no new build or test run was needed.


## 2026-12-29 — Dropdown and transaction action layout

### Changed

- Added a generic `AppDropdown` in shared UI components and routed existing selection fields through it. Menus match their trigger width, cap height at 300 dp, scroll internally, and use Material 3 window-aware positioning.
- Moved Add Transaction into the center of the bottom navigation, removed its duplicate list-end button, and kept the action available from transaction history.

### Verification

- `:app:assembleDebug :app:testDebugUnitTest` passed; 18 JVM tests completed.
- Pixel 7 Pro emulator smoke check confirmed below-trigger wallet menu placement, upward fallback and internal scrolling for the long category menu, and navigation from the centered add action to the transaction form.
- No instrumented or automated UI test was run.

## 2026-12-28 — Phase 2 MVP stabilization

### Changed

- Fixed system-language configuration observation and the blocking lint error.
- Guarded ledger writes against arithmetic overflow and new transactions against archived wallet/category references.
- Tightened backup JSON parsing and validation; coordinated Room replacement and DataStore settings with failure compensation.
- Prevented repeat transaction submissions, improved amount entry and transfer wallet choices, aligned transaction summaries with filtered rows, preserved report date ranges, and added loading and bilingual backup feedback.
- Preserved built-in category localization when an edited category name is unchanged.

### Tests and verification

- Added the full credit card repayment scenario, excluded-wallet, archive, date, and backup round-trip JVM regressions.
- Added Room instrumented tests for transfer edit/delete and failed restore preservation; compiled but not executed because no device was connected.
- Final debug build, 18 JVM tests, lint, and Android test APK compilation passed. Runtime verification remains pending.

### Known limit

- Room and DataStore still lack a shared crash-atomic transaction; restore uses rollback and settings compensation, with a remaining abrupt-shutdown window.

## 2026-12-28

### Added

- Created `REQUIREMENTS.md` to capture the implemented product behavior and ledger rules.
- Created `PROJECT_STATUS.md` to record the architecture, current implementation, verification, and limits.
- Created `AGENTS.md` to guide future changes and documentation updates.
- Created this changelog.

### Verification

- Cross-checked the documents against Gradle configuration, manifest, source files, and existing unit tests.
- No application code changed. Build and tests were not run for this documentation-only update.
