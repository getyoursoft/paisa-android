package com.paisa.finance.data.local

import androidx.room.TypeConverter
import com.paisa.finance.domain.model.AccountType
import com.paisa.finance.domain.model.BudgetPeriod
import com.paisa.finance.domain.model.CategoryKind
import com.paisa.finance.domain.model.DebtDirection
import com.paisa.finance.domain.model.FamilyRole
import com.paisa.finance.domain.model.RecurrenceFrequency
import com.paisa.finance.domain.model.SyncState
import com.paisa.finance.domain.model.TransactionType

class PaisaTypeConverters {
    @TypeConverter fun fromTransactionType(v: TransactionType): String = v.name
    @TypeConverter fun toTransactionType(v: String): TransactionType = TransactionType.valueOf(v)

    @TypeConverter fun fromCategoryKind(v: CategoryKind): String = v.name
    @TypeConverter fun toCategoryKind(v: String): CategoryKind = CategoryKind.valueOf(v)

    @TypeConverter fun fromAccountType(v: AccountType): String = v.name
    @TypeConverter fun toAccountType(v: String): AccountType = AccountType.valueOf(v)

    @TypeConverter fun fromBudgetPeriod(v: BudgetPeriod): String = v.name
    @TypeConverter fun toBudgetPeriod(v: String): BudgetPeriod = BudgetPeriod.valueOf(v)

    @TypeConverter fun fromRecurrenceFrequency(v: RecurrenceFrequency): String = v.name
    @TypeConverter fun toRecurrenceFrequency(v: String): RecurrenceFrequency = RecurrenceFrequency.valueOf(v)

    @TypeConverter fun fromDebtDirection(v: DebtDirection): String = v.name
    @TypeConverter fun toDebtDirection(v: String): DebtDirection = DebtDirection.valueOf(v)

    @TypeConverter fun fromFamilyRole(v: FamilyRole): String = v.name
    @TypeConverter fun toFamilyRole(v: String): FamilyRole = FamilyRole.valueOf(v)

    @TypeConverter fun fromSyncState(v: SyncState): String = v.name
    @TypeConverter fun toSyncState(v: String): SyncState = SyncState.valueOf(v)
}
