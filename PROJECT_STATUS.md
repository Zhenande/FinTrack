# Project status

Updated: 2027-01-01

## Category detail reports

- Expense category history shows the inherited wallet and period, the total expense and payment count, and a selectable subcategory breakdown when there is assigned spending. Categories with only Uncategorized spending keep their date-grouped history without a chart.
- The report uses the existing ledger snapshot and Shopee expense attribution. Stored item amounts and the unallocated remainder reconcile to each payment. A filtered combined payment shows its matching amount and original total, with matching items available on expansion. Existing Room schema, backup format, and reporting rules support the feature.
- Debug assembly and lint, all 71 JVM tests, and all 25 selected instrumented tests passed. The isolated API 37 Pixel 7 Pro run covered the report route, chart and row selection, clear and toggle actions, combined-order details and expansion, empty periods, and ledger regressions. Five English light-mode PNGs were captured under `app/build/outputs/connected_android_test_additional_output`. Device verification for the new report was limited to that emulator and configuration. TalkBack and physical-device checks remain open.

## Add Transaction keypad

- Done and taps outside the amount field dismiss the keypad and keep the draft. The separate Save action is available with the keypad open or closed.
- Debug assembly, Android lint, all 66 JVM tests, and all 11 selected UI tests passed on the isolated API 37 emulator. The regression verified that tapping the category selector closes the keypad and opens the selector, that Done leaves the draft open, and that Save submits the exact amount.

## Shared dropdown design

- Add Transaction expands wallet, category, and subcategory lists inside the details card. Anchored selectors and the Categories action menu share the same rounded surface, dividers, and icon badges. Selection rows show a checkmark and use the app palette.
- Debug assembly, Android lint, and all 66 JVM tests passed. The isolated API 37 rollout passed 16 UI tests. Six focused checks passed after refining the layout, and the final palette passed the inline category and anchored wallet checks. The emulator capture was compared with Stitch.

## Transaction category picker

- The Category picker shows top-level choices. Categories with eligible children show a separate optional Sub-category picker. A regular transaction keeps its selected subcategory, and combined Shopee orders select subcategories per order item.
- Debug assembly, Android lint, all 66 JVM tests, and all four Shopee UI tests passed on the isolated API 37 emulator. The device tests verified separate category and subcategory menus, saving a regular expense with its selected subcategory, and hiding the standalone picker when Combine order is enabled.

## Numeric input

- Calculator amounts, Insights fields, and numeric AI review context normalize leading zeros during entry. Positive whole-number fields ignore an initial zero. A zero opening balance, a zero threshold, and zero calculator operands are still valid inputs where allowed by the form or expression.
- Debug assembly, lint, all 66 JVM tests, and all 11 selected tests on the isolated API 37 emulator passed. The device regressions cover the keypad, formatted text replacement, selection deletion, localized decimals, and a zero opening balance. Insights and Shopee UI smoke tests also passed.

## Shopee combined orders

- Expanded transaction history keeps the payment and item rows inside the same outlined group. The payment shows a localized order count or allocation status. Item details use smaller category icons, row dividers, and aligned amounts.
- Debug assembly, lint, all 66 JVM tests, and the three Shopee UI tests passed on the isolated API 37 emulator. The history test checked adjoining card edges, expansion and collapse, opening an item, and the pending queue. The English light-mode screenshot was compared with Stitch.

- The transaction form offers Combine order for the configured Shopee expense category. Users can manage sub-categories in Categories, edit or reorder allocations, and return to incomplete payments through the scoped Pending Allocation queue.
- A payment remains the only ledger posting. Reports, category and sub-category budgets, Financial Insights, and the linked Excel worksheets use exact allocations and a derived unallocated remainder. The regression verifies that a 700,000 VND payment split into 350,000, 200,000, and 150,000 VND still posts exactly 700,000 VND.
- Room migration 4 → 5 adds order and item tables and preserves existing ledger rows. Version 5 is exported. Backup version 4 carries orders and continues to read versions 1–3. See [Shopee combined orders](docs/shopee-combined-orders.md).
- Debug assembly, lint, all 65 JVM tests, and 35 tests on the isolated API 37 emulator passed. The runner skipped one test. The first full emulator run stopped during the existing search and filter test with a native RenderThread crash. The complete retry passed.
- The isolated tests captured the add expense, add item, edit expense, expanded history, and allocation queue screens in English light mode. Shopee-specific TalkBack and physical-device checks remain open.

