# Architecture audit

Date: 2026-12-29. Scope: static review of the single :app module, main Kotlin source, Gradle/version catalog, Room schema v1, unit and instrumented tests, and project baseline documents. No application code changed. Compose BOM: 2026.09.00; Kotlin/Compose compiler plugin: 2.5.0. Source set sampled: app/src/main. No Compose compiler reports or measured release performance data were available. Severity: Critical = confirmed immediate data loss/security/correctness failure; High = significant integrity/architecture risk; Medium = maintainability, coverage, or plausible performance problem; Low = localized cleanup. No confirmed Critical finding from this static review. Existing strengths include exact Long arithmetic in FinanceMath, Room foreign keys/transactions, repository validation, lifecycle-aware app-level Flow collection, generic AppDropdown, and 18 focused JVM tests.

## Findings

### High — F1: Restore spans two persistence stores
- **Affected:** data/repository/FinanceRepository.kt:178-206; data/repository/AppPreferences.kt:34-42; FinanceRepositoryInstrumentedTest.kt:24-53.
- **Existing:** Room rows are replaced inside withTransaction, while DataStore settings are updated inside that block and compensated on observed exceptions.
- **Problem:** Room and DataStore cannot commit atomically across a process/device crash. Snapshot also reads DataStore within a Room transaction without a shared snapshot boundary. A crash can leave restored ledger and settings from different versions. The current test rejects invalid input before replacement; it does not simulate a mid-restore crash.
- **Improvement:** Design a durable recovery journal or an approved single-store settings strategy before changing restore behavior. Add failure-injection and restart tests. Preserve JSON v1 compatibility.
- **Principle/skill:** Financial integrity, atomic operations; android-data-persistence and security-and-hardening.
- **Regression risk:** High; backup restore can replace the full ledger. **Complexity:** High.
- **Acceptance:** After simulated interruption at each commit boundary, restart resolves to one consistent snapshot; valid and invalid v1 backups retain their existing behavior.

### High — F2: Domain and UI depend on Room entities
- **Affected:** domain/FinanceMath.kt:3-5; MainViewModel.kt:8-30; ui/transactions/TransactionsScreen.kt:74-85; data/local/Entities.kt.
- **Existing:** FinanceMath accepts WalletEntity/TransactionEntity; AppUiState and composables expose entity lists; FinanceRepository has no domain contract.
- **Problem:** Room schema types cross both dependency boundaries, coupling calculations and UI to persistence shape. Schema evolution can force unrelated screen changes and makes domain-only testing harder.
- **Improvement:** Introduce framework-independent domain ledger models and a repository contract in small slices, map explicitly in data, and keep FinanceMath behavior byte-for-byte equivalent through parity tests. Avoid pass-through use cases.
- **Principle/skill:** Clean Architecture dependency direction, single responsibility; android-architecture, api-and-interface-design.
- **Regression risk:** High for balance/transfer mapping. **Complexity:** High.
- **Acceptance:** Domain source imports no data/local, Android, Room, or Compose type; screen state uses presentation/domain models; existing ledger and backup tests plus mapping parity tests pass.

### High — F3: App host and one ViewModel own every feature
- **Affected:** MainActivity.kt:59-269; MainViewModel.kt:24-123.
- **Existing:** FinanceApp has the full navigation graph, bottom bar, document pickers, restore dialog, and callbacks for all features; MainViewModel constructs data dependencies and handles every feature and file I/O.
- **Problem:** Navigation, feature coordination, I/O, localization of errors, and state ownership are concentrated in two files. This increases change coupling and limits focused ViewModel tests.
- **Improvement:** First extract app composition/navigation wiring without changing routes, then introduce feature ViewModels with immutable StateFlow and stateless screen content one feature at a time. Use manual constructor injection/factories first.
- **Principle/skill:** MVVM, UDF, separation of concerns, constructor injection; android-architecture, compose-architecture.
- **Regression risk:** Medium to high for navigation and state restoration. **Complexity:** High.
- **Acceptance:** MainActivity only sets up the app; each migrated feature has isolated state/actions and navigation callbacks; existing routes, picker flows, and state restoration pass device checks.

