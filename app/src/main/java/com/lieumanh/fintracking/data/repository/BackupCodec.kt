package com.lieumanh.fintracking.data.repository

import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.data.local.CombinedOrderEntity
import com.lieumanh.fintracking.data.local.ShopeeOrderItemEntity
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.data.review.AiBackupCodec
import com.lieumanh.fintracking.domain.model.CategorySetup
import com.lieumanh.fintracking.data.local.ExpenseSnapshotColumns
import org.json.JSONArray
import org.json.JSONObject

object BackupCodec {
    const val VERSION = 4
    private const val INSIGHTS_VERSION = 3
    private const val AI_VERSION = 2
    private const val LEDGER_ONLY_VERSION = 1

    fun encode(snapshot: LedgerSnapshot): String {
        BackupValidator.validate(snapshot)
        return JSONObject().apply {
            put("version", when {
                snapshot.combinedOrders.isNotEmpty() -> VERSION
                snapshot.insightSettings != null || snapshot.transactions.any { it.expense != null } -> INSIGHTS_VERSION
                snapshot.ai != null -> AI_VERSION
                else -> LEDGER_ONLY_VERSION
            })
            if (getInt("version") >= INSIGHTS_VERSION) put("insights", InsightsBackupCodec.encode(
                snapshot.insightSettings ?: com.lieumanh.fintracking.domain.insights.InsightSettings()
            ))
            if (getInt("version") == VERSION) {
                put("combinedOrders", JSONArray().apply {
                    snapshot.combinedOrders.forEach { put(JSONObject().put("transactionId", it.transactionId)) }
                })
                put("shopeeOrderItems", JSONArray().apply {
                    snapshot.orderItems.forEach { put(orderItemJson(it)) }
                })
            }
            snapshot.ai?.let { put("ai_review", AiBackupCodec.encode(it)) }
            put("wallets", JSONArray().apply { snapshot.wallets.forEach { put(walletJson(it)) } })
            snapshot.categorySetup?.let { put("categorySetup", it.name) }
            put("categories", JSONArray().apply { snapshot.categories.forEach { put(categoryJson(it)) } })
            put("transactions", JSONArray().apply { snapshot.transactions.forEach { put(transactionJson(it)) } })
            put("settings", JSONObject().apply {
                put("theme", snapshot.settings.theme)
                put("language", snapshot.settings.language)
                put("currencyStyle", snapshot.settings.currencyStyle)
                put("lastWalletId", snapshot.settings.lastWalletId)
                put("quickEnabled", snapshot.settings.quickEnabled)
                val walletIds = snapshot.wallets.mapTo(HashSet()) { it.id }
                put("quickWalletIds", JSONArray(snapshot.settings.quickWalletIds.filter { it in walletIds }))
                if (snapshot.ai != null) put("groupTransactionsByCategory", snapshot.settings.groupTransactionsByCategory)
            })
        }.toString(2)
    }

    fun decode(json: String): LedgerSnapshot {
        val root = JSONObject(json)
        val version = root.integer("version")
        require(version in LEDGER_ONLY_VERSION..VERSION) { "Unsupported backup version" }
        val ai = when (version) {
            AI_VERSION -> AiBackupCodec.decode(requireNotNull(root.optJSONObject("ai_review")))
            INSIGHTS_VERSION, VERSION -> if (root.has("ai_review")) AiBackupCodec.decode(root.getJSONObject("ai_review")) else null
            else -> null
        }
        val settings = root.getJSONObject("settings")
        val snapshot = LedgerSnapshot(
            wallets = root.getJSONArray("wallets").objects().map { row ->
                WalletEntity(
                    row.string("id"), row.string("name"), row.string("type"),
                    row.string("icon"), row.long("color"), row.long("initialBalance"),
                    row.nullableLong("creditLimit"), row.boolean("includeInTotal"),
                    row.integer("sortOrder"), row.boolean("isArchived"),
                    row.long("createdAt"), row.long("updatedAt")
                )
            },
            categories = root.getJSONArray("categories").objects().map { row ->
                CategoryEntity(
                    row.string("id"), row.string("name"), row.string("type"),
                    row.nullableString("parentId"), row.string("icon"), row.long("color"),
                    row.integer("sortOrder"), row.boolean("isArchived"),
                    row.nullableString("systemKey"), row.long("createdAt"), row.long("updatedAt")
                )
            },
            transactions = root.getJSONArray("transactions").objects().map { row ->
                TransactionEntity(
                    row.string("id"), row.string("type"), row.long("amount"),
                    row.nullableString("sourceWalletId"), row.nullableString("destinationWalletId"),
                    row.nullableString("categoryId"), row.string("note"),
                    row.long("transactionDate"), row.long("createdAt"), row.long("updatedAt"),
                    if (version >= INSIGHTS_VERSION && row.has("expense")) expenseColumns(row.getJSONObject("expense")) else null
                )
            },
            settings = AppSettings(
                settings.string("theme"), settings.string("language"),
                settings.string("currencyStyle"), settings.nullableString("lastWalletId"),
                if (ai != null) settings.boolean("groupTransactionsByCategory") else false,
                if (settings.has("quickEnabled")) settings.boolean("quickEnabled") else false,
                if (settings.has("quickWalletIds")) settings.getJSONArray("quickWalletIds").let { ids ->
                    List(ids.length()) { index ->
                        val value = ids.get(index)
                        require(value is String) { "Invalid quick transaction wallet ID" }
                        value
                    }
                } else emptyList()
            ),
            ai,
            root.nullableString("categorySetup")?.let(CategorySetup::valueOf),
            if (version >= INSIGHTS_VERSION) InsightsBackupCodec.decode(root.getJSONObject("insights")) else null,
            if (version == VERSION) root.getJSONArray("combinedOrders").objects().map {
                CombinedOrderEntity(it.string("transactionId"))
            } else emptyList(),
            if (version == VERSION) root.getJSONArray("shopeeOrderItems").objects().map { item ->
                ShopeeOrderItemEntity(
                    item.string("id"), item.string("parentId"), item.long("amount"),
                    item.string("subcategoryId"), item.string("description"), item.string("note"),
                    item.string("reference"), item.integer("position"),
                    item.optJSONObject("expense")?.let(::expenseColumns)
                )
            } else emptyList()
        )
        BackupValidator.validate(snapshot)
        return snapshot
    }

