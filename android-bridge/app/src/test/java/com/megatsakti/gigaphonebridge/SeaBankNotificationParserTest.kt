package com.megatsakti.gigaphonebridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeaBankNotificationParserTest {
    @Test
    fun parsesIncomingAmountAndDoesNotPersistNotificationText() {
        val result = SeaBankNotificationParser.parse(
            packageName = BuildConfig.SEABANK_PACKAGE,
            title = "Dana masuk",
            text = "Rp400.000 dari TOKO CONTOH",
            bigText = null,
            notificationKey = "notification-key",
            postedAtMillis = 1_767_000_000_000
        )

        assertTrue(result is NotificationParseResult.Valid)
        val mutation = (result as NotificationParseResult.Valid).mutation
        assertEquals(400_000L, mutation.amount)
        assertEquals("incoming", mutation.direction)
        assertTrue(mutation.description.contains("TOKO CONTOH"))
        assertTrue(!mutation.description.contains("Rp400.000"))
    }

    @Test
    fun rejectsNotificationsFromOtherPackages() {
        val result = SeaBankNotificationParser.parse(
            packageName = "com.example.other",
            title = "Dana masuk Rp20.000",
            text = null,
            bigText = null,
            notificationKey = "other",
            postedAtMillis = 1_767_000_000_000
        )

        assertEquals(NotificationParseResult.Ignored, result)
    }

    @Test
    fun parsesOutgoingMutation() {
        val result = SeaBankNotificationParser.parse(
            packageName = BuildConfig.SEABANK_PACKAGE,
            title = "Transaksi keluar",
            text = "Rp75.000 ke TOKO CONTOH",
            bigText = null,
            notificationKey = "outgoing-notification",
            postedAtMillis = 1_767_000_000_000
        )

        assertTrue(result is NotificationParseResult.Valid)
        val mutation = (result as NotificationParseResult.Valid).mutation
        assertEquals(75_000L, mutation.amount)
        assertEquals("outgoing", mutation.direction)
    }

    @Test
    fun acceptsZeroDecimalRupiahFormatting() {
        val result = SeaBankNotificationParser.parse(
            packageName = BuildConfig.SEABANK_PACKAGE,
            title = "Dana masuk",
            text = "Rp400.000,00 dari TOKO CONTOH",
            bigText = null,
            notificationKey = "decimal-format",
            postedAtMillis = 1_767_000_000_000
        )

        assertTrue(result is NotificationParseResult.Valid)
        assertEquals(400_000L, (result as NotificationParseResult.Valid).mutation.amount)
    }

    @Test
    fun flagsAmbiguousDirectionForReviewWithoutCreatingMutation() {
        val result = SeaBankNotificationParser.parse(
            packageName = BuildConfig.SEABANK_PACKAGE,
            title = "Transaksi berhasil Rp20.000",
            text = null,
            bigText = null,
            notificationKey = "ambiguous",
            postedAtMillis = 1_767_000_000_000
        )

        assertEquals(NotificationParseResult.NeedsReview, result)
    }
}
