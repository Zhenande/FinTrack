# Shopee combined orders

## Editing and category setup

Use the Shopee expense category in Add Transaction and select **Combine order**. Existing ledgers can designate a top-level expense category for combined Shopee orders in Categories. New starter lists include Shopee. The capability uses the reserved `shopee` category key and survives renaming. Use the existing category editor and choose Shopee as the parent to create a sub-category with its own label, color and icon. Archive a sub-category referenced by an order to keep its historical allocations available.

Enter the final VND charge, including fees and after discounts. Save with no items or with a partial allocation and return from **Pending allocation** under Transactions. The queue uses the current wallet and calendar period. Child amounts can be adjusted manually when a voucher is shared. Changing the payment amount refreshes the summary immediately. Removing an item makes its allocation available again. Removing Combine order or changing its category with allocations requires confirmation.

## Room and backups

Room migration 4 → 5 adds `combined_orders` and `shopee_order_items`. It preserves existing transaction, category and wallet rows. The payment remains in `transactions`. The two tables use cascading foreign keys from payment to order to item. A restricted category foreign key preserves referenced sub-categories. The repository validates relationship scope, sub-category eligibility, item identity and total allocations in the same Room transaction as the write. Item IDs and expense snapshots are preserved through edits and reordering. Wallet, parent category and date are inherited from the payment.

Backup version 4 carries combined orders and ordered items. Backups of earlier formats remain readable. Restore validates the full graph before changing the ledger and writes it in one Room transaction. Existing DataStore compensation and its crash-atomicity limitations also apply to combined order restores.

## Accounting and analysis

`Transaction.combinedOrder` holds analytical child expenses. `FinanceMath` uses the parent payment for wallet effects, credit-card liabilities, cash flow, and payment counts. Expense attribution uses the child amounts plus a derived remainder. Creating, editing, or removing an item cannot move money by itself. Allocation status is derived and is never written to the database.

Reports show the Shopee total, individual sub-category totals, separate payment and item counts, and unallocated spending. An ordinary expense directly assigned to Shopee contributes to the unallocated analytical amount. A regular expense recorded directly in a Shopee sub-category contributes to that category with zero combined order items. A parent category budget consumes the entire Shopee total. Sub-category budgets consume their corresponding amounts. Classifications use the saved child values and category defaults. Shopee and its labels do not imply any spending intent.

Opening the parent category from Reports shows a chart of the allocated expenses by subcategory. Direct expenses in the parent and the unallocated remainder of a combined payment appear together under **Uncategorized** when the period includes any subcategory spending. Each breakdown count is the number of distinct payments contributing to that group. A payment can contribute to several group counts and still counts once in the category summary. The expense split uses the exact stored item amounts and the derived remainder. Percentages round half up to one decimal place for display.

Filtering an expense group changes the visible rows and date subtotals to that group's expense. A matching combined row shows its share of the expense and the original payment amount. Expanding the row shows matching allocated items, and opening the row shows the full transaction. Expense attribution uses saved allocations for fees and discounts. Income entries, including reimbursements entered as income, follow the existing income reporting rules.

Excel keeps payments in Transactions. The linked **Shopee Order Items** sheet contains analytical amounts and zero wallet posting for every item. **Shopee Spending** lists reconciled amounts, counts, and averages. The AI review workbook uses consistent exported aliases for parent and child IDs when internal IDs are excluded, and suppresses item descriptions, notes and references when transaction notes are excluded. Financial Insights includes the allocation rule in its analysis instructions.
