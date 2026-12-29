# FinTracking agent guidance

## Before changing code

1. Read `REQUIREMENTS.md`, `PROJECT_STATUS.md`, this file, and `CHANGELOG.md`.
2. Inspect the affected source and tests; treat the documents as a baseline that must be checked against code.
3. Identify any conflict between the requested change and the recorded ledger rules before implementation.
4. Preserve existing functionality and avoid unrelated refactoring.

## Project conventions

- Keep the current single-module Kotlin Android architecture: Compose and Material 3 UI, a ViewModel for UI state and actions, a repository for data operations, Room for ledger data, and DataStore for settings.
- Keep transaction and backup validation in the repository and validator layers. Keep derived balance and report calculations in `FinanceMath`.
- Preserve whole-number VND amounts, transfer semantics, category relationships, and Include in Total behavior unless a request explicitly changes them.
- Maintain English and Vietnamese UI text in affected screens.
- Use a Room migration and update the exported schema if the database shape changes.
- Add or update focused tests when changing ledger calculations, validation, backup format, or other business rules.

## After an implementation task

- Update `PROJECT_STATUS.md` with the actual state, verification performed, and remaining issues.
- Add an entry to `CHANGELOG.md` describing the completed change.
- Report build and test results accurately; do not imply that a check ran when it did not.

## Git workflow

- Use Conventional Commits and keep each commit focused and meaningful.
- Preserve unrelated user changes. Review the working tree diff and staged diff before committing.
- Never commit secrets, personal financial data, or generated build artifacts.
- Run relevant tests before committing application changes.
- Never force push or rewrite published history without explicit approval.
- Do not automatically commit or push future development changes unless explicitly requested.
- Preserve installed Agent Skills and their licensing or attribution instructions.
- Continue following the project architecture and coding standards above.
