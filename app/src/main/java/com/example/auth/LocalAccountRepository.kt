package com.example.auth

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.localAccountDataStore by preferencesDataStore(name = "pro_mod_local_accounts")

data class LocalAccountSession(
    val usernameOrEmail: String,
    val displayName: String,
    val bio: String = ""
)

class LocalAccountRepository(private val appContext: Context) {

    private val accountsJsonKey = stringPreferencesKey("accounts_json")
    private val activeUsernameKey = stringPreferencesKey("active_username")

    val currentAccountFlow: Flow<LocalAccountSession?> =
        appContext.localAccountDataStore.data.map { prefs ->
            val activeId = prefs[activeUsernameKey]?.takeIf { it.isNotBlank() } ?: return@map null
            val array = runCatching {
                JSONArray(prefs[accountsJsonKey] ?: "[]")
            }.getOrDefault(JSONArray())

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optString("id").equals(activeId, ignoreCase = true)) {
                    return@map LocalAccountSession(
                        usernameOrEmail = obj.optString("id"),
                        displayName = obj.optString("displayName").ifBlank { activeId },
                        bio = obj.optString("bio")
                    )
                }
            }
            null
        }

    suspend fun register(
        usernameOrEmail: String,
        displayName: String,
        password: String
    ): Result<LocalAccountSession> = withContext(Dispatchers.IO) {
        val cleanId = usernameOrEmail.trim()
        val cleanName = displayName.trim().ifBlank { cleanId.substringBefore("@") }
        when {
            cleanId.length < 3 ->
                return@withContext Result.failure(IllegalArgumentException("Tên đăng nhập / Email tối thiểu 3 ký tự."))
            password.length < 6 ->
                return@withContext Result.failure(IllegalArgumentException("Mật khẩu phải có ít nhất 6 ký tự."))
        }

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2Hash(password.toCharArray(), salt)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(hash, Base64.NO_WRAP)

        var duplicate = false
        appContext.localAccountDataStore.edit { prefs ->
            val array = runCatching { JSONArray(prefs[accountsJsonKey] ?: "[]") }.getOrDefault(JSONArray())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optString("id").equals(cleanId, ignoreCase = true)) {
                    duplicate = true
                    return@edit
                }
            }
            array.put(
                JSONObject()
                    .put("id", cleanId)
                    .put("displayName", cleanName.take(40))
                    .put("bio", "")
                    .put("salt", saltB64)
                    .put("hash", hashB64)
            )
            prefs[accountsJsonKey] = array.toString()
            prefs[activeUsernameKey] = cleanId
        }

        if (duplicate) {
            Result.failure(IllegalStateException("Tài khoản \"$cleanId\" đã tồn tại. Vui lòng đăng nhập."))
        } else {
            Result.success(LocalAccountSession(cleanId, cleanName.take(40), ""))
        }
    }

    suspend fun login(
        usernameOrEmail: String,
        password: String
    ): Result<LocalAccountSession> = withContext(Dispatchers.IO) {
        val cleanId = usernameOrEmail.trim()
        if (cleanId.isEmpty() || password.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Vui lòng nhập đầy đủ tài khoản và mật khẩu."))
        }

        val prefs = appContext.localAccountDataStore.data.first()
        val array = runCatching { JSONArray(prefs[accountsJsonKey] ?: "[]") }.getOrDefault(JSONArray())

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optString("id").equals(cleanId, ignoreCase = true)) {
                val saltBytes = Base64.decode(obj.optString("salt"), Base64.NO_WRAP)
                val expectedHash = Base64.decode(obj.optString("hash"), Base64.NO_WRAP)
                val actualHash = pbkdf2Hash(password.toCharArray(), saltBytes)
                if (MessageDigest.isEqual(expectedHash, actualHash)) {
                    appContext.localAccountDataStore.edit { it[activeUsernameKey] = cleanId }
                    return@withContext Result.success(
                        LocalAccountSession(
                            usernameOrEmail = obj.optString("id"),
                            displayName = obj.optString("displayName").ifBlank { cleanId },
                            bio = obj.optString("bio")
                        )
                    )
                } else {
                    return@withContext Result.failure(IllegalArgumentException("Mật khẩu không chính xác."))
                }
            }
        }
        Result.failure(IllegalStateException("Không tìm thấy tài khoản \"$cleanId\". Hãy chuyển sang Đăng ký nếu bạn chưa có tài khoản."))
    }

    suspend fun updateProfile(displayName: String, bio: String) {
        withContext(Dispatchers.IO) {
            appContext.localAccountDataStore.edit { prefs ->
                val activeId = prefs[activeUsernameKey] ?: return@edit
                val array = runCatching { JSONArray(prefs[accountsJsonKey] ?: "[]") }.getOrDefault(JSONArray())
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    if (obj.optString("id").equals(activeId, ignoreCase = true)) {
                        obj.put("displayName", displayName.trim().take(40))
                        obj.put("bio", bio.trim().take(120))
                        break
                    }
                }
                prefs[accountsJsonKey] = array.toString()
            }
        }
    }

    suspend fun logout() {
        appContext.localAccountDataStore.edit { prefs ->
            prefs.remove(activeUsernameKey)
        }
    }

    private fun pbkdf2Hash(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, 60_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }
}