### High — F4: Date and extreme-value policy is incomplete at input boundaries
- **Affected:** FinanceRepository.kt:62-74, 112-139, 210-241; BackupValidator.kt:8-38; ui/wallets/WalletsScreen.kt:133-140; ui/components/FinanceComponents.kt:127-138.
- **Existing:** Transaction validation checks positive amount and relationships but not transactionDate/createdAt/updatedAt. Wallet initialBalance is unrestricted Long. Credit-card display negates balance, and MoneyText uses abs(amount).
- **Problem:** An out-of-policy date can enter via repository or backup. A Long.MIN_VALUE balance negates/abs to itself; credit debt or signed money text may display incorrectly. This is a boundary-case integrity risk, not evidence of ordinary-range failures.
- **Improvement:** Agree on a backward-compatible date/value policy, validate in repository and backup validator, and render signed Long edge values safely. Add boundary and existing-backup compatibility tests before tightening accepted data.
- **Principle/skill:** Exact financial data, validation at boundaries; android-data-persistence, test-driven-development.
- **Regression risk:** Medium to high if old backups are rejected. **Complexity:** Medium.
- **Acceptance:** Boundary tests cover Long.MIN_VALUE and extreme timestamps; accepted legacy backups still restore; no displayed debt/sign is wrong for accepted values.

### Medium — F5: Screen composables perform repeated derived work
- **Affected:** TransactionsScreen.kt:90-113, 137-143; ReportsScreen.kt:75-87, 195-234; WalletsScreen.kt:78-127; CategoriesScreen.kt:70-79.
- **Existing:** Filtering, grouping, category maps, trends, and balances run in composable bodies or lazy item content as input lists/state change. Wallet balances scan all transactions for each wallet.
- **Problem:** Large ledgers can repeat O(wallets × transactions) or list grouping work during recomposition. No measured jank or compiler report is available, so this is a static performance candidate.
- **Improvement:** Move feature-level derivations to ViewModels or remember them against precise inputs; retain FinanceMath as the calculation source. Measure before deeper optimization. Keep stable lazy row keys, which already exist in core lists.
- **Principle/skill:** UDF, Compose phase work; compose-audit (ARCH-SCREEN-CONTENT-MIXED), compose-composition-core.
- **Regression risk:** Medium for filtering/report parity. **Complexity:** Medium.
- **Acceptance:** Existing report/filter totals remain identical; recomposition does not recalculate unchanged inputs; release/profileable measurement shows no regression.

### Medium — F6: Validation and failure feedback are scattered
- **Affected:** MainViewModel.kt:88-123; TransactionsScreen.kt:376-408; FinanceRepository.kt:210-241; BackupValidator.kt.
- **Existing:** Form checks a subset of rules; repository validates again; ViewModel converts exception message strings to Vietnamese and catches Exception around all actions.
- **Problem:** Error messages are coupled to English exception text and new validation paths can fall through to generic text. Catching Exception needs explicit coroutine cancellation handling. Form and repository checks can drift.
- **Improvement:** Keep repository authoritative, use typed/domain failures and resource-backed presentation mapping, and rethrow cancellation. Keep local form checks only for immediate field feedback.
- **Principle/skill:** Single source of truth, structured concurrency; android-architecture, code-review-and-quality.
- **Regression risk:** Medium for validation UX. **Complexity:** Medium.
- **Acceptance:** Each expected failure has English/Vietnamese feedback; canceled jobs do not report an operation failure; repository remains the source of ledger rules.

### Medium — F7: Tests do not cover ViewModel/UI state and device execution is pending
- **Affected:** app/src/test/java/com/lieumanh/fintracking/{FinanceMathTest,BackupCodecTest}.kt; app/src/androidTest/java/com/lieumanh/fintracking/FinanceRepositoryInstrumentedTest.kt; MainViewModel.kt.
- **Existing:** 18 JVM tests cover financial math and backups. This audit task executed all three instrumented tests, including both Room repository tests, on a Pixel 7 Pro emulator with zero failures. There are no ViewModel or Compose critical-flow tests.
- **Problem:** Navigation, repeated submission, state transitions, and backup picker/restore still have limited automated evidence; the existing restore test rejects invalid input before replacement rather than interrupting a replacement.
- **Improvement:** Add focused ViewModel and critical Compose-flow tests as features are migrated. Add restore failure-injection/restart coverage with any approved restore redesign. Avoid tests that duplicate implementation internals.
- **Principle/skill:** Automated testing; test-driven-development, compose-quality.
- **Regression risk:** Low to production, medium test maintenance. **Complexity:** Medium.
- **Acceptance:** New tests assert observable loading/error/save/navigation behavior and fail on representative regressions; approved restore redesign has interruption coverage.

