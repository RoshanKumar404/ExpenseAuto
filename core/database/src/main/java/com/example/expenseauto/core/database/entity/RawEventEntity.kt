package com.example.expenseauto.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.expenseauto.core.model.RawEventStatus

@Entity(
    tableName = "raw_events",
    indices = [
        Index(value = ["content_hash"]),
        Index(value = ["status"]),
        Index(value = ["post_time"])
    ]
)
data class RawEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "package_name")
    val packageName: String,

    @ColumnInfo(name = "post_time")
    val postTime: Long,

    @ColumnInfo(name = "text_encrypted")
    val textEncrypted: String,

    @ColumnInfo(name = "content_hash")
    val contentHash: String,

    @ColumnInfo(name = "status")
    val status: RawEventStatus = RawEventStatus.NEW,

    @ColumnInfo(name = "attempts")
    val attempts: Int = 0
)
