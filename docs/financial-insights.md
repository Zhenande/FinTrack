# Financial Insights and Spending Control

## Architecture

The Reports destination opens a screen-scoped Insights ViewModel. The ViewModel combines the selected period with Room invalidation snapshots and presents immutable state to Compose. Room reads the ledger and Insights configuration in one transaction. The domain calculates totals, spending behavior, budget status, review revisions, and historical comparisons. The workbook writer formats that same output with the existing streaming XLSX writer. Transaction edits still go through the ledger repository. The document picker and share action run locally through Android.

## Migration and compatibility

Room version 4 adds nullable expense snapshot columns to transactions, an optional category policy table, financial groups, effective-dated budget rules, and monthly reviews. The migration snapshots existing expense category IDs and persisted names and leaves the three classifications and financial group empty. Existing wallet balances, reports, AI export and imported review records, and category setup remain intact.

A category policy belongs to one expense category and is deleted with it. The optional group reference is restricted, and groups can be archived. Historical category and group identifiers and labels are values captured on the expense, so current category mappings and group renames have no retroactive effect. Historical identifiers intentionally have no foreign key to the current category or group. Category deletion still reassigns the ledger reference for ordinary Reports. Insights keeps the original snapshot. Explicitly choosing a different category during an expense edit adopts the new category and its current group. Classification edits keep the original group and category unless that ledger category changes.

Budget rules have effective calendar months. A recurring change begins in the selected month and ends when superseded or explicitly stopped. A month-only override affects just its selected month. Past rules remain available. Archived and deleted categories retain budget and expense history. Budget totals apply to the specific category, including custom subcategories.

A version 3 backup carries the added state and expense snapshots. Version 1 and 2 backups remain readable. Restoring one backfills expense category identity from its own category data. Existing local group, budget and review records remain available. Category policies survive when their category ID still exists as an expense category in the restored ledger. A review with a different restored data revision requires re-evaluation. Insights state is restored with the ledger transaction. The existing Room and DataStore commit limitation applies.

Migration verification uses the exported Room schema and a database created with the legacy schema in a dedicated test application.

## Financial analysis specification

The domain engine uses the existing FinanceMath exact totals over the all-wallet ledger. Archived wallets and categories remain in this view. The current Reports wallet filter and balance calculations keep their own scope. Slices use the actual expense category rather than also charging its parent. Category, group and classification views each describe the same expense once. Their totals must not be added across views.

| Measure | Formula or rule |
| --- | --- |
| Income, expenses, net cash flow | Sum ordinary recorded INCOME and EXPENSE separately. Net is income minus expense. |
| Need and want | Sum amounts with the respective nature. Each classification dimension reports its own unclassified total. |
| Income after essentials | Income minus known need expenses, available when no expense amount has unknown nature. |
| Fixed and variable | Sum amounts with the respective recurrence value. |
| Planned, unplanned and impulsive | Sum amounts with the respective explicit intent. Confirmed impulsive is independent of necessity and recurrence. |
| Expense ratios | Known amount on the requested axis divided by total expense. The result is unavailable when the denominator is zero or that axis has no known amount. |
| Coverage | Expense amount classified on all three axes divided by total expense. Zero coverage is meaningful when expenses were recorded. |
| Cash-flow surplus rate | Net cash flow divided by positive recorded income. Can be negative. |
| Actual savings | Unavailable. Internal transfers lack a reliable savings or investment designation. |
| Frequency | Number of expense transactions divided by the number of calendar days in the selected period. Active-day count is the number of local dates with an expense. |
| Average, median and largest | Total divided by count, statistical median of individual amounts, and maximum amount. Average and even-count median round half up to whole VND. |
| Small transactions | Sum individual expenses whose amount is at or below the configured threshold. The default is 50,000 VND. |
| Remaining and exceeded budget | The positive parts of budget minus actual, and actual minus budget respectively. |
| Utilization | Actual expense divided by a positive budget. GOOD at or below 90%, WATCH above 90% through 100%, EXCEEDED above 100%, and NOT_APPLICABLE without an effective budget. Boundaries compare exact amounts. |
| Historical change | Selected total minus the baseline monthly mean; absolute monetary change rounds half up to whole VND. Divide the unrounded change by the positive baseline for relative change. Financial ratio changes are percentage-point differences. |
| Contribution to expense growth | Unrounded slice change divided by positive overall expense growth. Negative contributions are possible when other categories drive growth. |

Amounts are stored as whole VND `Long` and accumulated using exact integers. Ratios round half up to ten decimal places before rendering. The comparison baseline is the same calendar month last year or the mean of the prior one, three, or six eligible months. Closed months need explicit, current confirmation. Month-to-date compares equal day numbers against confirmed history and omits a comparison if any required month is shorter than the selected elapsed period. Confirmed empty months establish zero, while unconfirmed ledger totals remain recorded amounts. Category activity that first appears in the selected month can contribute an absolute increase, with its relative change unavailable from a zero baseline.

The ledger represents credit-card purchases as expenses and card repayments as wallet transfers. All transfers are excluded from ordinary spending, including savings and investment moves. Opening balances are wallet properties and excluded from flow. The ledger lacks typed adjustments, refund and reimbursement links, loan principal, and investment account semantics. Flows entered as ordinary income or expenses retain their recorded types. No currency conversion is performed.

## Monthly review and export

Open **Reports → Financial Insights**. Select a month, review spending and budgets, and use Spending Behavior to find incomplete classifications. The bulk dialog can apply known values to selected expenses and leaves unspecified fields as entered. Use Monthly Review to record notes, exceptional events, and explicit data-entry confirmation. Confirmation is tied to a deterministic revision of transaction data, period, time zone, effective budgets, and rule parameters. A stale confirmation is visible and requires review. The current month is presented as month-to-date even after the entered transactions are confirmed.

Export for AI Analysis opens the Android document picker. The date range can cover the selected month or custom dates, with optional historical context. The spreadsheet includes identifiers, wallet and category labels, notes, classified spending, and applicable reporting limits. A separate manual action copies the analysis prompt in English or Vietnamese. Use the system share picker to share the exported file, or upload it through the chosen AI assistant.

| Worksheet | Contents |
| --- | --- |
| Report Metadata | Version, export time and time zone, boundaries, currency, review and data entry status, coverage and limitations |
| Transactions | Primary range ledger rows, expense snapshot, wallet names, transaction notes and transfer row reference |
| Monthly Summary | Authoritative engine totals and ratios with separately labeled monthly context |
| Category Breakdown | Category totals, count, average, prior-period change and contribution |
| Financial Groups | Group totals, composition, behavior and historical contribution |
| Budget Analysis | Effective month and origin of each rule, spending, progress and status |
| Spending Behavior | Count, average, median, maximum, frequency, small-spend and impulsive metrics, coverage |
| Historical Comparison | Comparable baseline slices, changes, ratio differences and category/group contributions |
| Monthly Review Notes | Confirmations, context notes and exceptional expenses |
| Analysis Rules | FINTRACK-FINANCIAL-ANALYSIS-1.0 parameters, formulas, exclusions, rounding and completeness |
| AI Instructions | The same reusable twelve-section prompt offered in the app |

The export uses the existing streaming XLSX generator and app-private staging before writing the document URI. Excel numeric precision and cell size limits apply. Historical rows are labeled separately from the primary range. Monthly budget figures use their calendar month, or elapsed days in the ongoing month. The existing manual AI review and legacy Excel report remain independently available from Reports.

Future extensions include explicitly linked refunds and reimbursements, principal and interest attribution, reliable savings and investment designations, and more report-level accessibility and device coverage.

