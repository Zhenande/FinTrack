package com.lieumanh.fintracking

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.data.repository.BackupCodec
import com.lieumanh.fintracking.data.repository.FinanceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppUiState(
    val wallets: List<WalletEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val ready: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = FinanceRepository(
        AppDatabase.get(application), AppPreferences(application)
    )

    val uiState = combine(
        repository.wallets, repository.categories, repository.transactions, repository.settings
    ) { wallets, categories, transactions, settings ->
        AppUiState(wallets, categories, transactions, settings, true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())

    val messages = MutableSharedFlow<String>(extraBufferCapacity = 1)

    init {
        execute { repository.seedCategories() }
    }

    fun saveWallet(wallet: WalletEntity, done: () -> Unit = {}) =
        execute(done) { repository.saveWallet(wallet) }

    fun saveCategory(category: CategoryEntity, done: () -> Unit = {}) =
        execute(done) { repository.saveCategory(category) }

    fun saveTransaction(transaction: TransactionEntity, done: () -> Unit = {}, failed: () -> Unit = {}) =
        execute(done, failed) { repository.saveTransaction(transaction) }

    fun deleteTransaction(transaction: TransactionEntity, done: () -> Unit = {}) =
        execute(done) { repository.deleteTransaction(transaction) }

    fun moveWallet(wallet: WalletEntity, direction: Int) =
        execute { repository.moveWallet(wallet, direction) }

    fun moveCategory(category: CategoryEntity, direction: Int) =
        execute { repository.moveCategory(category, direction) }

    fun updateSettings(settings: AppSettings) =
        execute { repository.updateSettings(settings) }

    fun selectWallet(id: String?) =
        updateSettings(uiState.value.settings.copy(lastWalletId = id))

    fun export(uri: Uri, done: () -> Unit = {}) = execute(done) {
        val snapshot = repository.snapshot()
        val json = withContext(Dispatchers.Default) { BackupCodec.encode(snapshot) }
        withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openOutputStream(uri)?.bufferedWriter()
                ?.use { it.write(json) } ?: error("Cannot write backup")
        }
    }

    fun restore(uri: Uri, done: () -> Unit = {}) = execute(done) {
        val json = withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()
                ?.use { it.readText() } ?: error("Cannot open backup")
        }
        val snapshot = withContext(Dispatchers.Default) { BackupCodec.decode(json) }
        repository.restore(snapshot)
    }

    private fun errorMessage(error: Exception): String {
        val language = uiState.value.settings.language
        val vietnamese = language == "VI" || (language == "SYSTEM" &&
            getApplication<Application>().resources.configuration.locales[0].language == "vi")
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
            } catch (error: Exception) {
                messages.emit(errorMessage(error))
                failed()
            }
        }
    }
}
