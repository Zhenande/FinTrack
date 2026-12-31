# Phased architecture migration plan

Status: proposed only. No source migration is authorized by this plan. Begin a phase only after the audit and plan are reviewed and explicitly approved. Each slice should leave the existing :app build and financial semantics intact. Start from the highest-risk findings in architecture-audit.md; do not combine package moves with money/schema/backup changes.

## Priority order

1. Confirm and design recovery for cross-store restore (F1) and boundary policies (F4), with separate financial approval before behavior changes.
2. Establish dependency assembly and app host boundaries (F3), then migrate one feature's state at a time.
3. Introduce domain contracts/models and mappers with parity tests (F2).
4. Consolidate UI/resource/layout patterns only where real duplication exists (F8-F10).
5. Close device, state, and measured performance evidence gaps (F5/F7).

## Foundation: app assembly and boundaries

- Extract the existing FinanceApp navigation and picker orchestration from MainActivity into app-level files, preserving route strings, back-stack behavior, bottom action, and restore confirmation.
- Introduce a small manual app container/factory that owns AppDatabase, AppPreferences, and repository creation. Pass dependencies through constructors rather than building them in MainViewModel. No Hilt dependency.
- Record package boundaries from architecture.md and prohibit domain imports from data in new code. Do not mass-move files yet.
- **Verify independently:** debug assembly, 18 existing JVM tests, navigation/back-state smoke check, backup picker/confirmation check. MainActivity should only configure edge-to-edge and app content.
- **Risk:** navigation state or URI callback regression. **Approval:** migration start.

## Presentation: feature state and UDF

- Migrate transactions first because submission and ledger filters are most important. Add a TransactionsViewModel with immutable StateFlow, explicit loading/empty/content/error state, and stateless content. Preserve form state across recreation and the current duplicate-submit guard.
- Then migrate reports, wallets, categories, settings, and backup coordination in separate changes. Each route owns navigation callbacks; shared UI receives values and events, never ViewModels.
- Keep Navigation Compose 2 and current destination behavior. Move derived list/report inputs out of hot composable bodies only with parity tests and performance evidence.
- **Verify independently per feature:** JVM ViewModel transition tests, existing ledger tests, relevant Compose/device flow, English/Vietnamese state and back navigation.
- **Risk:** state restoration, filter semantics, callback ordering. **Approval:** covered by approved phase; navigation-framework change requires separate approval.

## Domain and data: contracts without semantic changes

- Create plain Kotlin wallet/category/transaction models and a domain repository contract in one vertical slice. Implement explicit data mappers and a repository adapter while Room remains the authoritative ledger.
- Move FinanceMath to domain models only after parity tests cover archived Include in Total, transfer conservation/report exclusion, credit card debt, edited/deleted rows, parent category grouping, and date boundaries.
- Keep transaction and backup validation at repository/validator boundaries. Add use cases only for meaningful operations such as coordinated restore or report preparation, not one-line forwarding.
- Retain Room v1 and JSON backup v1. Any changed schema, money type, calculation, or backup contract needs a separate reviewed migration and approval.
- **Verify independently:** all JVM math/codec tests, mapping round trips, repository instrumented tests, exported schema unchanged, backup compatibility.
- **Risk:** highest for subtle financial mapping drift. **Approval:** financial behavior changes separately.

## Design system: reuse demonstrated patterns

- Move new/affected text to English and Vietnamese string resources; preserve built-in category names and selected-language behavior.
- Inventory shared components and repeated values. Keep AppDropdown, PeriodPicker, SummaryCard, AmountField, and EmptyMessage as existing reuse points. Extract tokens/components only after repeated compatible use is confirmed.
- Replace fixed bottom padding with inset-aware list padding, then test last-item/action visibility on compact and expanded windows, rotation, keyboard, and larger fonts. Avoid redesign.
- **Verify independently:** screenshots or manual comparison for both languages and themes, accessibility semantics, scroll/action reachability.
- **Risk:** spacing and translation regressions. **Approval:** redesign or new navigation component separately.

## Quality and performance

- Execute existing Room instrumented tests on an emulator/device. Add focused ViewModel, repository failure, Compose transaction flow, and approved migration tests.
- Review cancellation and typed errors. Run debug assembly, unit tests, lint, and AndroidTest compilation; run device tests where available.
- Use compose-audit findings as hypotheses. Measure release/profileable recomposition and scroll behavior before adding caching or new tooling. Propose Detekt, Ktlint, compiler reports, or benchmark dependencies separately if evidence justifies them.
- **Verify independently:** no weakened tests, documented executed counts, no new lint errors, unchanged ledger results, measured non-regression for optimized paths.
- **Risk:** test maintenance and premature optimization. **Approval:** new tools/dependencies separately.

## Decisions requiring explicit review

- Approval to start the migration, phase or slice by slice.
- Durable restore strategy across Room and DataStore, including failure semantics.
- Allowed date/amount boundary policy and compatibility handling for existing backups.
- Any database or backup format migration; any change to VND storage or financial calculations.
- Any DI framework, navigation-framework switch, multi-module split, runtime dependency, or screen redesign.
