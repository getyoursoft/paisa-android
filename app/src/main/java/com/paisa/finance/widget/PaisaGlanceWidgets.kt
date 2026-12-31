package com.paisa.finance.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.paisa.finance.MainActivity
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.core.security.KeystoreCrypto
import com.paisa.finance.data.local.PaisaDatabase
import com.paisa.finance.domain.model.TransactionType
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.YearMonth

data class WidgetSnapshot(
    val currencyCode: String,
    val hideValues: Boolean,
    val totalBalancePaise: Long,
    val monthlyExpensePaise: Long,
    val todayExpensePaise: Long,
    val budgetLimitPaise: Long,
    val budgetSpentPaise: Long
)

private suspend fun loadWidgetSnapshot(context: Context): WidgetSnapshot = withContext(Dispatchers.IO) {
    val prefsStore = UserPreferencesStore(context.applicationContext, KeystoreCrypto())
    val prefs = prefsStore.current()
    val uid = prefs.offlineLocalUid ?: runCatching {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
    }.getOrNull()

    if (uid == null) {
        return@withContext WidgetSnapshot(prefs.currencyCode, prefs.hideWidgetBalances, 0L, 0L, 0L, 0L, 0L)
    }

    val db = Room.databaseBuilder(context.applicationContext, PaisaDatabase::class.java, PaisaDatabase.DB_NAME)
        .addMigrations(PaisaDatabase.MIGRATION_1_2)
        .build()
    try {
        val balance = db.accountDao().getAccounts(uid).filter { !it.isArchived }.sumOf { it.currentBalancePaise }
        val (mStart, mEnd) = DateUtils.monthBounds(YearMonth.now())
        val (tStart, tEnd) = DateUtils.todayBounds()
        val monthTxs = db.transactionDao().getInRange(uid, mStart, mEnd)
        val monthExp = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val todayExp = monthTxs.filter { it.type == TransactionType.EXPENSE && it.dateMillis in tStart..tEnd }
            .sumOf { it.amountPaise }
        val overallBudget = db.budgetDao().getAllActive(uid).firstOrNull { it.categoryId == null }
        val budgetLimit = overallBudget?.limitPaise ?: 0L
        val budgetSpent = if (overallBudget != null) {
            monthTxs.filter { it.type == TransactionType.EXPENSE && it.dateMillis in overallBudget.startDateMillis..overallBudget.endDateMillis }
                .sumOf { it.amountPaise }
        } else 0L

        WidgetSnapshot(
            currencyCode = prefs.currencyCode,
            hideValues = prefs.hideWidgetBalances || prefs.hideBalances,
            totalBalancePaise = balance,
            monthlyExpensePaise = monthExp,
            todayExpensePaise = todayExp,
            budgetLimitPaise = budgetLimit,
            budgetSpentPaise = budgetSpent
        )
    } finally {
        db.close()
    }
}

private fun deepLinkIntent(context: Context, route: String): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = Uri.parse("paisa://app/$route")
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

private val WidgetBg = Color(0xFF0C1512)
private val WidgetEmerald = Color(0xFF22C58B)
private val WidgetCoral = Color(0xFFEF6B6B)
private val WidgetTextPrimary = Color(0xFFF1F7F4)
private val WidgetTextMuted = Color(0xFF9FB2A9)

@Composable
private fun WidgetShell(
    title: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    intent: Intent
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetBg)
            .clickable(actionStartActivity(intent))
            .padding(14.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(text = title, style = TextStyle(color = ColorProvider(WidgetTextMuted), fontSize = 11.sp))
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(text = value, style = TextStyle(color = ColorProvider(valueColor), fontSize = 20.sp, fontWeight = FontWeight.Bold))
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(text = subtitle, style = TextStyle(color = ColorProvider(WidgetTextMuted), fontSize = 10.sp))
    }
}

class CurrentBalanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context)
        provideContent {
            WidgetShell(
                title = "PAISA • TOTAL BALANCE",
                value = CurrencyFormatter.format(snap.totalBalancePaise, snap.currencyCode, showDecimals = false, masked = snap.hideValues),
                subtitle = "Tap to open dashboard",
                valueColor = WidgetEmerald,
                intent = deepLinkIntent(context, "home")
            )
        }
    }
}

class MonthlyExpenseWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context)
        provideContent {
            WidgetShell(
                title = "PAISA • THIS MONTH",
                value = CurrencyFormatter.format(snap.monthlyExpensePaise, snap.currencyCode, showDecimals = false, masked = snap.hideValues),
                subtitle = DateUtils.formatShortMonthYear(YearMonth.now()),
                valueColor = WidgetCoral,
                intent = deepLinkIntent(context, "reports")
            )
        }
    }
}

class TodaySpendingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context)
        provideContent {
            WidgetShell(
                title = "PAISA • SPENT TODAY",
                value = CurrencyFormatter.format(snap.todayExpensePaise, snap.currencyCode, showDecimals = false, masked = snap.hideValues),
                subtitle = "Tap to view activity",
                valueColor = WidgetTextPrimary,
                intent = deepLinkIntent(context, "activity")
            )
        }
    }
}

class QuickAddWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF0F5A3E))
                    .clickable(actionStartActivity(deepLinkIntent(context, "add_transaction")))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally
            ) {
                Text(
                    text = "+ Add Expense",
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

class BudgetProgressWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context)
        val pct = if (snap.budgetLimitPaise > 0L) {
            ((snap.budgetSpentPaise.toFloat() / snap.budgetLimitPaise.toFloat())).coerceIn(0f, 1f)
        } else 0f
        val remaining = (snap.budgetLimitPaise - snap.budgetSpentPaise).coerceAtLeast(0L)
        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(WidgetBg)
                    .clickable(actionStartActivity(deepLinkIntent(context, "budgets")))
                    .padding(14.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text("PAISA • MONTHLY BUDGET", style = TextStyle(color = ColorProvider(WidgetTextMuted), fontSize = 11.sp))
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = if (snap.budgetLimitPaise > 0L) {
                        "${CurrencyFormatter.format(remaining, snap.currencyCode, showDecimals = false, masked = snap.hideValues)} left"
                    } else "Set a budget",
                    style = TextStyle(color = ColorProvider(WidgetTextPrimary), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                LinearProgressIndicator(
                    progress = pct,
                    modifier = GlanceModifier.fillMaxWidth().height(8.dp),
                    color = ColorProvider(if (pct >= 0.9f) WidgetCoral else WidgetEmerald),
                    backgroundColor = ColorProvider(Color(0xFF1F3029))
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = if (snap.budgetLimitPaise > 0L) "${(pct * 100).toInt()}% used" else "Tap to configure",
                    style = TextStyle(color = ColorProvider(WidgetTextMuted), fontSize = 10.sp)
                )
            }
        }
    }
}

class CurrentBalanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CurrentBalanceWidget()
}

class MonthlyExpenseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonthlyExpenseWidget()
}

class QuickAddWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickAddWidget()
}

class BudgetProgressWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BudgetProgressWidget()
}

class TodaySpendingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodaySpendingWidget()
}

object PaisaWidgetUpdater {
    suspend fun refreshAll(context: Context) {
        runCatching { CurrentBalanceWidget().updateAll(context) }
        runCatching { MonthlyExpenseWidget().updateAll(context) }
        runCatching { TodaySpendingWidget().updateAll(context) }
        runCatching { BudgetProgressWidget().updateAll(context) }
        runCatching { QuickAddWidget().updateAll(context) }
    }
}
