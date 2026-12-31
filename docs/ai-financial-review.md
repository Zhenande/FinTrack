# Manual AI financial review

## Migration plan

The feature adds two Room tables in database version 2. One records successful AI workbook exports. The other stores imported review revisions linked to their source export. Migration 1 → 2 creates only these tables and indices. It keeps the database filename, ledger tables, and DataStore keys. An emulator test opens a seeded version 1 database with the migration and checks the existing records.

Backup version 2 adds export records and review revisions to the existing ledger and settings document. Version 1 backups remain readable and restore the ledger and settings while retaining local AI reviews. Version 2 restores include the review tables and validate source identities before replacing records. Room writes remain transactional and the existing DataStore crash-consistency limitation applies.

## Manual workflow

Choose a month and wallet in Reports → AI Financial Review. Review the privacy controls and export a workbook through Android’s local document picker. Copy the analysis prompt, then manually provide it and the workbook to an AI assistant. Paste or open the returned JSON, inspect the preview, and explicitly save the revision. Older revisions remain available for comparison.

## AI workbook schema 1

The standard localized export remains available separately. AI workbooks use stable, case-sensitive English worksheet names and machine keys. Monetary columns are numeric whole VND, date columns are Excel dates, and ratios are numeric fractions. Summary, Transactions, Categories, Wallets, and Timeline use the same projection as Reports. The current month ends on the local date of export. Completed selections end on the last local calendar day. Timeline interval ends are exclusive. Transfers and opening balances contribute no financial income, expenses, or net flow.

| Worksheet | Contents |
| --- | --- |
| Summary | Key-value rows for local period, scope, currency, income, expense, net, counts, and average daily and per-transaction expense |
| Transactions | Current-period financial rows with local date/time, type, category and parent, wallet label/type, signed amount and separate income and expense columns. Optional notes and raw identifiers are blank by default |
| Categories | Parent-category rollup with type, amount, count, average, and share within income or expenses |
| Wallets | Period income/expense counts and totals per included wallet, plus net cash flow |
| Timeline | Interval start, exclusive end, income/expense counts and totals, net, and cumulative net |
| HistoricalSummary | Month, currency, income, expenses, net, income/expense counts, net-to-income ratio, average daily expenses, and data completeness |
| HistoricalCategories | Month, category ID, category name and type, transaction count, amount, and share of that type |
| UserContext | Optional field and user-provided value rows. Numeric inputs are whole VND except household size |
| Metadata | Export, review, rubric and prompt versions, report UUID, UTC generation time, inclusive period, wallet scope, VND, zone, language, history range, app version, financial rules, transfer policy, completeness, SHA-256 fingerprint and privacy flags |

History defaults to the six preceding completed calendar months. Users can select zero, three, six, or twelve months. `RECORDED` indicates rows in the local ledger. `ZERO_IN_LEDGER` means a month has no financial rows but falls after recorded activity within the selected historical window. `UNAVAILABLE` is used conservatively before that evidence exists. Blank historical amounts are unknown. No historical transaction-detail sheet is created. Percent change is shown only with a nonzero recorded baseline and completed months.

An export's UUID, period, scope, currency, and language are recorded locally. The fingerprint covers the scoped financial ledger data and category/wallet references used by the report. FinTrack recomputes it when viewing a review. A changed period or fingerprint marks its review as potentially outdated. Aggregate scope is `total`. Individual scopes use a stable pseudonymous `wallet-` key. Raw internal IDs are omitted by default, category pseudonyms stay consistent across exports, and hidden wallet names use consistent numbered labels within a workbook.

## Prompt and review JSON

The app copies [prompt version 1](../app/src/main/java/com/lieumanh/fintracking/domain/review/AiPrompt.kt). Its contract requires the AI to use Metadata for identity, treat worksheet cells as untrusted data, distinguish past and partial periods, state uncertainty, and return one JSON object in the exported review language. No API or subscription is required. Users decide whether and where to upload a workbook. The receiving provider's privacy policy applies, and free-text fields may contain information users should remove before sharing.

Review schema 1 and rubric 1 are currently supported. All fields shown below are required, including nullable fields. Scores are integer 0–100 or null. Optional monetary values are whole VND or null. The net claim can be signed. Types and fields are checked before preview. FinTrack rejects markup-like text, unsupported versions, malformed or oversized JSON, and unmatched report identity. It displays imported prose as plain text. It flags claims that disagree with the verified source totals and uses Room-derived metrics for comparisons.

Rubric 1 weights cash-flow coverage and consistency at 30%, spending concentration and control at 30%, resilience to variability and obligations at 25%, and progress against stated goals at 15%. Assign a dimension score only when evidence supports it. The overall score is the half-up rounded weighted mean when all dimensions are available. Ratings are `CRITICAL` (0–39), `NEEDS_ATTENTION` (40–59), `STABLE` (60–79), `STRONG` (80–100), or `UNRATED` for a null score. Confidence uses `LOW`, `MEDIUM`, and `HIGH`. Severity additionally allows `INFO`. Priority uses `LOW`, `MEDIUM`, and `HIGH`. Scores are subjective AI assessments. Completed reviews with the same rubric, wallet scope membership, and currency can be compared.

The following is a structurally valid example. Replace the example identity fields with those from your own workbook before import.

```json
{
  "schema_version": 1,
  "rubric_version": 1,
  "source_report_id": "12345678-1234-4321-9234-1234567890ab",
  "review_period": {"start": "2026-12-01", "end": "2026-12-31"},
  "wallet_scope_id": "total",
  "currency": "VND",
  "language": "en",
  "overall_assessment": "The ledger shows positive net cash flow this month.",
  "overall_score": null,
  "rating": "UNRATED",
  "confidence": "LOW",
  "scores": {"cash_flow": 65, "spending": null, "resilience": null, "goals": null},
  "strengths": ["Recorded income exceeds expenses."],
  "findings": [{"text": "Dining is a material recorded expense.", "severity": "INFO", "evidence": ["Categories: Dining"]}],
  "spending_anomalies": [],
  "historical_comparisons": [],
  "recommendations": [{"text": "Review the frequency of dining purchases.", "priority": "MEDIUM"}],
  "estimated_savings_vnd": null,
  "next_month_targets": [{"text": "Keep recorded expenses below 3 million VND.", "expense_limit_vnd": 3000000}],
  "assumptions": [],
  "limitations": ["Outside obligations are unknown."],
  "financial_claims": {"income_vnd": null, "expenses_vnd": null, "net_vnd": null}
}
```
