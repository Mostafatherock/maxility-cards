package com.maxility.cards.ai

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.android.billingclient.api.Purchase
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.maxility.cards.BuildConfig
import com.maxility.cards.billing.PlayBilling
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File

/** Researches and voice notes left (from the server). */
data class AiBalance(val researches: Int, val voiceNotes: Int, val nextExpiry: Long?, val paused: Boolean, val admin: Boolean = false)

/** An error to show as is: the server's message is already written for users. */
class AiException(val code: String, message: String) : Exception(message)

/**
 * The app's side of the AI features: sign-in (email link, or Google), balances, buying AI Packs,
 * transcription and research. Everything goes through the Maxility server (server/README.md);
 * no AI key is in the app. [available] is false in builds without Firebase settings (google-services.json).
 */
class AiService(
    private val app: Application,
    private val billing: PlayBilling?,
    /** Told whether the signed-in account is an admin (server setting `admins`), so the app can unlock paid features. */
    private val onAdmin: (Boolean) -> Unit = {},
) {
    private val prefs = app.getSharedPreferences("ai", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val available: Boolean = BuildConfig.AI_ENABLED && runCatching { FirebaseApp.getApps(app).isNotEmpty() || FirebaseApp.initializeApp(app) != null }.getOrDefault(false)

    private val auth: FirebaseAuth? = if (available) FirebaseAuth.getInstance() else null
    private val functions: FirebaseFunctions? = if (available) FirebaseFunctions.getInstance(REGION) else null

    /** Signed-in email (or Google account), null when signed out. */
    // The anonymous account used for promo codes / feedback (billing/Promo.kt) doesn't count as signed in.
    var email by mutableStateOf(auth?.currentUser?.takeUnless { it.isAnonymous }?.let { it.email ?: "" })
        private set
    var balance by mutableStateOf<AiBalance?>(null)
        private set
    /** Set while a sign-in link was sent and not used yet. */
    var linkSentTo by mutableStateOf(prefs.getString("pendingEmail", null))
        private set

    init {
        if (available) {
            runCatching {
                val factory = if (BuildConfig.DEBUG) debugAppCheck() ?: PlayIntegrityAppCheckProviderFactory.getInstance()
                else PlayIntegrityAppCheckProviderFactory.getInstance()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
            }
            auth?.addAuthStateListener { a ->
                val user = a.currentUser?.takeUnless { it.isAnonymous }
                email = user?.let { it.email ?: "" }
                if (user != null) scope.launch { refreshBalance(); claimPendingPurchases() }
                else { balance = null; onAdmin(false) }
            }
            billing?.onAiPackPurchase = { p -> scope.launch { confirmAiPack(p) } }
            billing?.onPlanPurchase = { product, token -> rememberPlanPurchase(product, token) }
        }
    }

    val signedIn: Boolean get() = email != null

    // ---------- sign-in ----------

    /** Sends a sign-in link to [address]; tapping it in the email opens the app and signs in. */
    suspend fun sendSignInLink(address: String) {
        val a = auth ?: throw AiException("unavailable", "AI isn't available in this version.")
        val settings = ActionCodeSettings.newBuilder()
            .setUrl("https://$AUTH_DOMAIN/signin")
            .setHandleCodeInApp(true)
            .setLinkDomain(AUTH_DOMAIN)
            .setAndroidPackageName(app.packageName, true, null)
            .build()
        a.sendSignInLinkToEmail(address.trim(), settings).await()
        prefs.edit().putString("pendingEmail", address.trim()).apply()
        linkSentTo = address.trim()
    }

    fun isSignInLink(uri: Uri?): Boolean = uri != null && auth?.isSignInWithEmailLink(uri.toString()) == true

    /** Completes sign-in from the link in the email. Needs the email if the link was opened on another phone. */
    suspend fun completeSignIn(link: Uri, typedEmail: String? = null) {
        val a = auth ?: return
        val address = typedEmail?.trim()?.takeIf { it.isNotEmpty() } ?: prefs.getString("pendingEmail", null)
            ?: throw AiException("needs-email", "Enter the email address you used.")
        a.signInWithEmailLink(address, link.toString()).await()
        prefs.edit().remove("pendingEmail").apply()
        linkSentTo = null
    }

    fun cancelLink() { prefs.edit().remove("pendingEmail").apply(); linkSentTo = null }

    /** Optional: "Continue with Google", using the Google account already on the phone. */
    suspend fun signInWithGoogle(activity: Activity) {
        val a = auth ?: return
        val clientIdRes = app.resources.getIdentifier("default_web_client_id", "string", app.packageName)
        if (clientIdRes == 0) throw AiException("unavailable", "Google sign-in isn't set up in this version.")
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(app.getString(clientIdRes))
            .setFilterByAuthorizedAccounts(false)
            .build()
        val result = CredentialManager.create(activity).getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
        val idToken = GoogleIdTokenCredential.createFrom(result.credential.data).idToken
        a.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    fun signOut() { auth?.signOut() }

    /** Deletes the AI account and everything the server stores about it. Cards on the phone stay. */
    suspend fun deleteAccount() {
        call("deleteAccount", emptyMap())
        prefs.edit().clear().apply()
        auth?.signOut()
    }

    // ---------- balances and buying ----------

    suspend fun refreshBalance() {
        if (!signedIn) return
        runCatching { balance = readBalance(call("getBalance", emptyMap())).also { onAdmin(it.admin) } }
    }

    /** Pack count and the final split (room left in the last pack becomes voice notes), as the server will grant it. */
    data class Order(val orderId: String, val packs: Int, val researches: Int, val voiceNotes: Int)

    /** Step 1 of buying: the server checks the slider choice; then Google Play's sheet opens for that many packs. */
    suspend fun buyAiPack(activity: Activity, researches: Int, voiceNotes: Int): Order {
        val r = call("preparePurchase", mapOf("researches" to researches, "voiceNotes" to voiceNotes))
        val order = Order(r["orderId"] as String, (r["packs"] as Number).toInt(), (r["researches"] as Number).toInt(), (r["voiceNotes"] as Number).toInt())
        if (billing?.purchaseAiPack(activity, order.packs, order.orderId) != true) {
            throw AiException("unavailable", "Google Play isn't ready yet. Please try again in a moment.")
        }
        return order
    }

    /** Step 2: Google Play reported the payment; the server checks it and adds the pack. */
    private suspend fun confirmAiPack(p: Purchase) {
        if (!signedIn) return // kept by Google Play; confirmed after sign-in
        val orderId = p.accountIdentifiers?.obfuscatedProfileId ?: return
        runCatching {
            balance = readBalance(call("confirmPurchase", mapOf("orderId" to orderId, "purchaseToken" to p.purchaseToken)))
        }
    }

    private fun rememberPlanPurchase(productId: String, token: String) {
        val done = prefs.getStringSet("starterClaimed", emptySet())!!
        if (token in done) return
        prefs.edit().putString("planProduct", productId).putString("planToken", token).apply()
        if (signedIn) scope.launch { claimPendingPurchases() }
    }

    /** Claims the premium starter allowance (3 + 3) for a plan bought before or after signing in. */
    private suspend fun claimPendingPurchases() {
        val product = prefs.getString("planProduct", null) ?: run { billing?.refresh(); return }
        val token = prefs.getString("planToken", null) ?: return
        val done = prefs.getStringSet("starterClaimed", emptySet())!!
        if (token in done) return
        runCatching {
            balance = readBalance(call("claimStarter", mapOf("productId" to product, "purchaseToken" to token)))
            prefs.edit().putStringSet("starterClaimed", done + token).apply()
        }
        billing?.refresh() // also re-offers any AI Pack purchase not confirmed yet
    }

    // ---------- AI ----------

    data class Transcript(val transcript: String, val summary: String, val tags: List<String>, val stage: String, val followUpDate: String)

    suspend fun transcribe(audio: File, durationSeconds: Int, name: String, company: String, services: String, language: String?): Transcript {
        val bytes = audio.readBytes()
        val r = call(
            "transcribe",
            mapOf(
                "audioBase64" to Base64.encodeToString(bytes, Base64.NO_WRAP),
                "mimeType" to mimeOf(audio),
                "durationSeconds" to durationSeconds,
                "name" to name, "company" to company, "services" to services,
                "language" to language,
            ),
        )
        refreshBalance()
        @Suppress("UNCHECKED_CAST")
        return Transcript(
            r["transcript"] as? String ?: "", r["summary"] as? String ?: "",
            (r["tags"] as? List<String>).orEmpty(), r["stage"] as? String ?: "", r["followUpDate"] as? String ?: "",
        )
    }

    suspend fun research(name: String, title: String, company: String, website: String, userBusiness: String, language: String): Research {
        val r = call(
            "research",
            mapOf("name" to name, "title" to title, "company" to company, "website" to website, "userBusiness" to userBusiness, "language" to language),
        )
        refreshBalance()
        return Research.from(r)
    }

    /** Free card check (no account needed): does the email's domain accept mail, does the website load. */
    suspend fun cardCheck(email: String, website: String): CardCheck {
        val r = call("cardCheck", mapOf("email" to email, "website" to website), needsSignIn = false)
        fun part(o: Any?): CardCheck.Part? = (o as? Map<*, *>)?.let { CardCheck.Part(it["value"] as? String ?: "", it["ok"] as? Boolean, it["reason"] as? String ?: "") }
        return CardCheck(part(r["email"]), part(r["website"]))
    }

    // ---------- plumbing ----------

    private suspend fun call(name: String, data: Map<String, Any?>, needsSignIn: Boolean = true): Map<String, Any?> {
        val f = functions ?: throw AiException("unavailable", "AI isn't available in this version.")
        if (needsSignIn && !signedIn) throw AiException("unauthenticated", "Please sign in to use AI features.")
        try {
            @Suppress("UNCHECKED_CAST")
            return (f.getHttpsCallable(name).call(data).await().data as? Map<String, Any?>).orEmpty()
        } catch (e: FirebaseFunctionsException) {
            throw AiException(e.code.name.lowercase(), e.message ?: "Something went wrong. Please try again.")
        } catch (e: AiException) {
            throw e
        } catch (e: Exception) {
            throw AiException("network", "No connection to the server. Check your internet and try again.")
        }
    }

    private fun readBalance(r: Map<String, Any?>) = AiBalance(
        researches = (r["researches"] as? Number)?.toInt() ?: 0,
        voiceNotes = (r["voiceNotes"] as? Number)?.toInt() ?: 0,
        nextExpiry = (r["nextExpiry"] as? Number)?.toLong(),
        paused = r["aiPaused"] == true,
        admin = r["admin"] == true,
    )

    private fun mimeOf(f: File) = when (f.extension.lowercase()) {
        "m4a", "mp4", "aac" -> "audio/mp4"
        "3gp" -> "audio/3gpp"
        "ogg", "oga" -> "audio/ogg"
        "wav" -> "audio/wav"
        "mp3" -> "audio/mpeg"
        "webm" -> "audio/webm"
        else -> "audio/mp4"
    }

    private fun debugAppCheck(): com.google.firebase.appcheck.AppCheckProviderFactory? = runCatching {
        Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory").getMethod("getInstance").invoke(null)
            as com.google.firebase.appcheck.AppCheckProviderFactory
    }.getOrNull()

    companion object {
        const val REGION = "europe-west1"
        const val AUTH_DOMAIN = "maxility-cards.firebaseapp.com"
    }
}

/** Free card check result; ok = null means it couldn't be checked (e.g. offline). */
data class CardCheck(val email: Part?, val website: Part?) {
    data class Part(val value: String, val ok: Boolean?, val reason: String)
}

/** A lead research profile (server/functions/src/gemini.ts → ResearchResult). */
data class Research(
    val role: String, val seniority: String, val location: String, val bio: String,
    val about: String, val industry: String, val size: String, val headquarters: String, val founded: String,
    val website: String, val funding: String, val news: List<String>,
    val whyTheyMatter: String, val talkingPoints: List<String>, val followUpMessage: String,
    val tag: String, val tagReason: String, val confidence: String, val uncertainNote: String,
    val sources: List<Pair<String, String>>, val linkedinSearch: String,
) {
    /** Plain text for the card's notes ("Save to card"). */
    fun asNote(header: String): String = buildString {
        appendLine(header)
        listOf(role, location).filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { appendLine(it.joinToString(" · ")) }
        if (bio.isNotBlank()) appendLine(bio)
        listOf(about, industry, size, headquarters).filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { appendLine(it.joinToString(" · ")) }
        news.forEach { appendLine("• $it") }
        if (whyTheyMatter.isNotBlank()) appendLine(whyTheyMatter)
        talkingPoints.forEach { appendLine("– $it") }
        sources.take(3).forEach { appendLine(it.second) }
    }.trim()

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun from(r: Map<String, Any?>): Research {
            val p = r["person"] as? Map<String, Any?> ?: emptyMap()
            val c = r["company"] as? Map<String, Any?> ?: emptyMap()
            fun s(m: Map<String, Any?>, k: String) = m[k] as? String ?: ""
            fun l(v: Any?) = (v as? List<Any?>).orEmpty().mapNotNull { it as? String }
            return Research(
                s(p, "role"), s(p, "seniority"), s(p, "location"), s(p, "bio"),
                s(c, "about"), s(c, "industry"), s(c, "size"), s(c, "headquarters"), s(c, "founded"), s(c, "website"), s(c, "funding"), l(c["news"]),
                s(r, "whyTheyMatter"), l(r["talkingPoints"]), s(r, "followUpMessage"),
                s(r, "tag"), s(r, "tagReason"), s(r, "confidence"), s(r, "uncertainNote"),
                (r["sources"] as? List<Map<String, Any?>>).orEmpty().map { (it["title"] as? String ?: "") to (it["url"] as? String ?: "") }
                    .filter { it.second.startsWith("https://") },
                s(r, "linkedinSearch"),
            )
        }
    }
}
