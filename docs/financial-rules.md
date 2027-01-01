# Financial rules

The [Financial Insights specification](financial-insights.md) defines the all-wallet analysis scope, expense snapshots, new budget and review records, and workbook rules.

This page separates implemented behavior from proposed safeguards. REQUIREMENTS.md remains the product behavior baseline. All authoritative amounts are whole-number VND Long values; no floating-point authoritative money.

## Existing ledger semantics

| Rule | Current behavior |
| --- | --- |
| Wallet balance | Initial balance plus signed effects of all current transactions for that wallet; initial balance is not income |
| Income | Adds amount to destination wallet and period income |
| Expense | Subtracts amount from source wallet and adds positive amount to period expense |
| Transfer | Subtracts from source and adds to destination; one ledger row; excluded from income/expense and net cash flow |
| Total Wallet | Sum of balances of wallets marked Include in Total, including archived wallets and negative credit-card balances |
| Credit card | Same signed balance model as other wallets; negative balance is debt, repayment is a transfer into the card |
| Reports | Current rows are filtered by selected wallet and date; subcategory amounts group under parent |
| Date range | Start of first local day inclusive, start of day after last local day exclusive |
| Category history | Archived categories retain existing transaction relationships |
| Currency display | Whole-number vi-VN formatting, with ₫ or VND style |

FinanceMath implements balance, effect, totalBalance, transaction filtering, period totals, and category aggregation. Repository writes calculate prospective balances with exact arithmetic before commit. Do not duplicate these rules in screens during migration.

## Shopee allocation

Combined Shopee purchases post one wallet expense. Child order items attribute the payment to sub-categories and retain their own classifications. The derived remainder continues to count toward the payment, period expenses, and the Shopee category budget. See [Shopee combined orders](shopee-combined-orders.md).

## Excel reports

- The Reports screen exports a wallet and local calendar range through the Android document picker. The default workbook includes Summary, Transactions, Categories, Wallets, and Timeline. Transfer history is opt-in and uses a separate worksheet.
- The export reads wallet and category references plus scoped transactions inside one Room transaction. Included archived wallets still count toward Total Wallet. Archived categories retain their historical labels and parent relationships. Credit-card purchases are expenses and card repayments are transfers.
- Summary, category, and timeline aggregation use the same exact rules as Reports. Category breakdown groups subcategories under their parents, and Transactions preserves the original category and parent names. Averages round half-up to whole VND. Timeline boundaries use local calendar dates and the end column is exclusive.
- Wallet breakdown shows period cash flow. The ledger stores a mutable initial balance without an effective date or edit history, so exported reports omit opening and closing balances.
- The workbook uses a small in-project Office Open XML writer over the Android platform's Java ZIP streams. It writes worksheet XML row by row and stages the finished file in app-private cache before copying to the chosen local document URI. There is no additional dependency or service. Apache POI's XSSF needs XMLBeans and StAX, and FastExcel's writer retains cell state until flush. The platform writer covers this feature's worksheet styles, dates, filters, and cached formula without adding these dependencies. Native charts are omitted. [Apache POI components](https://poi.apache.org/components/index) · [FastExcel writer](https://github.com/dhatim/fastexcel)
- Financial amounts are numeric whole-VND cells. Export rejects values beyond 15 integer digits and reports date, row, or cell-text limits. User text is stored as literal inline strings, including leading formula characters. [Microsoft Excel limits](https://support.microsoft.com/en-us/excel/excel-specifications-and-limits)

## Existing validation and persistence

Income needs a destination wallet and income category; expense needs a source wallet and expense category. Transfer needs distinct source and destination wallets and no category. Amount must be positive. New transactions cannot use archived wallet/category references, including children of archived parents. Wallet/category edits preserve identity and applicable relationships. Room foreign keys restrict deletion of referenced wallets/categories. Multi-row Room writes use withTransaction.

Backups contain wallets, categories, transactions, and settings. Version 4 additionally carries the Shopee order relationships and items. Decode checks primitive types, version, unique IDs, valid relationships, settings, and arithmetic before restore. Restore replaces the ledger in a Room transaction and updates DataStore with compensating rollback on observed failure. Room and DataStore cannot guarantee one crash-atomic disk commit; an abrupt shutdown can leave preferences out of sync. Do not describe this as fully atomic.

## Proposed safeguards, not current guarantees

- Add explicit transaction-date and timestamp policy at the repository/backup boundary, with compatibility tests for existing backups before rejecting any legacy value.
- Define an explicit acceptable range for initial balances, credit limits, and derived values, then test Long boundary cases and credit-card display calculations.
- Add a durable recovery design if backup restore must be crash-atomic across Room and DataStore.
- Keep a persisted or otherwise robust idempotency strategy only if duplicate writes remain possible after testing the current form guard.
- Validate local-time period edge cases across DST and unusual zones where product scope requires it.

These proposals require separate implementation review. Any change to monetary representation, calculation semantics, backup fields, or database schema needs an explicit migration plan and user approval.
