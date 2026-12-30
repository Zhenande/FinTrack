# Project status

Updated: 2026-12-29

## Engineering foundation and architecture review

- Installed 18 selected, repository-level Agent Skills from the two approved sources at pinned revisions, with licenses and supporting references. See `docs/agent-skills.md`.
- Expanded `AGENTS.md` and added architecture, coding, design-system, financial-rules, skill-maintenance, audit, and phased migration documents under `docs/`.
- The static audit records 10 findings: 0 Critical, 4 High, 5 Medium, and 1 Low. The proposed migration remains unapproved and no application source, schema, dependencies, or behavior changed.
- Verification for this documentation and skill task: `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest` passed. The first unit-test task was up to date, so `:app:testDebugUnitTest --rerun-tasks` was run: 18 tests, 0 failures/errors/skipped. `:app:connectedDebugAndroidTest` passed on a Pixel 7 Pro emulator (Android 17): 3 tests, 0 failures/errors/skipped. No manual end-to-end smoke flow was run in this task.
- Remaining architectural risks and approval decisions are in `docs/architecture-audit.md` and `docs/migration-plan.md`. In particular, Room/DataStore restore still lacks crash-atomicity and UI/ViewModel critical flows still lack automated tests.

## Current implementation

FinTracking remains a single offline `:app` module using Kotlin, Compose/Material 3, a ViewModel, Room version 1, DataStore, and repository validation. No database schema change or migration was needed. The installed toolchain compiled minSdk 26, compileSdk 37, and targetSdk 37 with AGP 9.5.3.

## Git repository

The project uses `main` and tracks `origin/main` at `https://github.com/Zhenande/FinTrack.git`. The existing GitHub README commit is preserved as the base for the project import. The root `.gitignore` excludes local IDE/SDK settings, generated outputs, credentials, and financial data while keeping source, tests, Gradle inputs, and Room schemas eligible for tracking. `AGENTS.md` includes the ongoing Git workflow rules.

## Feature implementation matrix

| Feature | State | Evidence |
| --- | --- | --- |
| Wallet creation, editing, archiving, restoration, ordering, and Include in Total | Implemented, source inspected | `ui/wallets/WalletsScreen.kt`, `data/repository/FinanceRepository.kt` |
| Global income/expense categories, hierarchy, archiving, and ordering | Implemented, source inspected | `ui/categories/CategoriesScreen.kt`, `FinanceRepository.kt` |
| Income, expense, transfer, edit, delete, and non-transfer duplication | Implemented; accounting covered by JVM tests | `ui/transactions/TransactionsScreen.kt`, `FinanceMathTest.kt` |
| Credit card debt and repayments | Implemented; five-step acceptance scenario passed in JVM test | `domain/FinanceMath.kt`, `FinanceMathTest.kt` |
| Total Wallet and single-entry transfer history | Implemented; covered by JVM tests | `FinanceMath.kt`, `FinanceMathTest.kt` |
| Search, wallet/type/category filters, and date ranges | Implemented, source inspected; date boundaries covered by JVM tests | `TransactionsScreen.kt`, `ui/components/PeriodPicker.kt` |
| Period, wallet, category, and trend reports | Implemented, source inspected; totals and category grouping covered by JVM tests | `ui/reports/ReportsScreen.kt`, `FinanceMathTest.kt` |
| Local version 1 JSON export and restore | Implemented; codec round trip and invalid backup rejection passed in JVM tests | `data/repository/BackupCodec.kt`, `BackupValidator.kt`, `BackupCodecTest.kt` |
| Theme, English/Vietnamese UI, and preferences | Implemented, source inspected | `ui/theme/FinTheme.kt`, `ui/settings/MoreScreen.kt`, `data/repository/AppPreferences.kt` |
| Room repository integration | Two tests executed and passed on Pixel 7 Pro emulator on 2026-12-29 | `app/src/androidTest/java/com/lieumanh/fintracking/FinanceRepositoryInstrumentedTest.kt` |

All screen data paths inspected use the Room and DataStore flows in `MainViewModel.kt`; no mock ledger data was found in production screens.