## Financial Insights and Spending Control

- Reports opens Financial Insights for selective category budgets, optional transaction classifications, financial groups, historical comparison, and monthly review confirmations. The all-wallet Insights scope includes archived wallets and excludes internal transfers from cash flow and spending.
- Room migration 3 → 4 adds expense snapshots, group and category policy records, effective-dated budget rules, monthly reviews, and the small-transaction threshold. The exported v4 schema and backup version 3 include the new data. Versions 1 and 2 remain readable.
- The local eleven-sheet workbook uses FINTRACK-FINANCIAL-ANALYSIS-1.0 and the existing XLSX writer. The prompt can be copied in English or Vietnamese, and exported workbooks can be shared through Android.
- Debug assembly, Android lint, and all 60 JVM tests passed. All 20 selected API 37 emulator tests passed on the isolated application ID, including the v1-to-v4 migration, v1 and v2 backup compatibility, v3 backup and restore, category changes, Insights overview and budget UI, and existing report navigation. The focused screenshot run passed and produced English light-mode overview and budget PNGs under the connected Android test additional output directory, using an in-memory ledger fixture.
- The ledger cannot reliably identify actual savings, linked refunds, reimbursements, or financing movements entered as ordinary income or expenses. See [Financial Insights](docs/financial-insights.md) for the reporting policy and formulas.

## Categories redesign

- Categories and Archived Categories follow the Stitch layout with Expense and Income tabs, a count for the selected list, and grouped rows that show parent and child relationships. The setup card appears before the starter choice is made. The edit chevron opens the form, the row body supports drag reordering, and the action menu provides move, archive, restore, and delete actions.
- The shared add and edit form shows a live preview, parent dropdown, and icon and color grids. The additional choices include the original palette. Cancel and Save stay visible while the form scrolls. The transaction form continues to preselect the newly created category.
- Debug assembly and lint, both isolated APK builds, and all 53 JVM tests passed. Both focused API 37 emulator tests passed, covering long-press reorder, the edit action, blank-name validation, the live parent preview, and submission of the chosen parent, icon, and color.
- Android Studio rendered both screens at 390 dp in English light mode and the new-category form at 360 dp in Vietnamese dark mode with 1.6× text. TalkBack and physical-device verification remain open.

## Quick Transaction notification redesign

- The expanded notification follows the Stitch card with a Quick access label, rounded wallet rows, icon badges, and green add buttons. Manage opens Quick Transaction settings directly. The footer shows More wallets when shortcuts overflow and an add hint otherwise. Android controls the header icon, expand control, and shade styling.
- Debug assembly and lint, both isolated APK builds, and all 53 JVM tests passed. The notification lifecycle and shortcut navigation tests passed on the isolated API 37 emulator. The lifecycle test checked that all three wallet shortcuts and both footer actions were visible, then tapped Manage to verify its destination. It passed in light mode and again in dark mode at 1.6× text.
- The isolated emulator displayed a generic system header icon. Vietnamese shade rendering, TalkBack, and other Android versions remain unverified.

## More redesign

- More follows the Stitch layout with rounded sections for Manage, Preferences, and Local data. The preference rows show the current choices and open the existing dropdowns. About displays the installed app version.
- Debug assembly and lint, both isolated APK builds, and all 53 JVM tests passed. Android Studio rendered More at 390 dp and 840 dp in English light mode, and at 360 dp in Vietnamese dark mode with 1.6× text.
- On the isolated Pixel 7 Pro emulator build, the management links opened, all three preference selections persisted after relaunch, and the About dialog and both document pickers opened. The smoke check stopped at the pickers. TalkBack and a backup and restore round trip were outside this verification.

## Wallet redesign

- Wallets follows the Stitch layout with a total-balance card, outlined wallet cards, divided management controls, and a full-width Add wallet button. The amount and controls wrap to separate rows when the available space or text size requires it.
- Wallet history, editing, ordering, archive and restore, and Include in Total use the existing wallet actions. Credit cards still show outstanding and available amounts. Balances honor the English or Vietnamese locale and the configured VND display.
- Debug assembly and lint passed, along with all 53 JVM tests. Android Studio rendered the revised layout at 390 dp in English light mode and at 360 dp in Vietnamese dark mode with 1.6× text. Device interaction and TalkBack were outside this verification.

