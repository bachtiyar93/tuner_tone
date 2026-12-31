package com.bachtiyar.tunertone

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UserProfile(
    val id: String = "",
    val name: String = "",
    val region: String = "",
    val email: String = "",
    val birthDate: String = "",
    val phone: String = "",
    val photoUrl: String = ""
)

data class SignUpForm(
    val name: String = "",
    val region: String = "",
    val email: String = "",
    val birthDate: String = "",
    val phone: String = "",
    val password: String = ""
)

enum class AuthError {
    CONFIG,
    NETWORK,
    INVALID_CREDENTIALS,
    EMAIL_NOT_CONFIRMED,
    USER_EXISTS,
    WEAK_PASSWORD,
    UNKNOWN
}

class AuthException(val error: AuthError, val serverMessage: String = "") : Exception(serverMessage)

sealed interface SignUpOutcome {
    data class SignedIn(val profile: UserProfile) : SignUpOutcome
    data object NeedsEmailConfirmation : SignUpOutcome
}

object SupabaseAuth {
    private const val TAG = "SupabaseAuth"
    private const val PREFS = "supabase_auth"
    private const val KEY_ACCESS = "access_token"
    private const val KEY_REFRESH = "refresh_token"
    private const val KEY_EXPIRES = "expires_at"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_EMAIL = "email"
    private const val KEY_META = "user_metadata"
    private const val KEY_PROFILE = "profile_json"

    private const val META_NAME = "name"
    private const val META_REGION = "region"
    private const val META_BIRTH_DATE = "birth_date"
    private const val META_PHONE = "phone"

    private val prefs = { context: Context ->
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    fun cachedProfile(context: Context): UserProfile? {
        val raw = prefs(context).getString(KEY_PROFILE, null) ?: return null
        return runCatching { parseProfile(JSONObject(raw)) }.getOrNull()
    }

    fun cachedName(context: Context): String = cachedProfile(context)?.name.orEmpty()

    fun hasSession(context: Context): Boolean {
        val store = prefs(context)
        return !store.getString(KEY_ACCESS, null).isNullOrBlank() &&
            !store.getString(KEY_USER_ID, null).isNullOrBlank()
    }

    private fun isConfigured(): Boolean =
        BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    suspend fun restoreSession(context: Context, timeoutMs: Long = 60_000L): UserProfile? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        val store = prefs(context)
        val token = store.getString(KEY_ACCESS, null)
        val userId = store.getString(KEY_USER_ID, null)
        val cached = cachedProfile(context)
        if (token.isNullOrBlank() || userId.isNullOrBlank()) return@withContext null
        val job = async(Dispatchers.IO) { fetchRestoredProfile(context, token, userId, cached) }
        val profile = withTimeoutOrNull(timeoutMs) { job.await() } ?: return@withContext cached
        store.edit().putString(KEY_PROFILE, profileToJson(profile).toString()).apply()
        profile
    }

    private fun fetchRestoredProfile(context: Context, token: String, userId: String, cached: UserProfile?): UserProfile? {
        val store = prefs(context)
        return try {
            var activeToken = token
            val expiresAt = store.getLong(KEY_EXPIRES, 0L)
            if (expiresAt > 0L && expiresAt - 60L < System.currentTimeMillis() / 1000L) {
                activeToken = refreshSession(context) ?: return cached
            }
            try {
                fetchProfile(activeToken, userId, store.getString(KEY_EMAIL, "").orEmpty(), store.getString(KEY_META, "{}") ?: "{}")
            } catch (e: AuthException) {
                if (e.error == AuthError.NETWORK && cached != null) return cached
                refreshSession(context)?.let { newToken ->
                    fetchProfile(newToken, userId, store.getString(KEY_EMAIL, "").orEmpty(), store.getString(KEY_META, "{}") ?: "{}")
                } ?: cached
            }
        } catch (e: Exception) {
            Log.w(TAG, "restoreSession failed", e)
            cached
        }
    }

    suspend fun signUp(context: Context, form: SignUpForm): SignUpOutcome = withContext(Dispatchers.IO) {
        if (!isConfigured()) throw AuthException(AuthError.CONFIG)
        val data = JSONObject()
            .put(META_NAME, form.name.trim())
            .put(META_REGION, form.region.trim())
            .put(META_BIRTH_DATE, form.birthDate.trim())
            .put(META_PHONE, form.phone.trim())
        val body = JSONObject()
            .put("email", form.email.trim())
            .put("password", form.password)
            .put("data", data)
        val (code, text) = request("POST", "/auth/v1/signup", body)
        if (code !in 200..299) throw toAuthException(code, text)
        val json = runCatching { JSONObject(text) }.getOrElse { throw AuthException(AuthError.UNKNOWN) }
        val sessionJson = json.optJSONObject("session")
        val accessToken = json.optString("access_token").ifBlank {
            sessionJson?.optString("access_token").orEmpty()
        }
        val userJson = json.optJSONObject("user") ?: sessionJson?.optJSONObject("user") ?: json
        if (accessToken.isBlank()) {
            return@withContext SignUpOutcome.NeedsEmailConfirmation
        }
        val session = if (sessionJson != null) sessionJson else json
        saveSession(context, session, userJson)
        val profile = syncProfile(context, accessToken, userJson)
        SignUpOutcome.SignedIn(profile)
    }

