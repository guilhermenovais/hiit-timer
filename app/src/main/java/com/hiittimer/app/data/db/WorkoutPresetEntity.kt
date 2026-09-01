package com.hiittimer.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "presets",
    indices = [Index(value = ["name"], unique = true)],
)
data class WorkoutPresetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    val sets: Int,
    val prepSeconds: Int,
    val workSeconds: Int,
    val restSeconds: Int,
    val createdAt: Long,
)
