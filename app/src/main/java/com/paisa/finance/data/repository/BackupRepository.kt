package com.paisa.finance.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.export.BackupCodec
import com.paisa.finance.core.export.PaisaBackupPayload
import com.paisa.finance.core.export.ReportExporter
import com.paisa.finance.data.local.PaisaDatabase
import com.paisa.finance.data.local.dao.AccountDao
import com.paisa.finance.data.local.dao.BudgetDao
import com.paisa.finance.data.local.dao.CategoryDao
import com.paisa.finance.data.local.dao.DebtDao
import com.paisa.finance.data.local.dao.RecurringDao
import com.paisa.finance.data.local.dao.ReminderDao
import com.paisa.finance.data.local.dao.SavingsGoalDao
import com.paisa.finance.data.local.dao.TransactionDao
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: PaisaDatabase,
    private val backupCodec: BackupCodec,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val budgetDao: BudgetDao,
    private val recurringDao: RecurringDao,
    private val savingsGoalDao: SavingsGoalDao,
    private val reminderDao: ReminderDao,
    private val debtDao: DebtDao,
    private val ledgerRepository: LedgerRepository
) {
    suspend fun createJsonBackupFile(uid: String, passphrase: String? = null): AppResult<File> =
        runCatching {
            val payload = buildPayload(uid)
            val encoded = backupCodec.encode(payload, passphrase)
            val dir = File(context.filesDir, "backups").apply { mkdirs() }
            val suffix = if (!passphrase.isNullOrBlank()) "enc.paisa" else "json"
            val file = File(dir, "paisa_backup_${System.currentTimeMillis()}.$suffix")
            file.writeText(encoded, Charsets.UTF_8)
            file
        }.fold(
            onSuccess = { AppResult.Success(it) },
            onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to create backup.", it) }
        )

    suspend fun restoreFromBackupContent(uid: String, rawContent: String, passphrase: String? = null): AppResult<Int> =
        runCatching {
            val payload = backupCodec.decode(rawContent, passphrase)
            var restoredCount = 0
            db.withTransaction {
                with(backupCodec) {
                    accountDao.upsertAll(payload.accounts.map { it.toEntity(uid) })
                    categoryDao.upsertAll(payload.categories.map { it.toEntity(uid) })
                    transactionDao.upsertAll(payload.transactions.map { it.toEntity(uid) })
                    budgetDao.upsertAll(payload.budgets.map { it.toEntity(uid) })
                    recurringDao.upsertAll(payload.recurring.map { it.toEntity(uid) })
                    savingsGoalDao.upsertGoals(payload.savingsGoals.map { it.toEntity(uid) })
                    payload.goalContributions.forEach { savingsGoalDao.upsertContribution(it.toEntity()) }
                    reminderDao.upsertAll(payload.reminders.map { it.toEntity(uid) })
                    debtDao.upsertDebts(payload.debts.map { it.toEntity(uid) })
                    payload.debtPayments.forEach { debtDao.upsertPayment(it.toEntity()) }
                }
                restoredCount = payload.transactions.size
            }
            ledgerRepository.recalculateAllAccountBalances(uid)
            restoredCount
        }.fold(
            onSuccess = { AppResult.Success(it) },
            onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to restore backup.", it) }
        )

    suspend fun exportCsv(uid: String, currencyCode: String): AppResult<File> =
        runCatching {
            val txs = transactionDao.getAllActive(uid)
            val accs = accountDao.getAccounts(uid).associateBy { it.id }
            val cats = categoryDao.getAll(uid).associateBy { it.id }
            ReportExporter.exportTransactionsCsv(context, txs, accs, cats, currencyCode)
        }.fold(
            onSuccess = { AppResult.Success(it) },
            onFailure = { AppResult.Error(it.localizedMessage ?: "CSV export failed.", it) }
        )

    suspend fun exportPdf(
        uid: String,
        periodLabel: String,
        currencyCode: String,
        startMillis: Long,
        endMillis: Long
    ): AppResult<File> = runCatching {
        val txs = transactionDao.getInRange(uid, startMillis, endMillis)
        val accs = accountDao.getAccounts(uid).associateBy { it.id }
        val cats = categoryDao.getAll(uid).associateBy { it.id }
        val inc = txs.filter { it.type == com.paisa.finance.domain.model.TransactionType.INCOME }.sumOf { it.amountPaise }
        val exp = txs.filter { it.type == com.paisa.finance.domain.model.TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val catTotals = txs
            .filter { it.type == com.paisa.finance.domain.model.TransactionType.EXPENSE }
            .groupBy { cats[it.categoryId]?.name ?: "Other" }
            .map { (name, list) -> name to list.sumOf { it.amountPaise } }
            .sortedByDescending { it.second }
        ReportExporter.exportFinancialPdf(
            context = context,
            title = "Financial Report",
            periodLabel = periodLabel,
            totalIncomePaise = inc,
            totalExpensePaise = exp,
            categoryTotals = catTotals,
            transactions = txs,
            accountsById = accs,
            categoriesById = cats,
            currencyCode = currencyCode
        )
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "PDF export failed.", it) }
    )

    private suspend fun buildPayload(uid: String): PaisaBackupPayload = with(backupCodec) {
        val goals = savingsGoalDao.getGoals(uid)
        val goalContribs = goals.flatMap { savingsGoalDao.getContributions(it.id) }
        val debts = debtDao.getAllActive(uid)
        val debtPayments = debts.flatMap { debtDao.getPayments(it.id) }
        PaisaBackupPayload(
            exportedAt = System.currentTimeMillis(),
            ownerUid = uid,
            accounts = accountDao.getAccounts(uid).map { it.toDto() },
            categories = categoryDao.getAll(uid).map { it.toDto() },
            transactions = transactionDao.getAllActive(uid).map { it.toDto() },
            budgets = budgetDao.getAllActive(uid).map { it.toDto() },
            recurring = recurringDao.getAllActive(uid).map { it.toDto() },
            savingsGoals = goals.map { it.toDto() },
            goalContributions = goalContribs.map { it.toDto() },
            reminders = reminderDao.getAllActive(uid).map { it.toDto() },
            debts = debts.map { it.toDto() },
            debtPayments = debtPayments.map { it.toDto() }
        )
    }
}
