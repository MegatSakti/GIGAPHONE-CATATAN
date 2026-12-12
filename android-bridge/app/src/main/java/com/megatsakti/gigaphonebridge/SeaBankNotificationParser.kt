package com.megatsakti.gigaphonebridge

import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

sealed interface NotificationParseResult {
    data class Valid(val mutation: PendingMutation) : NotificationParseResult
    data object NeedsReview : NotificationParseResult
    data object Ignored : NotificationParseResult
}

object SeaBankNotificationParser {
    private val amountPattern = Regex("(?i)\\bRp\\s*([0-9][0-9.,]*)")
    private val sensitivePattern = Regex("(?i)\\b(otp|pin|password|kata sandi|kode verifikasi)\\b")
    private val directionWords = Regex(
        "(?i)\\b(masuk|diterima|kredit|credit|incoming|keluar|terkirim|debit|debet|outgoing)\\b"
    )
    private val incomingWords = Regex("(?i)\\b(masuk|diterima|kredit|credit|incoming)\\b")
    private val outgoingWords = Regex("(?i)\\b(keluar|terkirim|debit|debet|outgoing)\\b")

    fun parse(
        packageName: String,
        title: String?,
        text: String?,
        bigText: String?,
        notificationKey: String,
        postedAtMillis: Long
    ): NotificationParseResult {
        if (packageName != BuildConfig.SEABANK_PACKAGE) return NotificationParseResult.Ignored

        val sourceParts = listOfNotNull(title, text, bigText)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val source = sourceParts.joinToString(" ")
        val amounts = amountPattern.findAll(source).toList()
        if (amounts.size != 1 || postedAtMillis <= 0L) return NotificationParseResult.NeedsReview

        val rawAmount = amounts.single().groupValues[1]
        if (Regex("[,.]\\d{2}$").containsMatchIn(rawAmount) &&
            !Regex("[,.]00$").containsMatchIn(rawAmount)
        ) {
            return NotificationParseResult.NeedsReview
        }
        val amount = rawAmount
            .replace(Regex("[,.]00$"), "")
            .replace(".", "")
            .replace(",", "")
            .toLongOrNull()
            ?.takeIf { it in 1L..MAX_SAFE_AMOUNT }
            ?: return NotificationParseResult.NeedsReview

        val hasIncoming = incomingWords.containsMatchIn(source)
        val hasOutgoing = outgoingWords.containsMatchIn(source)
        if (hasIncoming == hasOutgoing || !directionWords.containsMatchIn(source)) {
            return NotificationParseResult.NeedsReview
        }

        val direction = if (hasIncoming) "incoming" else "outgoing"
        val description = sourceParts
            .filterNot { sensitivePattern.containsMatchIn(it) }
            .joinToString(" ")
            .replace(amountPattern, " ")
            .replace(directionWords, " ")
            .replace(Regex("(?i)\\b(seabank|mutasi|transaksi|berhasil|saldo)\\b"), " ")
            .replace(Regex("\\b\\d{1,2}:\\d{2}(?::\\d{2})?\\b"), " ")
            .replace(Regex("\\b\\d{1,2}[/-]\\d{1,2}(?:[/-]\\d{2,4})?\\b"), " ")
            .replace(Regex("\\b\\d{6,}\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(120)
        val needsReview = description.isBlank()
        val transactionAt = Instant.ofEpochMilli(postedAtMillis).toString()
        val idempotencyKey = sha256(
            listOf(
                packageName,
                notificationKey,
                amount.toString(),
                direction,
                transactionAt,
                description
            ).joinToString("|")
        )
        val mutationId = UUID.nameUUIDFromBytes(idempotencyKey.toByteArray(Charsets.UTF_8)).toString()

        return NotificationParseResult.Valid(
            PendingMutation(
                mutationId = mutationId,
                accountId = "seabank",
                amount = amount,
                direction = direction,
                transactionAt = transactionAt,
                description = description.ifBlank { "Mutasi SeaBank" },
                needsReview = needsReview,
                idempotencyKey = idempotencyKey
            )
        )
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }

    private const val MAX_SAFE_AMOUNT = 9_007_199_254_740_991L
}
