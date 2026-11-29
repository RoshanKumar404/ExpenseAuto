package com.example.expenseauto.core.database

import androidx.room.TypeConverter
import com.example.expenseauto.core.model.AccountType
import com.example.expenseauto.core.model.CategoryKind
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.LinkKind
import com.example.expenseauto.core.model.PaymentMode
import com.example.expenseauto.core.model.PendingStatus
import com.example.expenseauto.core.model.RawEventStatus
import com.example.expenseauto.core.model.ReminderState
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType

class Converters {
    @TypeConverter
    fun fromTransactionType(value: TransactionType?): String? = value?.name

    @TypeConverter
    fun toTransactionType(value: String?): TransactionType? =
        value?.let { runCatching { TransactionType.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromTransactionSource(value: TransactionSource?): String? = value?.name

    @TypeConverter
    fun toTransactionSource(value: String?): TransactionSource? =
        value?.let { runCatching { TransactionSource.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromPendingStatus(value: PendingStatus?): String? = value?.name

    @TypeConverter
    fun toPendingStatus(value: String?): PendingStatus? =
        value?.let { runCatching { PendingStatus.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromEventType(value: EventType?): String? = value?.name

    @TypeConverter
    fun toEventType(value: String?): EventType? =
        value?.let { runCatching { EventType.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromRawEventStatus(value: RawEventStatus?): String? = value?.name

    @TypeConverter
    fun toRawEventStatus(value: String?): RawEventStatus? =
        value?.let { runCatching { RawEventStatus.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromLinkKind(value: LinkKind?): String? = value?.name

    @TypeConverter
    fun toLinkKind(value: String?): LinkKind? =
        value?.let { runCatching { LinkKind.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromCategoryKind(value: CategoryKind?): String? = value?.name

    @TypeConverter
    fun toCategoryKind(value: String?): CategoryKind? =
        value?.let { runCatching { CategoryKind.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromAccountType(value: AccountType?): String? = value?.name

    @TypeConverter
    fun toAccountType(value: String?): AccountType? =
        value?.let { runCatching { AccountType.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromReminderState(value: ReminderState?): String? = value?.name

    @TypeConverter
    fun toReminderState(value: String?): ReminderState? =
        value?.let { runCatching { ReminderState.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromPaymentMode(value: PaymentMode?): String? = value?.name

    @TypeConverter
    fun toPaymentMode(value: String?): PaymentMode? =
        value?.let { runCatching { PaymentMode.valueOf(it) }.getOrNull() }
}
