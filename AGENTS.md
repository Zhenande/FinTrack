# FinTracking agent guidance

## Before every change
1. Read `REQUIREMENTS.md`, `PROJECT_STATUS.md`, `CHANGELOG.md`, this file, and the relevant `docs/` pages. Check documented rules against affected source and tests.
2. Identify affected features and layers; select only relevant project skills from `.agents/skills/` using `docs/agent-skills.md`. For Compose work, pair an Android skill with a relevant Compose skill. Project rules override skill examples.
3. Inspect existing components, utilities, validation, and tests before adding patterns. Preserve unrelated edits. Implement the smallest maintainable solution.

## Architecture and state
- Keep one `:app` module, Compose/Material 3, existing Navigation Compose, Room, DataStore, and MVVM. Do not add modules, a DI or navigation framework, strict MVI, quality tools, or runtime dependencies without approval.
- Organize presentation by feature. Keep Activity and navigation wiring at the app entry point; move meaningful screen state and actions into screen-level ViewModels as features evolve. Expose immutable `StateFlow`, collect with lifecycle awareness, use UDF, and keep reusable composables stateless and free of ViewModels.
- Separate presentation, domain, and data responsibilities. Domain models and financial rules must not depend on Android, Compose, or Room. Put repository contracts in domain and implementations/mappers in data when establishing a boundary. Use cases need meaningful business operations; avoid pass-through wrappers.
- Prefer constructor injection and simple app-level manual wiring with the current stack. Keep navigation separate from business logic. Follow SOLID, DRY, KISS, and YAGNI; avoid oversized classes and speculative abstractions.
- Reuse existing UI components before extracting new ones. Shared components and tokens belong in `ui/components` and `ui/theme`; feature-only components stay with their feature. Follow `docs/design-system.md`. Respect Scaffold padding, insets, adaptive sizes, stable lazy keys, and Compose effect lifecycles.

## Data and financial integrity
- Normal application startup, development builds, deployments, and database migrations must never silently delete or reset persisted user data. Keep instrumented tests on their dedicated application ID so test installation and cleanup cannot affect the normal app.
- Room is the ledger source of truth; DataStore holds preferences. Keep DAOs and entities in data, use explicit mapping when domain and persistence differ, and perform multi-record ledger changes in Room transactions. Keep I/O asynchronous and main-safe.
- Keep whole-number VND `Long` storage and exact arithmetic. Never use `Float` or `Double` for authoritative money. Preserve `FinanceMath` balance/report semantics, transfer exclusion from income/expense, archived wallet Include in Total behavior, credit liabilities, category relationships, and inclusive-start/exclusive-end periods.
- Keep transaction and backup validation in repository/validator boundaries. Validate amounts, dates, wallet/category references, and backup relationships. Guard duplicate submission. Never silently discard records or log sensitive financial data.
- Do not change money storage, financial behavior, backup format, or database schema without an explicit migration plan and user approval. For approved schema changes, add a Room migration, update exported schema, and test migration and backup compatibility. Never use destructive migration as a shortcut.
- Room and DataStore do not share a crash-atomic transaction; preserve and document the current restore behavior until a separately approved design changes it.

## UI, Kotlin, and verification
- Follow official Kotlin conventions, structured concurrency, cancellation, explicit error handling, and null-safe code. Keep public APIs small. Use string resources for new user-facing text, support English and Vietnamese, locale-aware money/dates, light/dark themes, accessibility semantics, touch targets, and larger fonts.
- Test financial calculations, validation, repository writes, migrations, and backups when their rules change. Test ViewModel transitions and critical Compose flows where useful. Preserve existing tests and do not weaken them. Use existing lint; propose new tooling separately.
- After implementation, update `PROJECT_STATUS.md` with actual verification and remaining issues, and add a `CHANGELOG.md` entry. Report build/test results accurately.

## Git workflow
- Use focused Conventional Commits if a commit is explicitly requested; otherwise do not commit or push. Review working-tree and staged diffs first. Preserve unrelated changes.
- Never commit secrets, personal financial data, or generated builds. Run relevant tests before committing application changes. Never force-push or rewrite published history without explicit approval.
- Preserve installed Agent Skills, references, licenses, attribution, and pinned revisions when updating them. See `docs/agent-skills.md`.
