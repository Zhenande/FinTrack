package com.lieumanh.fintracking

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.FinanceRepository
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickNotificationLifecycleTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun rendersThreeWalletRowsAndTracksWalletAndPreferenceChanges() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertEquals("com.lieumanh.fintracking.instrumented", context.packageName)
        assumeTrue(Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED)
        val manager = context.getSystemService(NotificationManager::class.java)
        assumeTrue(manager.areNotificationsEnabled())
        val preferences = AppPreferences(context)
        val repository = FinanceRepository(AppDatabase.get(context), preferences)
        val snapshot = runBlocking { repository.snapshot() }
        val cash = testWallet("QA Cash", "CASH", "wallet")
        val bank = testWallet("QA Bank", "BANK", "bank")
        val card = testWallet("QA Card", "CREDIT", "credit")
        val spare = testWallet("QA Spare", "EWALLET", "wallet")
        val wallets = listOf(cash, bank, card, spare)
        val capture = InstrumentationRegistry.getArguments().getString("captureQuickShade") == "true"

        fun shortcutNotification(): StatusBarNotification? = manager.activeNotifications
            .singleOrNull { it.notification.extras.getCharSequence(Notification.EXTRA_TITLE) == "Quick Transaction" }

        fun visibleNames(): List<String> {
            var names = emptyList<String>()
            instrumentation.runOnMainSync {
                val remote = shortcutNotification()?.notification?.bigContentView ?: return@runOnMainSync
                val rows = remote.apply(context, FrameLayout(context))
                    .findViewById<LinearLayout>(R.id.quick_notification_rows) ?: return@runOnMainSync
                names = List(rows.childCount) { index ->
                    rows.getChildAt(index).findViewById<TextView>(R.id.quick_wallet_name).text.toString()
                }
            }
            return names
        }

        try {
            runBlocking {
                wallets.forEach { repository.saveWallet(it) }
                if (capture) {
                    listOf("QA Groceries", "QA Dining", "QA Travel").forEach { name ->
                        repository.saveCategory(CategoryEntity(UUID.randomUUID().toString(), name,
                            LedgerType.EXPENSE, null, "cart", 0xFF219653, 0, false, null, 1, 1))
                    }
                }
                preferences.update(
                    snapshot.settings.copy(language = "EN", quickEnabled = true,
                        quickWalletIds = wallets.map(WalletEntity::id)),
                    restoreQuick = true
                )
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                awaitCondition("initial wallet rows") { visibleNames() == listOf(cash.name, bank.name, card.name) }
                if (capture) {
                    captureShade()
                    captureAppScreens()
                }
                runBlocking { repository.saveWallet(bank.copy(name = "QA Renamed")) }
                awaitCondition("renamed wallet") { visibleNames() == listOf(cash.name, "QA Renamed", card.name) }

                runBlocking { repository.saveWallet(cash.copy(isArchived = true)) }
                awaitCondition("archived wallet filtered") {
                    visibleNames() == listOf("QA Renamed", card.name, spare.name)
                }
                runBlocking { preferences.setQuickEnabled(false) }
                awaitCondition("global disable") { shortcutNotification() == null }
                assertEquals(wallets.map(WalletEntity::id), runBlocking { repository.settings.first().quickWalletIds })
                runBlocking { preferences.setQuickEnabled(true) }
                awaitCondition("global re-enable") { shortcutNotification() != null }
                runBlocking { wallets.forEach { preferences.setQuickWallet(it.id, false) } }
                awaitCondition("no eligible shortcuts") { shortcutNotification() == null }
            }
        } finally {
            runBlocking { repository.restore(snapshot) }
        }
    }

    private fun command(input: String) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(input)).use { it.readBytes() }
    }

    private fun captureAppScreens() {
        compose.onNodeWithText("More").performClick()
        compose.onNodeWithText("Quick Transaction").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("QA Bank").fetchSemanticsNodes().isNotEmpty()
        }
        command("screencap -p /sdcard/fintrack-quick-settings.png")
        command("input keyevent 4")
        compose.onNodeWithText("Categories").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("QA Groceries").fetchSemanticsNodes().isNotEmpty()
        }
        command("screencap -p /sdcard/fintrack-category-management.png")
    }

    private fun captureShade() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun descendants(): List<AccessibilityNodeInfo> {
            val root = automation.rootInActiveWindow ?: return emptyList()
            val found = mutableListOf(root)
            var index = 0
            while (index < found.size) {
                val node = found[index++]
                for (child in 0 until node.childCount) node.getChild(child)?.let(found::add)
            }
            return found
        }
        command("cmd statusbar expand-notifications")
        try {
            awaitCondition("notification shade") {
                descendants().any { it.text?.toString() == "Quick Transaction" }
            }
            val nodes = descendants()
            if (nodes.none { it.contentDescription?.toString() == "Add transaction for QA Cash" }) {
                nodes.firstOrNull {
                    it.contentDescription?.toString() == "Expand" ||
                        it.viewIdResourceName?.endsWith(":id/expand_button") == true
                }?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            awaitCondition("expanded notification actions") {
                val labels = descendants().mapNotNull { it.contentDescription?.toString() }
                listOf("QA Cash", "QA Bank", "QA Card").all { "Add transaction for $it" in labels }
            }
            awaitCondition("notification footer actions") {
                val labels = descendants().filter { it.isClickable }.map { it.text?.toString() }
                "More wallets" in labels && "Manage" in labels
            }
            command("screencap -p /sdcard/fintrack-quick-shade.png")
            val manage = descendants().first { it.text?.toString() == "Manage" && it.isClickable }
            assertTrue(manage.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        } finally {
            command("cmd statusbar collapse")
        }
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Enable Quick Transaction notification").fetchSemanticsNodes().isNotEmpty()
        }
        command("input keyevent 4")
    }

    private fun awaitCondition(description: String, check: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (check()) return
            SystemClock.sleep(100)
        }
        assertTrue("Timed out waiting for $description", check())
    }

    private fun testWallet(name: String, type: String, icon: String) = WalletEntity(
        UUID.randomUUID().toString(), name, type, icon, 0xFF219653,
        0, null, true, 0, false, 1, 1
    )
}
