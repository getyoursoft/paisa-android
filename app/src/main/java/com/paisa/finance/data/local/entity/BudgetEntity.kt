package com.paisa.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.paisa.finance.domain.model.BudgetPeriod
import com.paisa.finance.domain.model.SyncState

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["ownerUid", "monthKey"]), Index(value = ["categoryId"])]
)
data class BudgetEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val name: String,
    val categoryId: String? = null, // null = overall monthly budget
    val limitPaise: Long,
    val period: BudgetPeriod = BudgetPeriod.MONTHLY,
    val monthKey: String? = null, // e.g. "2026-12"
    val startDateMillis: Long,
    val endDateMillis: Long,
    val notifyAt50: Boolean = true,
    val notifyAt75: Boolean = true,
    val notifyAt90: Boolean = true,
    val notifyAt100: Boolean = true,
    val familyId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "budget_alert_logs",
    indices = [Index(value = ["budgetId", "thresholdPercent", "periodKey"], unique = true)]
)
data class BudgetAlertLogEntity(
    @PrimaryKey val id: String,
    val budgetId: String,
    val thresholdPercent: Int,
    val periodKey: String,
    val firedAt: Long = System.currentTimeMillis()
)