## Reports redesign

- Reports follows the Stitch layout with paired wallet and period selectors, a balance card, signed cash-flow totals, an interactive trend, and an expense/income category card. Its controls use the existing report calculations, Total Wallet scope, category history, Excel export, and AI financial review.
- Debug assembly and lint passed, along with all 53 JVM tests and all seven focused Transactions and Reports tests on the isolated emulator build. The focused suite covers report period selection, category switching and drill-down, and exact amounts in the trend interval details.
- Android Studio rendered the Reports layout at 390 dp in English light mode and at 360 dp in Vietnamese dark mode with 1.6× text. TalkBack was outside this verification.

## Transactions list redesign

- The main Transactions screen uses outlined search and filter buttons, a rounded wallet selector, month navigation, grouping tabs, and grouped rows with signed totals. The shared bottom bar uses a circular Add transaction action.
- Total Wallet continues to use the configured wallet scope. The screen uses app typography and light and dark theme colors, and retains search, filter, category expansion, and report history navigation.
- Debug assembly, Debug lint, and all 53 JVM tests passed. Android Studio rendered the 390 dp light date view and 360 dp dark category view at 1.6× font scale. The focused Transactions and Reports suite passed on the API 37 Pixel 7 Pro emulator using the isolated test build. It covers wallet and month selection, row navigation, search, filters, grouping, report drill-down, and Vietnamese labels at 1.6× font scale. TalkBack was outside this verification.

## Add Transaction redesign

- The Add Transaction screen uses the linked Stitch layout in Compose, with a segmented type control, prominent VND amount, grouped details, and a docked calculator. Done submits through the existing transaction flow. The category menu offers category creation, and the date picker provides access to the time picker.
- Debug and isolated Android test APK assembly passed, along with Debug lint and all 53 JVM tests. Android Studio rendered a 390 dp English light preview and a 360 dp Vietnamese dark preview at 1.3× font scale.
- The isolated Android test APK includes a regression test for rejecting an incomplete draft and submitting an exact calculator amount. Connected Android tests could not run because no device was connected.

## Stitch launcher icon

- Adapted the Stitch wallet and rising-chart artwork into vector layers shared by the standard, round, and themed launcher icons. Removed the legacy bitmap assets because FinTracking supports Android 8.0 and later.
- Debug assembly and debug lint passed. The debug APK updated the existing installation in place, and the full-color icon was checked on the API 37 Pixel emulator home screen. Themed rendering and other Android versions remain unverified.

## Stitch transaction details

