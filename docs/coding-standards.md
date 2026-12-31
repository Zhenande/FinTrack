# Coding standards

Use these project rules with root AGENTS.md and the relevant installed skills. Apply official [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html).

## Kotlin and responsibilities

Use descriptive names, small cohesive files, immutable state, explicit null handling, and minimal public APIs. Avoid non-null assertions unless an invariant is established and tested. Keep domain policy and exact financial arithmetic outside composables. Avoid utility wrappers or extension functions that obscure a simple operation. Keep feature-specific implementation in its feature package and shared code reusable without feature entities.

## MVVM and Compose

Screen routes wire a screen-level ViewModel, lifecycle-aware StateFlow collection, and navigation callbacks. Stateless screen/content functions receive state and callbacks; reusable controls receive only the values they need. Make loading, empty, content, and error states explicit where applicable. Hoist state to the lowest owner that must share it; use rememberSaveable for transient user input when process recreation matters. Do not expose mutable flows. Do not send ViewModels into shared components.

Avoid costly filtering, grouping, formatting, or balance calculation in a hot composition path when it can be derived once in ViewModel or remembered against stable inputs. Use stable lazy item keys. Use remember and derivedStateOf only when they remove real repeated work or unnecessary invalidation. Use LaunchedEffect/DisposableEffect with correct keys and cleanup. Do not add stability annotations or persistent collections speculatively. Verify performance concerns with release/profileable measurements before major optimization.

## Concurrency and errors

Use viewModelScope or another lifecycle-owned scope and suspend repository APIs. Use Dispatchers.IO for blocking document I/O and Dispatchers.Default only for substantial CPU work. Preserve CancellationException when handling failures; never silently swallow errors. Convert domain/data failures to localized, actionable UI state or messages at the presentation boundary. Do not log ledger contents, backup JSON, or financial amounts.

## Data and persistence

Room entities and DAOs belong in data. Map to domain models when defining the domain boundary. Expose observable ledger state via Flow. Validate at repository/validator boundaries and use Room transactions for dependent writes. Preserve existing schema and backup format unless a separate approved migration changes them. Test migrations, round trips, invalid inputs, and failed restores whenever these paths change.

## Naming and tests

Name state types by feature, for example TransactionsUiState, and actions as verbs. Name tests for observable behavior. Add focused tests for ledger math, validation, backup compatibility, ViewModel transitions, and critical UI flows when changed. Prefer regression tests that fail for the bug being fixed. Keep current JUnit4 tests unless a separate tooling change is approved. Run relevant Gradle tests, debug assembly, and lint as appropriate; distinguish compiled instrumented tests from executed device tests.
