package com.example.expenseauto.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.expenseauto.core.model.ReminderState

@Entity(tableName = "reminder_state")
data class ReminderStateEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = 1,

    @ColumnInfo(name = "state")
    val state: ReminderState,

    @ColumnInfo(name = "last_notified_at")
    val lastNotifiedAt: Long?,

    @ColumnInfo(name = "cooldown_until")
    val cooldownUntil: Long?
)