    suspend fun signIn(context: Context, email: String, password: String): UserProfile = withContext(Dispatchers.IO) {
        if (!isConfigured()) throw AuthException(AuthError.CONFIG)
        val body = JSONObject().put("email", email.trim()).put("password", password)
        val (code, text) = request("POST", "/auth/v1/token?grant_type=password", body)
        if (code !in 200..299) throw toAuthException(code, text)
        val json = JSONObject(text)
        val userJson = json.optJSONObject("user") ?: JSONObject()
        val accessToken = json.optString("access_token")
        if (accessToken.isBlank()) throw AuthException(AuthError.UNKNOWN)
        saveSession(context, json, userJson)
        val profile = syncProfile(context, accessToken, userJson)
        prefs(context).edit().putString(KEY_PROFILE, profileToJson(profile).toString()).apply()
        profile
    }

    suspend fun signOut(context: Context) = withContext(Dispatchers.IO) {
        val store = prefs(context)
        val token = store.getString(KEY_ACCESS, null)
        if (!token.isNullOrBlank() && isConfigured()) {
            runCatching { request("POST", "/auth/v1/logout", null, token) }
        }
        store.edit().clear().apply()
    }

    private fun saveSession(context: Context, session: JSONObject, user: JSONObject) {
        val expiresAt = session.optLong("expires_at", 0L).takeIf { it > 0L }
            ?: ((System.currentTimeMillis() / 1000L) + session.optLong("expires_in", 3600L))
        val metadata = user.optJSONObject("user_metadata") ?: JSONObject()
        prefs(context).edit()
            .putString(KEY_ACCESS, session.optString("access_token"))
            .putString(KEY_REFRESH, session.optString("refresh_token"))
            .putLong(KEY_EXPIRES, expiresAt)
            .putString(KEY_USER_ID, user.optString("id"))
            .putString(KEY_EMAIL, user.optString("email"))
            .putString(KEY_META, metadata.toString())
            .apply()
    }

    private fun refreshSession(context: Context): String? {
        val store = prefs(context)
        val refresh = store.getString(KEY_REFRESH, null)
        if (refresh.isNullOrBlank()) return null
        return try {
            val (code, text) = request(
                "POST",
                "/auth/v1/token?grant_type=refresh_token",
                JSONObject().put("refresh_token", refresh)
            )
            if (code !in 200..299) return null
            val json = JSONObject(text)
            val user = json.optJSONObject("user") ?: JSONObject()
            saveSession(context, json, user)
            json.optString("access_token").takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            Log.w(TAG, "refreshSession failed", e)
            null
        }
    }

    private fun syncProfile(context: Context, accessToken: String, user: JSONObject): UserProfile {
        val userId = user.optString("id")
        val email = user.optString("email")
        val metadata = user.optJSONObject("user_metadata") ?: JSONObject()
        return fetchProfile(accessToken, userId, email, metadata.toString())
    }

    private fun fetchProfile(accessToken: String, userId: String, email: String, metadataRaw: String): UserProfile {
        val path = "/rest/v1/profiles?id=eq.$userId&select=id,name,region,email,birth_date,phone,photo_url"
        val (code, text) = request("GET", path, null, accessToken)
        if (code !in 200..299) throw toAuthException(code, text)
        val array = runCatching { org.json.JSONArray(text) }.getOrNull()
        val existing = array?.optJSONObject(0)
        if (existing != null) return parseProfile(existing)
        val metadata = runCatching { JSONObject(metadataRaw) }.getOrNull() ?: JSONObject()
        val profile = UserProfile(
            id = userId,
            name = metadata.optString(META_NAME, ""),
            region = metadata.optString(META_REGION, ""),
            email = email,
            birthDate = metadata.optString(META_BIRTH_DATE, ""),
            phone = metadata.optString(META_PHONE, ""),
            photoUrl = ""
        )
        val (upsertCode, upsertText) = request(
            "POST",
            "/rest/v1/profiles?on_conflict=id",
            profileToJson(profile),
            accessToken,
            prefer = "resolution=merge-duplicates,return=representation"
        )
        if (upsertCode !in 200..299) throw toAuthException(upsertCode, upsertText)
        val saved = runCatching { org.json.JSONArray(upsertText).optJSONObject(0) }.getOrNull()
        return saved?.let { parseProfile(it) } ?: profile
    }

