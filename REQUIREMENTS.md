# FinTracking requirements

This document records the behavior implemented in the source as of 2026-12-28. It is a baseline for future changes, not a list of unapproved features.

## Product scope

- Provide an offline personal finance ledger for wallets, categories, transactions, and reports.
- Store ledger data locally in Room and preferences locally in DataStore. The current app has no account or cloud sync flow.
- Display money as whole Vietnamese dong (VND), with either the ₫ symbol or VND code.
- Offer English and Vietnamese text, with system, light, and dark theme choices.

## Wallets

- Support cash, bank account, credit card, e-wallet, and other wallet types.
- Store an initial balance, optional credit limit for credit cards, display color and icon, sort order, archive state, and an Include in Total choice.
- Calculate a wallet balance from its initial balance plus income, expense, and transfer effects. An initial balance is not income.
- Calculate Total Wallet from wallets marked Include in Total. This calculation also includes an archived wallet if it remains marked Include in Total, and it includes negative credit card balances.
- Preserve transactions when a wallet is archived. Allow archived wallets to be restored and wallets within the same archive state to be reordered.

## Categories

- Separate income and expense categories. Seed the built-in categories only when the category table is empty.
- Support top-level categories and one level of subcategories. A subcategory must have a top-level parent of the same type.
- Allow archive, restore, and ordering within the same type, parent, and archive state. Existing transactions retain their category when it is archived.
- Prevent a category used by transactions from changing type. Prevent a parent with children from becoming a subcategory or changing type while children remain.

## Transactions and balances

- Support income, expense, and transfer transactions with positive, whole-number amounts and a date and time. Notes are optional.
- Income requires a destination wallet and an income category. Expense requires a source wallet and an expense category.
- A transfer requires two different wallets and has no category. It moves value between wallets and does not count as income or expense.
- Support creating, editing, deleting, and duplicating income or expense transactions. Show a confirmation before deletion.
- Show transaction history with wallet, date range, type, category, and text filters. Date ranges include the start and exclude the day after the end.
- Use current ledger rows to calculate balances and reports, so edits and deletions affect derived figures.

## Shopee combined orders

- A configured Shopee expense supports one wallet payment with pending, partial, or complete item allocations.
- Order items inherit the payment scope and contribute to sub-category reporting without posting additional debits. The pending queue follows the current wallet and date filters.
- See [Shopee combined orders](docs/shopee-combined-orders.md) for category setup, allocation behavior, and export rules.

## Reports

- Show period income, expense, net cash flow, category breakdown, and income-versus-expense trend.
- Support current month, previous month, current year, and custom periods; permit filtering by a selected wallet.
- Group subcategory amounts under their parent category in the breakdown. Category rows open matching transaction history with the report's wallet, period, and type.
- An expense category report shows the category total and payment count. When there is spending assigned to a subcategory, a chart and breakdown show the exact expense by subcategory and any Uncategorized amount.
- Selecting a chart segment or breakdown row filters the date-grouped history. The original chart, total, and count stay visible. A filtered combined order shows its matching expense and full payment amount, and still opens the original transaction.

## Local backup and restore

- Export a JSON backup through the Android document picker. The backup supports versions 1–4. Version 4 stores Shopee combined payments and their linked order items.
- Validate backup version, unique IDs, entity relationships, transaction rules, and settings before replacing local data.
- Require confirmation before restore. Restore replaces the local ledger and settings; it is not an incremental merge.

## Implementation constraints

- Keep the single `:app` module and existing Compose, Room, DataStore, and ViewModel architecture unless a future request calls for a change.
- Preserve the ledger rules above and the existing English and Vietnamese UI when changing affected behavior.
- Use the existing Room schema and migrations for future database changes; the current database is version 5.


## Financial Insights and Spending Control

Reports links to all-wallet Financial Insights. It supports optional monthly category budgets, historical spending classifications and financial groups, monthly review and confirmation, and a local workbook and prompt for manual AI analysis. See [Financial Insights](docs/financial-insights.md) for calculation rules, compatibility, and workflow.