## Stabilization changes

- The system-language theme now observes configuration changes, resolving the blocking lint error.
- Transaction entry prevents repeated Save submissions, focuses the VND amount field, shows a grouped whole-number hint, excludes the source wallet from transfer destinations, and rejects archived references for new transactions.
- Repository writes validate prospective wallet balances and Total Wallet arithmetic before committing. Archived wallets and categories, including children of archived parents, cannot be selected for a new transaction.
- Transaction list summaries now reflect the displayed filtered rows. Custom report ranges are retained, and selected date ranges survive configuration changes.
- Backup decoding rejects wrong JSON primitive types. Backup validation checks relationships and arithmetic. Restore validates before replacement, performs Room replacement in a transaction, updates DataStore within that operation, and attempts to restore previous settings if the operation fails. Backup and restore show bilingual success feedback.
- The app shows a loading indicator until ledger state is ready.
- Selection fields now use a shared generic `AppDropdown` with trigger-width anchoring, a configurable 300 dp height cap, internal scrolling, and keyboard-aware window bounds. Category row action menus remain separate because they are action menus rather than selection fields.
- The Add Transaction action is the centered item inside the bottom navigation. The duplicate list-end button was removed; transaction history now retains the bottom bar so creation remains available there.

## Verified business rules

**Automated JVM tests passed:** income and expense effects, initial balances excluded from income, transfer balance conservation and report exclusion, excluded-wallet transfers, single transfer row in Total Wallet history, archived history, parent/child category aggregation, empty periods, date boundaries, invalid transaction references, backup validation and round trip, and all five credit card acceptance steps including repayment edit and delete.

**Source inspected:** wallet/category management, UI navigation, report and transaction filters, Room foreign keys, backup confirmation, DataStore settings, and local-time date conversion. The dropdown and add navigation received a partial emulator smoke check on 2026-12-29; the full flows were not exercised.

## Verification results

- Baseline `:app:assembleDebug` and `:app:testDebugUnitTest`: passed. Baseline `:app:lintDebug`: failed with one configuration-read error in `FinTheme.kt`.
- Final combined `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`: **BUILD SUCCESSFUL** (16s on the final rerun). The JVM report contains **18 tests, 0 failures, 0 errors, 0 skipped** across three suites.
- `lintDebug` completed with no blocking errors; non-blocking dependency, style, and unused-resource warnings remain.
- `assembleDebugAndroidTest` compiled the Room tests but did not run them.
- During the 2026-12-28 baseline run, `adb devices` returned no connected devices; no instrumented test or runtime smoke test was performed then.
- On 2026-12-29, `:app:assembleDebug :app:testDebugUnitTest` passed with 18 JVM tests. On a Pixel 7 Pro emulator, the transaction screen and add navigation were exercised; a wallet menu opened below its trigger at matching width, and a long category menu opened upward near the bottom, stayed within 300 dp, and scrolled internally. No automated UI or instrumented test was run in this iteration.
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (generated by `:app:assembleDebug`).

## Remaining issues and limits

- Room and DataStore cannot share a single durable disk transaction. Restore rolls Room changes back on failure and compensates settings changes when an exception is observed, but an abrupt process or device loss between the two stores can still leave settings out of sync. A recovery journal or a single-store settings model would be needed for strict crash-atomic restore.
- The two Room integration tests now pass on the Pixel 7 Pro emulator. Full end-to-end ledger and backup flows remain untested. The failed-restore test covers invalid input rejection before replacement; it does not cover a crash during replacement. Dropdown and navigation smoke checks covered one emulator size and the Vietnamese light theme; other sizes, dark theme, and keyboard-visible menus were not manually exercised.
- Lint's non-blocking warnings remain; the Compose BOM was left at the project's existing version.

## Recommended next iteration

Review `docs/architecture-audit.md` and `docs/migration-plan.md` before approving any migration. Run a wallet → transaction → report → backup/restore end-to-end smoke test, then separately decide whether strict crash-atomic restore is required.