### Medium — F8: Localization and design tokens are not centralized
- **Affected:** ui/theme/FinTheme.kt:14-71; ui/components/FinanceComponents.kt:66-89; app/src/main/res/values/strings.xml; feature screens.
- **Existing:** Most UI strings use tr(English, Vietnamese) literals in Kotlin; built-in category names are in a map; colors are centralized partly, while spacing/borders repeat.
- **Problem:** Text cannot use normal resource localization tooling and wording can diverge across screens. Repeated numbers make layout changes error prone.
- **Improvement:** Move affected user-facing strings to English/Vietnamese resources during screen slices. Inventory repeated spacing before adding tokens; retain current appearance and language behavior.
- **Principle/skill:** Localization, DRY, design system; android-ui-engineering, android-accessibility.
- **Regression risk:** Medium for translations/formatting. **Complexity:** Medium.
- **Acceptance:** Migrated screen has no new hardcoded user-facing strings; both languages and light/dark mode render correctly; repeated tokens are reused where genuinely common.

### Medium — F9: Fixed bottom spacing obscures layout ownership
- **Affected:** TransactionsScreen.kt:116-121; ReportsScreen.kt:88-93; WalletsScreen.kt:82-87; CategoriesScreen.kt:81-86; MainActivity.kt:120-132.
- **Existing:** Scaffold passes padding to NavHost, while several lists add a fixed 96.dp bottom inset. Add Transaction is placed in the bottom bar.
- **Problem:** Fixed extra space may be excessive or insufficient for different navigation bars, keyboard, font scale, and window sizes. This is a layout risk; no overlap was reproduced in this audit.
- **Improvement:** Centralize inset-aware content spacing based on Scaffold/window insets and verify screen/bottom-action reachability at multiple sizes.
- **Principle/skill:** Adaptive layout, reusable UI; android-ui-engineering, compose-modifier-system.
- **Regression risk:** Medium for scroll position/action visibility. **Complexity:** Low to medium.
- **Acceptance:** Last item and creation action remain reachable with gesture/three-button navigation, keyboard, large text, and rotated/expanded windows.

### Low — F10: Shared UI code mixes unrelated utilities
- **Affected:** ui/components/FinanceComponents.kt:61-212; ui/components/PeriodPicker.kt; ui/components/AppDropdown.kt.
- **Existing:** FinanceComponents holds formatting, category translation, icon mapping, cards, amount input, choice field, and empty state together; AppDropdown already provides a generic reusable selection component.
- **Problem:** The shared file has several independent reasons to change, although current component reuse is sound.
- **Improvement:** Split by responsibility only when touching the affected code; keep generic widgets independent of ledger entities and avoid creating unused App* components.
- **Principle/skill:** Single responsibility, YAGNI; code-review-and-quality, compose-architecture.
- **Regression risk:** Low. **Complexity:** Low.
- **Acceptance:** Moved functions have unchanged UI behavior and imports; no duplicate component is introduced.

## Coverage of requested dimensions

Clean Architecture and dependency direction: F2. MVVM, UDF, state management, MainActivity, navigation, and DI: F3/F6. SOLID and separation: F3/F10. Repository, Room, DataStore, financial correctness, and error handling: F1/F2/F4/F6. Reuse and design system: F8/F10. Compose performance and layout: F5/F9. Tests and scalability: F5/F7. No evidence of a security leak or destructive migration was found in the sampled production source.

## Compose audit notes

Static signals were checked in context. Core lazy lists already use stable row IDs, and app-level StateFlow collection uses collectAsStateWithLifecycle. The findings above route ARCH-SCREEN-CONTENT-MIXED to compose-architecture and repeated calculation/state work to compose-composition-core. Fixed padding is a layout review candidate. No release profiling was performed; performance severity is therefore Medium. Navigation Compose 2 is an intentional project choice, so a Nav2 leftover signal is not a finding. Audit source: installed compose-audit with its detection catalog and severity rubric; [official Compose best practices](https://developer.android.com/develop/ui/compose/performance/bestpractices).