- Transaction Details uses the Stitch summary card, type badge, split metadata rows, rounded action buttons, and on-screen Back navigation. The layout scrolls for large text and shows both wallets for transfers. Blank notes stay hidden, and Delete still requires confirmation.
- The detail screen bundles Red Hat Display and Commissioner for offline rendering. The fonts use their original SIL Open Font License notices and come from [Google Fonts revision d50d12f](https://github.com/google/fonts/tree/d50d12f162efc7bde4ce60f64b03949c56c9f317/ofl).
- Debug assembly, Debug lint, and 53 JVM tests passed. The API 37 Pixel 7 Pro run passed 25 instrumented tests and skipped one notification test because notification permission was absent. On that emulator, the new Compose checks covered expense actions, delete confirmation and cancellation, and scrolling through a dark Vietnamese transfer at 1.6× font scale. Compared the light Compose preview with the rendered Stitch HTML and inspected the dark large-text preview. TalkBack and physical-device checks remain open.

## Debug sample ledger

- Debug launches seed an empty wallet-and-transaction ledger once while preserving existing categories and preferences. The seeder does not run in release builds and performs no delete or reset.
- The regular emulator app now contains four sample wallets and thirteen income, expense, and transfer transactions. The existing seventeen starter categories remain unchanged.
- Verification: `testInstrumentedUnitTest`, debug lint, debug assembly, instrumented APK assembly, and `FinanceRepositoryInstrumentedTest` passed. The regular emulator database showed 4 wallets, 17 categories, and 13 transactions after relaunch.

## Bottom navigation labels

- Bottom navigation labels fit to one line within each tab. A label uses an ellipsis if it still exceeds the available width at the minimum text size.
- Debug and isolated APK assembly, JVM tests, and Debug lint passed. On the API 37 Pixel 7 Pro emulator, the full English Transactions label appeared on one line with the other tabs at default font scale. Other display widths and font scales were outside this device check.

## Quick transactions and customizable categories

- More → Quick Transaction and the wallet form share ordered DataStore selections. The global switch defaults to off. One silent, private notification shows up to three wallet shortcuts, with a wallet picker reachable from its collapsed content and overflow action. A shortcut uses an immutable wallet-specific PendingIntent and the existing Add Transaction screen. FinTrack asks before discarding an open draft. The app refreshes after launch, preference or wallet changes, and Android notification settings changes. The boot receiver can restore the notification when Android delivers the broadcast.
- Categories support optional starter setup, persistent empty lists, drag and menu ordering within sibling groups, archiving, restoration, and confirmed deletion. A category with transactions can be archived or reassigned to an active category of the same type and deleted in one Room transaction. Parents with children require those children to be moved first. Reassignment preserves ledger amounts and is reflected in the existing AI review fingerprint.
- Room migration 2 → 3 adds only the category setup table and marks upgraded databases as initialized. Existing category IDs, sort orders, ledger records, and AI review tables are preserved. Backup versions 1 and 2 remain readable. Optional fields preserve setup and shortcut settings, and backups without those fields restore with shortcuts off and category setup complete. The existing Room/DataStore crash-consistency limitation still applies.
- Debug and isolated instrumented APKs assembled successfully. Debug lint, 53 JVM tests, and all 23 instrumentation tests passed on the API 37 Pixel 7 Pro emulator. The connected run used a temporary Android user and the dedicated instrumented application ID. Coverage includes Room migration, backup compatibility, empty setup, category reassignment and financial totals, shortcut preferences, PendingIntent identity, cold and warm transaction navigation, notification rendering and cancellation, and a single category reorder committed on drop.

- The live Android 17 notification shade displayed three individually clickable cash, bank, and card shortcuts. Each action opened the intended wallet. Creating a category from the cash transaction selected it on return and preserved the wallet and 12,000 VND draft amount. The warm shortcut's Keep editing action preserved the draft. [System shade capture](verification-screenshots/quick-transaction-shade.svg)
- A connected notification test verified that renaming and archiving selected wallets updated the posted notification, disabling removed it, re-enabling preserved the order, and removing the remaining selections canceled it. [Shade with overflow](verification-screenshots/fintrack-quick-shade.png) · [Shortcut settings](verification-screenshots/fintrack-quick-settings.png) · [Category management](verification-screenshots/fintrack-category-management.png)
- Device coverage is limited to API 37. Reboot restoration, older Android versions, manufacturer-specific notification layouts, and the notification permission-denial prompt remain unverified.

## Manual AI financial review

- Reports opens a monthly review screen with wallet scope, privacy-controlled AI workbook export, a copyable prompt, and preview of pasted or selected JSON files. The workflow is available in English and Vietnamese and uses no provider connection or API credentials.
- The AI workbook adds HistoricalSummary, HistoricalCategories, UserContext, and Metadata to the five financial sheets. It defaults to six preceding completed months and hides notes, wallet names, raw identifiers and personal context. Transfers are excluded. Verified metrics come from the existing reporting logic.
- Room version 2 adds export identities and review revisions through a non-destructive migration. Confirmed imports retain prior revisions. Source matching, fingerprint checks, and verified totals distinguish the local ledger from AI claims. Score comparisons use compatible completed periods, rubric versions, currency, and wallet membership.
- JSON backup version 2 includes the review data. Version 1 backups continue restoring the ledger and preferences while retaining local AI reviews. The existing Room and DataStore crash-consistency limitation remains.
- Debug assembly, all 50 JVM tests, lint, and assembly of the isolated Android test APK passed. The exported v1 and v2 schemas contain identical ledger table definitions. The connected run found no attached Android device, and the emulator launch command timed out. The on-device Room migration and picker/import/relaunch workflow remain unverified. The [manual review documentation](docs/ai-financial-review.md) includes the workbook schema, JSON example, rubric, prompt, privacy controls, and migration plan.

## Excel financial report export

- Reports can save an English or Vietnamese XLSX for Total Wallet or an individual wallet. The dialog starts with the current report selection and offers calendar presets and an inclusive custom date range.
- Summary, Transactions, Categories, Wallets, and Timeline are selected by default. Optional Transfers records each internal movement once and leaves income, expenses, net cash flow, and the category and timeline sheets unaffected.
- Export reuses the Reports calculations over a consistent, read-only Room snapshot. It streams a real Office Open XML workbook using platform ZIP APIs, with typed dates and VND amounts, literal text notes, frozen headers, filters, and a cached Summary net formula. The Storage Access Framework handles destination selection. Export keeps the current schema, backup format, and preferences.
- Debug assembly, lint, all 44 JVM tests, and the Android suite on the isolated Pixel 7 Pro test package passed. The Android snapshot test verified local date boundaries, archived references, credit-card repayments, and unchanged ledger rows and preferences.
- A workstation JVM test generated a synthetic workbook with 100,000 transactions in about 2.5 seconds and produced a 7.3 MB file. This measures report projection and workbook generation, without Room query or document-provider latency.
- The isolated emulator saved a custom December 1–30 report through the Android document picker, displayed the Android share sheet, and handled the absence of a registered spreadsheet viewer. OpenPyXL 3.1.5 loaded the saved workbook and verified its five sheets, dates, cached net, and transaction filter. Excel, Google Sheets, and LibreOffice were unavailable for direct application testing.
- Historical opening and closing balances and native workbook charts are omitted. The [financial rules](docs/financial-rules.md) document the writer choice, limits, and distinction between wallet balances and report cash flow.

## Local data integrity during development

- The Pixel 7 Pro emulator recorded instrumentation finishing at 20:53:12 on 2026-12-30, then `deletePackageX` and `ACTION_PACKAGE_FULLY_REMOVED` for both `com.lieumanh.fintracking` and its test APK. The app was absent when the investigation began. Earlier in-place updates logged that Android retained app data. The test cleanup explains why the next Run started with a fresh ledger and default settings. Earlier local data on that installation was unavailable and recovery was not verified.
- Android Studio's `app` configuration targets the regular debug app with app-storage clearing disabled. Keep `debug` selected for normal Run. For device tests in Android Studio, select the `instrumented` build variant, or run `:app:connectedInstrumentedAndroidTest` from Gradle. The test target is `com.lieumanh.fintracking.instrumented`; its cleanup affects only the isolated test installation. Run JVM tests with `:app:test` or `:app:testInstrumentedUnitTest`.
- Debug assembly and lint passed, along with all 36 JVM tests and 14 Android 17 emulator tests. Device tests cover file-backed ledger reopen, edited transactions, transfers, balances, custom categories, repeated initialization, saved preferences, and the test target package. The normal app remained installed with its ledger and settings files present after connected-test cleanup.
- The synthetic ledger and preference checksums matched after background and return, task close and reopen, force-stop and relaunch, a verified process ID change, and an in-place install of the rebuilt debug APK with `adb install -r`.
- Android Studio Gradle sync and Run succeeded on the Pixel 7 Pro emulator. The regular app's first-install timestamp and the checksums of the Room database, its write-ahead log, and the preference file matched across the IDE deployment. The app still showed the synthetic wallets, Vietnamese, dark theme, VND display, and the selected wallet.
- After a non-wiping Android reboot on the emulator, both persistence stores matched the pre-reboot checksums. The app displayed the selected wallet, the 3,000 VND transfer, expected wallet balances of 13,000 VND and −3,000 VND, and the saved Vietnamese, dark, and VND display settings. The fixture also contained a 20,000 VND income, a 10,000 VND expense, and a custom category. Verification used one emulator. No physical device or full AVD shutdown and cold boot was tested.
- Production startup uses the existing file-backed Room singleton and the single `settings.preferences_pb` DataStore. Category initialization is transactional and seeds an empty category table. The app loads saved settings before exposing the interactive screens. The exported v1 schema remains available for migration tests and the app uses the additive v1 to v2 migration described above. The restore crash-consistency limitation across Room and DataStore still applies.

## Transactions and Reports refresh

- Transactions displays a compact wallet and period selector, contextual search and filters, and date or category sections. Search still matches notes, wallet names, and localized category names. The filter sheet stages transaction type, category, and custom dates until Apply. Collapsed category sections survive recomposition and saved UI state, and the preferred grouping is stored locally in DataStore.
- The shared wallet selector uses the configured icon and color, with type-based fallback icons, a selected checkmark, and a separate Total Wallet option for Transactions and Reports. The transaction form uses the same selector with real wallets only.
- Reports defaults to the current month and also supports day, locale-based week, year, and custom date ranges. Its ViewModel computes the current ledger balance separately from period totals, category slices, and trend buckets. Category rows and chart segments open scoped history using the existing transaction list and detail navigation. Returning to Reports restores the selected period.
- Report and history projections run outside Compose on a background dispatcher. Chart input comes from exact whole-VND totals. The balance rules for included archived wallets and credit cards continue to apply, and transfers are excluded from report income, expenses, and charts. Room and the version 1 backup format are unchanged. The grouping preference is device-local.
- Verification on 2026-12-30: `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:connectedDebugAndroidTest` passed. All 36 JVM tests and 12 emulator tests passed. The Pixel emulator rendered both screens at the default font size, and Compose tests exercised Vietnamese transaction controls and a populated report at 1.6× font scale. The device run covered wallet selection, search, filters, grouping, report periods, and drill-down with Back navigation. TalkBack and physical-device verification remain open.

## Monetary amount input

- Transaction add, edit, and duplicate share the same calculator input for income, expenses, and transfers. Wallet forms use it for the signed opening balance and optional positive credit limit. The save path evaluates the current draft and requires a valid amount before calling the existing ledger write.
- The field groups each operand inline using the app language and shows the configured VND symbol or code. Compose stores the raw expression and selection separately from the display. A bottom keypad resizes the scrollable form and handles Done, Back, and focus changes. Non-monetary fields use the system keyboard.
- The evaluator applies standard precedence with exact arithmetic and rounds half up once, at the requested precision. Operands and results must fit in signed Long minor units. All current forms use whole VND. The reusable component can accept fractional currencies at caller-supplied precision.
- Repository validation returns the existing typed amount reason for non-positive transactions and retains its existing user-facing message.
- Verification on 2026-12-30: `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:connectedDebugAndroidTest --continue` passed. The JVM suite passed all 30 tests, including 6 for formatting and evaluation. All 7 instrumented tests passed on the Android 17 emulator, including 4 Compose tests for keypad visibility and input, IME suppression, selection, deletion, validation, focus changes, Back, and hardware Enter. Device coverage used a single emulator at its default size and font scale.

## Engineering foundation and architecture review

- Installed 18 selected, repository-level Agent Skills from the two approved sources at pinned revisions, with licenses and supporting references. See `docs/agent-skills.md`.
- Expanded `AGENTS.md` and added architecture, coding, design-system, financial-rules, skill-maintenance, audit, and phased migration documents under `docs/`.
- The static audit records 10 findings: 0 Critical, 4 High, 5 Medium, and 1 Low. The proposed migration remains unapproved and no application source, schema, dependencies, or behavior changed.
- Verification for this documentation and skill task: `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest` passed. The first unit-test task was up to date, so `:app:testDebugUnitTest --rerun-tasks` was run: 18 tests, 0 failures/errors/skipped. `:app:connectedDebugAndroidTest` passed on a Pixel 7 Pro emulator (Android 17): 3 tests, 0 failures/errors/skipped. No manual end-to-end smoke flow was run in this task.
- Remaining architectural risks and approval decisions are in `docs/architecture-audit.md` and `docs/migration-plan.md`. In particular, Room/DataStore restore still lacks crash-atomicity and UI/ViewModel critical flows still lack automated tests.

## Current implementation

The MVP baseline used a single offline `:app` module with Kotlin, Compose/Material 3, a ViewModel, Room version 1, DataStore, and repository validation. The installed toolchain compiled minSdk 26, compileSdk 37, and targetSdk 37 with AGP 9.5.3.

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
- Transaction entry prevents repeated Save submissions, focuses the VND amount field, excludes the source wallet from transfer destinations, and rejects archived references for new transactions.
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
