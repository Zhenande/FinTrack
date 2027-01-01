package com.lieumanh.fintracking.domain.insights

internal fun AnalysisRules.definitions(): Map<String, String> = linkedMapOf(
    "Specification" to AnalysisRules.VERSION,
    "Scope" to "All ledger wallets and categories, including archived ones. VND only. Inclusive start and exclusive start of day after end in the export time zone.",
    "Income and expense" to "Sum positive amounts recorded as INCOME and EXPENSE separately. Net cash flow = income minus expense.",
    "Combined Shopee payments" to "Record each payment once in Transactions. Shopee Order Items allocates that amount and posts zero to wallets. Budget consumption uses the full Shopee payment for the parent category and matched allocations for a sub-category. Unallocated amounts remain in expenses. Apply classifications to the amounts they describe.",
    "Credit and transfers" to "Card purchases recorded as expenses count once. All transfers are excluded from cash flow, spending and budgets, including card repayments, savings and investment transfers.",
    "Other ledger movements" to "Opening wallet balances are excluded. The ledger lacks linked refund, reimbursement, adjustment and financing types. Their recorded income or expense type is retained; no movement is inferred from merchant or wallet names.",
    "Spending nature" to "NEED, WANT, or UNCLASSIFIED. Essential and discretionary amounts sum the matching expense transactions. Income after essentials = income minus essential spending, available when all expense amounts have a known nature.",
    "Recurrence and intent" to "FIXED and VARIABLE are independent of PLANNED, UNPLANNED and IMPULSIVE. Every dimension has its own UNCLASSIFIED value; only explicit IMPULSIVE counts as impulsive.",
    "Expense composition ratios" to "Known nature, recurrence, or impulsive amount divided by total expense. A ratio is unavailable if there are no expenses or no classified amounts on its dimension.",
    "Cash flow and savings rates" to "Cash flow surplus rate = net cash flow divided by positive income. Actual savings amounts and rates are unavailable because internal transfer purpose is not identified.",
    "Classification coverage" to "Expense amount with all three classifications present divided by total expense. Each unknown dimension is reported independently.",
    "Frequency and amounts" to "Count includes each expense once per analytical view. Frequency = count divided by calendar days in the period. Active days count distinct local dates. Average = total divided by count. Median uses the middle amount or mean of the two middle amounts. Empty slices have no transactions.",
    "Small transactions" to "Sum positive expense amounts at or below " + smallThreshold + " VND. The threshold is a report parameter under this specification; it has no spending-quality implication.",
    "Budget performance" to "Exact historical category match. Remaining = max(budget minus spending, 0). Exceeded = max(spending minus budget, 0). Utilization = spending divided by a positive budget.",
    "Budget thresholds" to "GOOD at or below " + watchPercent + "%, WATCH above that through 100%, EXCEEDED above 100%. Status uses exact amounts. A missing budget is NOT_APPLICABLE. Compliance is the share of effective budgets within their limit. Month-to-date status is provisional.",
    "History and comparisons" to "Closed periods require user-confirmed, current revisions for comparisons. Month-to-date compares the same day numbers in confirmed historical months; unavailable when a baseline month lacks the requested last day.",
    "Change" to "Selected amount minus baseline monthly mean. Relative change uses the unrounded difference divided by a positive baseline mean. Ratio changes are differences in percentage points. Growth contribution is slice change divided by positive overall expense growth.",
    "Rounding" to "Amounts are whole VND. Averages, medians and absolute changes round half up to whole VND. Ratios round half up to ten decimal places before display.",
    "History identity" to "An expense keeps the category and group effective when saved. Later defaults, mappings, renames and archives apply prospectively. A transaction category edit can deliberately adopt a different snapshot.",
    "Data completeness" to "A closed month is complete only with explicit user confirmation and a matching source revision. Empty confirmed months are known zero. Other recorded values may have missing entries."
)

internal fun insightPrompt(vietnamese: Boolean): String {
    val instructions = if (vietnamese) """
        Phân tích tệp Excel FinTracking đính kèm và trả lời bằng tiếng Việt.
        Dùng số liệu do ứng dụng tạo làm kết quả có thẩm quyền. Tuân theo Analysis Rules và dùng cùng cấu trúc ở mọi kỳ.
        Dẫn số liệu cho mỗi nhận định quan trọng. Phân biệt dữ kiện và giả định. Nêu chỗ thiếu dữ liệu, giải thích biến động có bằng chứng và đưa nguyên nhân chưa xác minh dưới dạng câu hỏi.
        Chỉ tính mỗi khoản gộp Shopee một lần. Dùng Shopee Order Items để phân tích phân bổ theo danh mục con.
        So sánh các kỳ tương đương. Xem ghi chú tháng và khoản chi đặc biệt. Ưu tiên các danh mục người dùng đã đặt ngân sách.
        Chi theo mong muốn có thể phù hợp mục tiêu; chỉ giao dịch được đánh dấu IMPULSIVE mới được tính là bốc đồng.
        Phân biệt thặng dư với tiền thực sự chuyển vào tiết kiệm. Không tự tạo giao dịch, mục tiêu, thu nhập hoặc số dư tiết kiệm, không đổi kết quả tính hoặc trạng thái ngân sách.
        Tập trung vào biến động có ý nghĩa và đưa hành động thực tế, đo được. Dùng 12 mục bên dưới, dịch tiêu đề sang tiếng Việt.
    """.trimIndent() else """
        Analyze the attached FinTracking workbook using the same framework for every reporting month.
        Treat engine-generated numbers as authoritative and follow Analysis Rules. Cite numerical evidence for each material assessment and distinguish facts from assumptions.
        Count each combined Shopee payment once. Use Shopee Order Items to analyze how the payment is allocated.
        Explain meaningful changes where evidence exists. State what is missing or incomplete and phrase unknown causes as questions. Compare only comparable periods.
        Consider exceptional expenses and the monthly notes. Prioritize categories with user-selected budgets. Discretionary spending can support the user's priorities. Count only explicitly IMPULSIVE expenses as impulsive.
        Separate cash-flow surplus from actual savings. Never invent transactions, goals, income, or savings balances, and never override calculated values or budget statuses.
        Focus on practical, measurable actions. Use these twelve sections in order.
    """.trimIndent()
    val sections = listOf(
        "Executive Summary", "Income and Cash Flow Analysis", "Expense Composition Analysis", "Budget Performance",
        "Spending Behavior Analysis", "Savings and Surplus Assessment", "Historical Comparison",
        "Unusual Expenses and Exceptions", "Improvements Compared With Previous Months", "Areas Requiring Attention",
        "Recommended Actions for the Next Month", "Data Quality and Analysis Limitations"
    )
    return instructions + "\n\n" + sections.mapIndexed { index, title -> "${index + 1}. $title" }.joinToString("\n")
}
