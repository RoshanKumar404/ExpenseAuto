package com.example.expenseauto.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.expenseauto.core.model.PaymentMode
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["from_pending_id"], unique = true),
        Index(value = ["occurred_at"]),
        Index(value = ["category_id", "occurred_at"]),
        Index(value = ["account_id"]),
        Index(value = ["deleted_at"])
    ]
)
data class TransactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "amount_paise")
    val amountPaise: Long,

    @ColumnInfo(name = "type")
    val type: TransactionType,

    @ColumnInfo(name = "category_id")
    val categoryId: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "merchant")
    val merchant: String?,

    @ColumnInfo(name = "occurred_at")
    val occurredAt: Long,

    @ColumnInfo(name = "zone_id")
    val zoneId: String,

    @ColumnInfo(name = "account_id")
    val accountId: String,

    @ColumnInfo(name = "source")
    val source: TransactionSource,

    @ColumnInfo(name = "from_pending_id")
    val fromPendingId: String?,

    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null,

    @ColumnInfo(name = "payment_mode")
    val paymentMode: PaymentMode = PaymentMode.OTHER,

    @ColumnInfo(name = "reported_balance_paise")
    val reportedBalancePaise: Long? = null
)