    private fun walletJson(it: WalletEntity) = JSONObject().apply {
        put("id", it.id); put("name", it.name); put("type", it.type); put("icon", it.icon)
        put("color", it.color); put("initialBalance", it.initialBalance); put("creditLimit", it.creditLimit)
        put("includeInTotal", it.includeInTotal); put("sortOrder", it.sortOrder)
        put("isArchived", it.isArchived); put("createdAt", it.createdAt); put("updatedAt", it.updatedAt)
    }

    private fun categoryJson(it: CategoryEntity) = JSONObject().apply {
        put("id", it.id); put("name", it.name); put("type", it.type); put("parentId", it.parentId)
        put("icon", it.icon); put("color", it.color); put("sortOrder", it.sortOrder)
        put("isArchived", it.isArchived); put("systemKey", it.systemKey)
        put("createdAt", it.createdAt); put("updatedAt", it.updatedAt)
    }

    private fun transactionJson(it: TransactionEntity) = JSONObject().apply {
        put("id", it.id); put("type", it.type); put("amount", it.amount)
        put("sourceWalletId", it.sourceWalletId); put("destinationWalletId", it.destinationWalletId)
        put("categoryId", it.categoryId); put("note", it.note); put("transactionDate", it.transactionDate)
        put("createdAt", it.createdAt); put("updatedAt", it.updatedAt)
        it.expense?.let { expense -> put("expense", expenseJson(expense)) }
    }

    private fun orderItemJson(item: ShopeeOrderItemEntity) = JSONObject().apply {
        put("id", item.id)
        put("parentId", item.parentId)
        put("amount", item.amount)
        put("subcategoryId", item.subcategoryId)
        put("description", item.description)
        put("note", item.note)
        put("reference", item.reference)
        put("position", item.position)
        item.expense?.let { put("expense", expenseJson(it)) }
    }

    private fun expenseJson(expense: ExpenseSnapshotColumns) = JSONObject().apply {
        put("categoryId", expense.categoryId)
        put("categoryName", expense.categoryName)
        put("groupId", expense.groupId)
        put("groupName", expense.groupName)
        put("nature", expense.nature)
        put("recurrence", expense.recurrence)
        put("intent", expense.intent)
    }

    private fun expenseColumns(row: JSONObject) = ExpenseSnapshotColumns(
        row.nullableString("categoryId"), row.nullableString("categoryName"),
        row.nullableString("groupId"), row.nullableString("groupName"),
        row.nullableString("nature"), row.nullableString("recurrence"), row.nullableString("intent")
    )

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.string(name: String): String = get(name).let {
        require(it is String) { "Invalid text: $name" }
        it
    }
    private fun JSONObject.boolean(name: String): Boolean = get(name).let {
        require(it is Boolean) { "Invalid boolean: $name" }
        it
    }
    private fun JSONObject.nullableString(name: String): String? =
        if (isNull(name)) null else string(name)
    private fun JSONObject.nullableLong(name: String): Long? =
        if (isNull(name)) null else long(name)
    private fun JSONObject.long(name: String): Long {
        val raw = get(name)
        require(raw is Number && raw.toString().matches(Regex("-?[0-9]+"))) {
            "Invalid integer: $name"
        }
        return raw.toString().toLong()
    }
    private fun JSONObject.integer(name: String): Int {
        val value = long(name)
        require(value in Int.MIN_VALUE..Int.MAX_VALUE) { "Invalid integer: $name" }
        return value.toInt()
    }
}
