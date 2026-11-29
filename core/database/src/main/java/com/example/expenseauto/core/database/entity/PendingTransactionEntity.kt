package com.example.expenseauto.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.PaymentMode
import com.example.expenseauto.core.model.PendingStatus
import com.example.expenseauto.core.model.TransactionType

@Entity(
    tableName = "pending_transactions",
    indices = [
        Index(value = ["fingerprint"], unique = true),
        Index(value = ["ref_id"]),
        Index(value = ["status"]),
        Index(value = ["occurred_at"])
    ]
)
data class PendingTransactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "fingerprint")
    val fingerprint: String,

    @ColumnInfo(name = "ref_id")
    val refId: String?,

    @ColumnInfo(name = "amount_paise")
    val amountPaise: Long,

    @ColumnInfo(name = "direction")
    val direction: TransactionType,

    @ColumnInfo(name = "event_type")
    val eventType: EventType,

    @ColumnInfo(name = "merchant")
    val merchant: String?,

    @ColumnInfo(name = "account_hint")
    val accountHint: String?,

    @ColumnInfo(name = "occurred_at")
    val occurredAt: Long,

    @ColumnInfo(name = "category_id")
    val categoryId: String?,

    @ColumnInfo(name = "confidence")
    val confidence: Float,

    @ColumnInfo(name = "needs_review")
    val needsReview: Boolean,

    @ColumnInfo(name = "status")
    val status: PendingStatus = PendingStatus.PENDING,

    @ColumnInfo(name = "account_id")
    val accountId: String = AccountIds.PRIMARY_BANK,

    @ColumnInfo(name = "payment_mode")
    val paymentMode: PaymentMode = PaymentMode.OTHER,

    @ColumnInfo(name = "reported_balance_paise")
    val reportedBalancePaise: Long? = null,

    @ColumnInfo(name = "evidence_json")
    val evidenceJson: String
)
