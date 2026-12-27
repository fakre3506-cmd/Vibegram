package com.example.data

import android.util.Base64
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

object SecurityUtils {
    private const val SALT_BYTES = 16
    private const val HASH_ITERATIONS = 10_000
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val usernameRegex = Regex("^[a-z0-9._]{3,24}$")
    private val phoneRegex = Regex("^[+]?[0-9\\s().-]{7,20}$")
    private val dobRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val hashtagRegex = Regex("#([A-Za-z0-9_]{1,40})")
    private val mentionRegex = Regex("@([A-Za-z0-9._]{3,24})")

    fun newId(): String = UUID.randomUUID().toString()

    fun generateUserHandleId(): String {
        val random = SecureRandom()
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = buildString {
            repeat(6) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
        return "VL-$code"
    }

    fun generateResetCode(): String {
        val random = SecureRandom()
        return (100000 + random.nextInt(900000)).toString()
    }

    fun generateOpaqueToken(numBytes: Int = 32): String {
        val bytes = ByteArray(numBytes)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    fun generateSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hashPassword(password: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val digest = MessageDigest.getInstance("SHA-256")
        var current = password.toByteArray(Charsets.UTF_8) + salt
        repeat(HASH_ITERATIONS) {
            digest.reset()
            current = digest.digest(current)
        }
        return Base64.encodeToString(current, Base64.NO_WRAP)
    }

    fun verifyPassword(password: String, saltBase64: String, expectedHash: String): Boolean {
        val actual = hashPassword(password, saltBase64).toByteArray(Charsets.UTF_8)
        val expected = expectedHash.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    /**
     * Hashes a high-entropy CSPRNG opaque token (e.g., 256-bit access/refresh token) with a per-token salt.
     */
    fun hashToken(token: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        val hashed = digest.digest(token.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(hashed, Base64.NO_WRAP)
    }

    fun verifyToken(token: String, saltBase64: String, expectedHash: String): Boolean {
        if (token.isBlank() || saltBase64.isBlank() || expectedHash.isBlank()) return false
        val actual = hashToken(token, saltBase64).toByteArray(Charsets.UTF_8)
        val expected = expectedHash.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.isNotEmpty() && emailRegex.matches(trimmed)
    }

    fun isValidPhone(phone: String): Boolean {
        val trimmed = phone.trim()
        if (trimmed.isEmpty()) return true // optional
        return phoneRegex.matches(trimmed)
    }

    fun isValidDateOfBirth(isoDate: String, minAgeYears: Int = 13): Boolean {
        val trimmed = isoDate.trim()
        if (!dobRegex.matches(trimmed)) return false
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val birthDate = sdf.parse(trimmed) ?: return false
            val birthCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = birthDate }
            val minCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                add(Calendar.YEAR, -minAgeYears)
            }
            !birthCal.after(minCal) && birthCal.get(Calendar.YEAR) >= 1900
        } catch (_: Exception) {
            false
        }
    }

    fun normalizeWebsiteUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:")) {
            return null
        }
        val candidate = if (lower.startsWith("http://") || lower.startsWith("https://")) trimmed else "https://$trimmed"
        return try {
            val uri = URI(candidate)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val host = uri.host
            if ((scheme == "https" || scheme == "http") && !host.isNullOrBlank() && host.contains(".")) {
                candidate
            } else null
        } catch (_: Exception) {
            null
        }
    }

    fun formatIsoDateFromMillis(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(millis)
    }

    fun normalizeUsername(raw: String): String =
        raw.trim().removePrefix("@").lowercase(Locale.ROOT)

    fun isValidUsername(raw: String): Boolean =
        usernameRegex.matches(normalizeUsername(raw))

    fun conversationIdFor(userA: String, userB: String): String =
        listOf(userA, userB).sorted().joinToString(separator = "__")

    fun extractHashtags(text: String): List<String> =
        hashtagRegex.findAll(text)
            .map { it.groupValues[1].lowercase(Locale.ROOT) }
            .distinct()
            .take(15)
            .toList()

    fun extractMentions(text: String): List<String> =
        mentionRegex.findAll(text)
            .map { normalizeUsername(it.groupValues[1]) }
            .distinct()
            .take(10)
            .toList()

    fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diff = (nowMs - timestampMs).coerceAtLeast(0L)
        return when {
            diff < TimeUnit.MINUTES.toMillis(1) -> "now"
            diff < TimeUnit.HOURS.toMillis(1) -> "${TimeUnit.MILLISECONDS.toMinutes(diff)}m"
            diff < TimeUnit.DAYS.toMillis(1) -> "${TimeUnit.MILLISECONDS.toHours(diff)}h"
            diff < TimeUnit.DAYS.toMillis(7) -> "${TimeUnit.MILLISECONDS.toDays(diff)}d"
            else -> "${TimeUnit.MILLISECONDS.toDays(diff) / 7}w"
        }
    }

    fun formatCompactCount(count: Int): String = when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000f)
        count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000f)
        else -> count.toString()
    }

    fun remainingStoryHours(expiresAt: Long, nowMs: Long = System.currentTimeMillis()): String {
        val rem = (expiresAt - nowMs).coerceAtLeast(0L)
        val hours = TimeUnit.MILLISECONDS.toHours(rem)
        val mins = TimeUnit.MILLISECONDS.toMinutes(rem) % 60
        return if (hours > 0) "${hours}h left" else "${mins}m left"
    }
}
