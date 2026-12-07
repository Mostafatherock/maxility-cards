package com.maxility.cards.billing

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.maxility.cards.BuildConfig
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * Firebase without sign-in: an anonymous account per phone, used only for promo codes and the feedback form.
 * Nothing on the phone (cards, notes) is sent.
 */
object Cloud {
    fun available(context: Context): Boolean =
        runCatching { FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null }.getOrDefault(false)

    /** Signs in anonymously when nobody is signed in; returns the account id. */
    suspend fun uid(): String {
        val auth = FirebaseAuth.getInstance()
        auth.currentUser?.let { return it.uid }
        return auth.signInAnonymously().await().user!!.uid
    }

    /** Stays the same for this app on this phone, also after reinstalling (Android 8+). */
    @SuppressLint("HardwareIds")
    fun phoneId(context: Context): String =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)?.takeIf { it.isNotBlank() } ?: "unknown"
}

/** Outcome of entering a promo code. */
sealed interface PromoResult {
    data class Ok(val days: Int, val until: Long) : PromoResult
    data object NotFound : PromoResult
    data object UsedUp : PromoResult
    data object Expired : PromoResult
    data object AlreadyUsed : PromoResult
    data object Offline : PromoResult
    data object Unavailable : PromoResult
    /** The phone could not check its earlier use (the reason is shown so it can be reported). Nothing was recorded. */
    data class CheckFailed(val reason: String) : PromoResult
}

/**
 * Promo codes (Firestore `promoCodes/{CODE}`: `days`, `maxUses`, `uses`, `active`, optional `endsAt`).
 * A code gives the Event Pass features for its number of days; each code works once per phone
 * (`promoRedemptions/{CODE}_{phone}`). Entering it again on the same phone (after an update or a reinstall)
 * gives back the rest of those days, counted from the first use. The security rules in server/firestore.rules check the same things.
 */
class PromoCodes(private val context: Context) {
    private val prefs = context.getSharedPreferences("promo", Context.MODE_PRIVATE)

    /** End of the promo period (ms), 0 when none. */
    var until by mutableLongStateOf(prefs.getLong("until", 0L))
        private set

    val active: Boolean get() = until > System.currentTimeMillis()

    val available: Boolean get() = Cloud.available(context)

    suspend fun redeem(input: String): PromoResult {
        val code = normalise(input)
        if (code.length < 3) return PromoResult.NotFound
        if (!available) return PromoResult.Unavailable
        return try {
            val uid = Cloud.uid()
            val db = FirebaseFirestore.getInstance()
            val codeRef = db.collection("promoCodes").document(code)
            val redemptionId = code + "_" + Cloud.phoneId(context)
            val redemptionRef = db.collection("promoRedemptions").document(redemptionId)
            // Read first (outside the transaction) so a missing / used code gives a clear answer.
            val snap = try { codeRef.get().await() } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED || e.code == FirebaseFirestoreException.Code.NOT_FOUND) return PromoResult.NotFound
                throw e
            }
            if (!snap.exists()) return PromoResult.NotFound
            val days = (snap.getLong("days") ?: 30L).toInt()
            check(snap.getBoolean("active") != false, snap.getLong("uses") ?: 0, snap.getLong("maxUses") ?: 0, snap.getTimestamp("endsAt"))?.let { return it }
            // Used before on this phone (the phone ID survives updates and reinstalls): the pass keeps running
            // from the first use until its days are over (owner 7 Dec), so it is given back instead of refused.
            // Owner 7 Dec: a code used before on this phone must never be refused as "already used" while its
            // days still run. A failed read is reported as a check failure (nothing is recorded), never as used.
            val earlier = try { redemptionRef.get().await() } catch (e: Exception) {
                return PromoResult.CheckFailed("read ${(e as? FirebaseFirestoreException)?.code ?: e.javaClass.simpleName}")
            }
            if (earlier.exists()) {
                // A just-written timestamp can still be pending on the phone: it counts as now.
                val first = earlier.getTimestamp("at")?.toDate()?.time ?: System.currentTimeMillis()
                val end = first + days * DAY
                if (end <= System.currentTimeMillis()) return PromoResult.Expired
                if (end > until) { until = end; prefs.edit().putLong("until", end).apply() }
                val left = ((end - System.currentTimeMillis() + DAY - 1) / DAY).toInt()
                return PromoResult.Ok(left, end)
            }
            val result = db.runTransaction { tx ->
                val c = tx.get(codeRef)
                val uses = c.getLong("uses") ?: 0
                check(c.getBoolean("active") != false, uses, c.getLong("maxUses") ?: 0, c.getTimestamp("endsAt"))?.let { return@runTransaction it }
                tx.update(codeRef, mapOf("uses" to uses + 1, "last" to redemptionId))
                tx.set(redemptionRef, mapOf(
                    "code" to code, "uid" to uid, "at" to FieldValue.serverTimestamp(),
                    "app" to BuildConfig.VERSION_NAME, "model" to Build.MODEL,
                ))
                null
            }.await()
            if (result != null) return result
            val end = maxOf(until, System.currentTimeMillis()) + days * DAY
            until = end
            prefs.edit().putLong("until", end).apply()
            PromoResult.Ok(days, end)
        } catch (e: FirebaseFirestoreException) {
            when (e.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> PromoResult.Offline
                // The rules refuse a second use from this phone (the redemption already exists) or a used-up code.
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> PromoResult.CheckFailed("denied")
                else -> PromoResult.Offline
            }
        } catch (e: Exception) {
            PromoResult.Offline
        }
    }

    private fun check(active: Boolean, uses: Long, maxUses: Long, endsAt: Timestamp?): PromoResult? = when {
        !active -> PromoResult.NotFound
        endsAt != null && endsAt.toDate().time < System.currentTimeMillis() -> PromoResult.Expired
        uses >= maxUses -> PromoResult.UsedUp
        else -> null
    }

    companion object {
        private const val DAY = 24L * 60 * 60 * 1000

        /** Codes are stored in capitals without spaces, e.g. "launch 2026" → "LAUNCH2026". */
        fun normalise(input: String): String =
            input.uppercase(Locale.ROOT).filter { it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' }.take(40)
    }
}

/** The feedback form: saved to Firestore `feedback` (read in the Firebase console). */
object Feedback {
    enum class Result { Sent, Offline, Unavailable }

    suspend fun send(context: Context, message: String, email: String): Result {
        if (!Cloud.available(context)) return Result.Unavailable
        return try {
            val uid = Cloud.uid()
            // Without a connection Firestore keeps the message and sends it later, so waiting is capped.
            withTimeoutOrNull(15_000) { FirebaseFirestore.getInstance().collection("feedback").add(
                mapOf(
                    "message" to message.trim().take(5000),
                    "email" to email.trim().take(200),
                    "uid" to uid,
                    "at" to FieldValue.serverTimestamp(),
                    "app" to BuildConfig.VERSION_NAME,
                    "edition" to if (BuildConfig.STORE_EDITION) "store" else "personal",
                    "android" to Build.VERSION.RELEASE,
                    "model" to (Build.MANUFACTURER + " " + Build.MODEL).take(100),
                    "language" to Locale.getDefault().toLanguageTag(),
                ),
            ).await() }
            Result.Sent
        } catch (e: Exception) {
            Result.Offline
        }
    }
}
