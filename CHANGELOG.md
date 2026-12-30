# Changelog

This file records changes made in this workspace. The application behavior described in `REQUIREMENTS.md` predates this log entry.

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