    private fun parseProfile(obj: JSONObject): UserProfile = UserProfile(
        id = obj.optString("id", ""),
        name = obj.optString("name", ""),
        region = obj.optString("region", ""),
        email = obj.optString("email", ""),
        birthDate = if (obj.isNull("birth_date")) "" else obj.optString("birth_date", ""),
        phone = obj.optString("phone", ""),
        photoUrl = if (obj.isNull("photo_url")) "" else obj.optString("photo_url", "")
    )

    private fun profileToJson(profile: UserProfile): JSONObject = JSONObject()
        .put("id", profile.id)
        .put("name", profile.name)
        .put("region", profile.region)
        .put("email", profile.email)
        .put("birth_date", profile.birthDate)
        .put("phone", profile.phone)
        .put("photo_url", profile.photoUrl)

    suspend fun uploadAvatar(context: Context, bytes: ByteArray, contentType: String = "image/jpeg"): String = withContext(Dispatchers.IO) {
        if (!isConfigured()) throw AuthException(AuthError.CONFIG)
        val store = prefs(context)
        val token = store.getString(KEY_ACCESS, null)
        val userId = store.getString(KEY_USER_ID, null)
        if (token.isNullOrBlank() || userId.isNullOrBlank()) throw AuthException(AuthError.INVALID_CREDENTIALS)
        val path = "avatars/$userId/avatar.jpg"
        val (code, text) = uploadBytes(token, "/storage/v1/object/$path", bytes, contentType)
        if (code !in 200..299) throw toAuthException(code, text)
        val publicUrl = BuildConfig.SUPABASE_URL.trimEnd('/') + "/storage/v1/object/public/$path"
        val (patchCode, patchText) = request(
            "PATCH",
            "/rest/v1/profiles?id=eq.$userId",
            JSONObject().put("photo_url", publicUrl),
            token,
            prefer = "return=representation"
        )
        if (patchCode !in 200..299) throw toAuthException(patchCode, patchText)
        cachedProfile(context)?.let { cached ->
            store.edit().putString(KEY_PROFILE, profileToJson(cached.copy(photoUrl = publicUrl)).toString()).apply()
        }
        publicUrl
    }

    private fun uploadBytes(accessToken: String, path: String, bytes: ByteArray, contentType: String): Pair<Int, String> {
        val url = URL(BuildConfig.SUPABASE_URL.trimEnd('/') + path)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", contentType)
            setRequestProperty("x-upsert", "true")
            setRequestProperty("Cache-Control", "no-cache")
            outputStream.use { it.write(bytes) }
        }
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to text
        } catch (e: IOException) {
            throw AuthException(AuthError.NETWORK, e.message.orEmpty())
        } finally {
            connection.disconnect()
        }
    }

    private fun request(
        method: String,
        path: String,
        body: JSONObject?,
        accessToken: String? = null,
        prefer: String? = null
    ): Pair<Int, String> {
        val url = URL(BuildConfig.SUPABASE_URL.trimEnd('/') + path)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
            setRequestProperty("Authorization", "Bearer ${accessToken ?: BuildConfig.SUPABASE_ANON_KEY}")
            setRequestProperty("Accept", "application/json")
            if (prefer != null) setRequestProperty("Prefer", prefer)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
        }
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to text
        } catch (e: IOException) {
            throw AuthException(AuthError.NETWORK, e.message.orEmpty())
        } finally {
            connection.disconnect()
        }
    }

    private fun toAuthException(code: Int, text: String): AuthException {
        val message = runCatching {
            val json = JSONObject(text)
            listOf("error_description", "msg", "message", "error").firstNotNullOfOrNull { key ->
                json.optString(key).takeIf { it.isNotBlank() }
            }.orEmpty()
        }.getOrDefault(text.take(200))
        val lower = message.lowercase()
        val error = when {
            lower.contains("invalid login credentials") || lower.contains("invalid_credentials") -> AuthError.INVALID_CREDENTIALS
            lower.contains("email not confirmed") -> AuthError.EMAIL_NOT_CONFIRMED
            lower.contains("already registered") || lower.contains("already been registered") || lower.contains("user already exists") -> AuthError.USER_EXISTS
            lower.contains("password should be") || lower.contains("weak password") || lower.contains("password is too") -> AuthError.WEAK_PASSWORD
            lower.contains("bucket not found") || lower.contains("row-level security") || lower.contains("policy") -> AuthError.UNKNOWN
            code == 401 || code == 403 -> AuthError.INVALID_CREDENTIALS
            else -> AuthError.UNKNOWN
        }
        return AuthException(error, message)
    }
}
