package com.megatsakti.gigaphonebridge

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pending_mutations",
    indices = [Index(value = ["idempotencyKey"], unique = true)]
)
data class PendingMutation(
    @PrimaryKey val mutationId: String,
    val accountId: String,
    val amount: Long,
    val direction: String,
    val transactionAt: String,
    val description: String,
    val needsReview: Boolean,
    val status: String = "pending_input",
    val idempotencyKey: String
)
