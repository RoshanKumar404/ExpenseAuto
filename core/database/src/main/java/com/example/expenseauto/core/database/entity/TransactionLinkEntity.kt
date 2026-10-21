package com.example.expenseauto.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.expenseauto.core.model.LinkKind

@Entity(
    tableName = "transaction_links",
    indices = [
        Index(value = ["original_id"]),
        Index(value = ["related_id"])
    ]
)
data class TransactionLinkEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "original_id")
    val originalId: String,

    @ColumnInfo(name = "related_id")
    val relatedId: String,

    @ColumnInfo(name = "kind")
    val kind: LinkKind,

    @ColumnInfo(name = "amount_paise")
    val amountPaise: Long
)
