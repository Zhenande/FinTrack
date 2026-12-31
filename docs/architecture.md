# Architecture

## Current implementation (2026-12-29)

FinTracking is one offline :app module. MainActivity owns the Compose app host, Navigation Compose graph, bottom navigation, document pickers, restore dialog, and snackbar. MainViewModel is the only ViewModel: it constructs AppDatabase, AppPreferences, and FinanceRepository, combines their flows into AppUiState, and handles every feature action plus backup file I/O. Screen composables under ui/{transactions,reports,wallets,categories,settings} render Room entities directly and keep some screen state locally. FinanceRepository owns ledger writes and validation; FinanceMath owns most derived balances and reports. Room version 1 stores wallets, categories, and transactions; DataStore stores settings. There is no DI library, network layer, or account flow.

This is a pragmatic MVVM starting point with a real repository and lifecycle-aware collection at the app host. It is not yet a strict Clean Architecture boundary: domain/FinanceMath imports Room entities, the UI consumes them, and the ViewModel constructs data implementations. See architecture-audit.md for evidence and priority.

## Target within the existing module

Dependency direction for new or moved code: presentation -> domain contracts and operations; data -> domain contracts and models. The app composition root constructs data implementations and passes them to ViewModels. Domain must not import Android, Room, or Compose. Keep direct repository calls when a use case would only forward arguments. Add a use case when a business operation is reused, coordinates multiple repositories, or encapsulates meaningful policy.

| Area | Responsibility |
| --- | --- |
| App entry | Activity setup, app theme, navigation graph, document-picker registration, and dependency assembly |
| Presentation feature | Screen route/ViewModel, immutable UI state, explicit actions, stateless rendering, navigation callbacks |
| Shared UI | Reusable controls, theme tokens, accessibility and layout conventions |
| Domain | Ledger models, repository contracts, exact calculations, validation policy, meaningful use cases |
| Data | Repository implementations, Room entities/DAOs, DataStore, backup codec, explicit mappers |

Data flows from Room and DataStore through repositories to ViewModels and immutable StateFlow UI state, then into screen composables. User actions flow back to the screen ViewModel; navigation remains in the route/app host. Room remains the single source of truth for financial rows. DataStore remains the preference source. Preserve the existing Navigation Compose framework.

## Feature organization (recommended, no move approved yet)

    com.lieumanh.fintracking/
      app/                 MainActivity, FinanceApp navigation, AppContainer/factories
      presentation/
        transactions/      route, ViewModel, UiState, screen, form and detail UI
        reports/           route, ViewModel, UiState, screen and charts
        wallets/           route, ViewModel, UiState, screen and form
        categories/        route, ViewModel, UiState, screen and form
        settings/          route, ViewModel, UiState and screen
        backup/            picker/confirmation UI and backup action coordination
      ui/
        components/        application-wide components only
        theme/             color, typography, shape and spacing tokens
      domain/
        model/             framework-independent ledger models
        repository/        repository contracts
        finance/           FinanceMath and validation rules
        usecase/           only meaningful operations
      data/
        local/             Room database, entities, DAO, migrations
        preferences/       DataStore implementation
        repository/        repository implementations
        backup/            codec and restore orchestration
        mapper/            persistence/domain translations

A package move must be a small, independently tested slice. Do not rename the database, table, JSON fields, or persisted preference keys as part of a package reorganization.

## Dependency injection strategy

Prefer constructor injection and a small manual app container/factory first. Keep Android Context at the composition root or data implementations, not in domain rules. Introduce a DI framework only if constructor wiring becomes materially difficult and after approval; Hilt examples in the installed Android skill are illustrative, not a mandate. Keep the single Gradle module.

## Architectural references

- [Android architecture recommendations](https://developer.android.com/topic/architecture/recommendations)
- [Android domain layer guidance](https://developer.android.com/topic/architecture/domain-layer)
- [Compose performance practices](https://developer.android.com/develop/ui/compose/performance/bestpractices)
- [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html)
