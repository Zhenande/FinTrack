package com.lieumanh.fintracking

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.data.repository.BackupDocumentStore
import com.lieumanh.fintracking.data.repository.FinanceRepository
import com.lieumanh.fintracking.domain.repository.LedgerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppUiState(
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val ready: Boolean = false
)

class MainViewModel(
    private val ledger: LedgerRepository,
    private val repository: FinanceRepository,
    private val backupDocuments: BackupDocumentStore,
    private val application: Application
) : ViewModel() {

    val uiState = combine(
        ledger.wallets, ledger.categories, ledger.transactions, repository.settings
    ) { wallets, categories, transactions, settings ->
        AppUiState(wallets, categories, transactions, settings, true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages = _messages.asSharedFlow()

    fun showMessage(message: String) { _messages.tryEmit(message) }

    init {
        execute { ledger.seedCategories() }
    }

    fun saveWallet(wallet: Wallet, done: () -> Unit = {}) =
        execute(done) { ledger.saveWallet(wallet) }

    fun saveCategory(category: Category, done: () -> Unit = {}) =
        execute(done) { ledger.saveCategory(category) }

    fun saveTransaction(transaction: Transaction, done: () -> Unit = {}, failed: () -> Unit = {}) =
        execute(done, failed) { ledger.saveTransaction(transaction) }

    fun deleteTransaction(transaction: Transaction, done: () -> Unit = {}) =
        execute(done) { ledger.deleteTransaction(transaction) }

    fun moveWallet(wallet: Wallet, direction: Int) =
        execute { ledger.moveWallet(wallet, direction) }

    fun moveCategory(category: Category, direction: Int) =
        execute { ledger.moveCategory(category, direction) }

    fun updateSettings(settings: AppSettings) =
        execute { repository.updateSettings(settings) }

    fun setTransactionGrouping(byCategory: Boolean) =
        execute { repository.setTransactionGrouping(byCategory) }

    fun selectWallet(id: String?) =
        updateSettings(uiState.value.settings.copy(lastWalletId = id))

    fun export(uri: Uri, done: () -> Unit = {}) = execute(done) {
        backupDocuments.write(uri, repository.snapshot())
    }

    fun restore(uri: Uri, done: () -> Unit = {}) = execute(done) {
        repository.restore(backupDocuments.read(uri))
    }

    private fun errorMessage(error: Exception): String {
        val language = uiState.value.settings.language
        val vietnamese = language == "VI" || (language == "SYSTEM" &&
            application.resources.configuration.locales[0].language == "vi")
        if (!vietnamese) return error.message ?: "Operation failed"
        return when (error.message) {
            "Amount must be positive" -> "Số tiền phải lớn hơn 0"
            "Restore the archived wallet before using it in a new transaction" ->
                "Hãy khôi phục ví đã lưu trữ trước khi dùng cho giao dịch mới"
            "Restore the archived category before using it in a new transaction" ->
                "Hãy khôi phục danh mục đã lưu trữ trước khi dùng cho giao dịch mới"
            "Unsupported backup version" -> "Phiên bản sao lưu không được hỗ trợ"
            else -> when (error) {
                is org.json.JSONException -> "Tệp sao lưu không hợp lệ hoặc bị hỏng"
                is ArithmeticException -> "Số tiền vượt quá giới hạn cho phép"
                is IllegalArgumentException -> "Dữ liệu không hợp lệ: ${error.message ?: "vui lòng kiểm tra lại"}"
                else -> "Không thể hoàn tất thao tác: ${error.message ?: "vui lòng thử lại"}"
            }
        }
    }

    private fun execute(done: () -> Unit = {}, failed: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                done()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _messages.emit(errorMessage(error))
                failed()
            }
        }
    }
}
