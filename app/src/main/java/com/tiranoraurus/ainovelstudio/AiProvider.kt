package com.tiranoraurus.ainovelstudio

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class AiConfig(
    val provider: String,
    val endpoint: String,
    val model: String,
    val apiKey: String
)

object AiSettingsStore {
    private const val PREFS = "ai_provider_settings"
    private const val KEY_ALIAS = "ai_novel_studio_api_key"

    fun listProfiles(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val profiles = try { JSONObject(prefs.getString("profiles", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        val names = mutableListOf<String>()
        val keys = profiles.keys()
        while (keys.hasNext()) names += keys.next()
        if (names.isEmpty() && prefs.contains("provider")) {
            names += prefs.getString("provider", "OpenAI Compatible") ?: "OpenAI Compatible"
        }
        return names.sorted()
    }

    fun load(context: Context): AiConfig {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val active = prefs.getString("active_profile", null)
        if (!active.isNullOrBlank()) loadProfile(context, active)?.let { return it }
        return AiConfig(
            prefs.getString("provider", "OpenAI Compatible") ?: "OpenAI Compatible",
            prefs.getString("endpoint", "https://api.openai.com/v1/chat/completions") ?: "",
            prefs.getString("model", "gpt-4o-mini") ?: "",
            decrypt(prefs.getString("encrypted_key", null))
        )
    }

    fun loadProfile(context: Context, name: String): AiConfig? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val profiles = try { JSONObject(prefs.getString("profiles", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        val item = profiles.optJSONObject(name)
        if (item != null) {
            return AiConfig(name, item.optString("endpoint"), item.optString("model"), decrypt(item.optString("encrypted_key")))
        }
        if (prefs.getString("provider", null) == name) {
            return AiConfig(name,
                prefs.getString("endpoint", "") ?: "",
                prefs.getString("model", "") ?: "",
                decrypt(prefs.getString("encrypted_key", null)))
        }
        return null
    }

    fun selectProfile(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("active_profile", name).apply()
    }

    fun profileForTask(context: Context, task: String): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("route_$task", null)

    fun setTaskProfile(context: Context, task: String, profile: String?) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (profile.isNullOrBlank()) editor.remove("route_$task") else editor.putString("route_$task", profile)
        editor.apply()
    }

    fun loadForTask(context: Context, task: String): AiConfig =
        profileForTask(context, task)?.let { loadProfile(context, it) } ?: load(context)

    fun save(context: Context, provider: String, endpoint: String, model: String, apiKey: String) {
        val name = provider.trim().ifBlank { "OpenAI Compatible" }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val profiles = try { JSONObject(prefs.getString("profiles", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        val previous = profiles.optJSONObject(name) ?: JSONObject()
        val encrypted = if (apiKey.isNotBlank()) encrypt(apiKey.trim()) else previous.optString("encrypted_key")
        profiles.put(name, JSONObject().apply {
            put("endpoint", endpoint.trim()); put("model", model.trim())
            put("encrypted_key", encrypted)
        })
        prefs.edit()
            .putString("profiles", profiles.toString())
            .putString("active_profile", name)
            .putString("provider", name)
            .putString("endpoint", endpoint.trim())
            .putString("model", model.trim())
            .putString("encrypted_key", encrypted)
            .apply()
    }

    fun clearKey(context: Context, name: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val profiles = try { JSONObject(prefs.getString("profiles", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        profiles.optJSONObject(name)?.put("encrypted_key", "")
        val editor = prefs.edit().putString("profiles", profiles.toString())
        if (prefs.getString("active_profile", null) == name) editor.putString("encrypted_key", "")
        editor.apply()
    }

    private fun secretKey(): SecretKey {
        val store = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return try {
            val packed = Base64.decode(value, Base64.NO_WRAP)
            val iv = packed.copyOfRange(0, 12)
            val encrypted = packed.copyOfRange(12, packed.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (_: Exception) { "" }
    }
}

object AiClient {
    suspend fun chat(config: AiConfig, systemPrompt: String, userPrompt: String): String =
        withContext(Dispatchers.IO) {
            require(config.endpoint.startsWith("https://")) { "Endpoint harus menggunakan HTTPS." }
            require(config.model.isNotBlank()) { "Nama model belum diisi." }
            require(config.apiKey.isNotBlank()) { "API key belum diisi." }
            val connection = (URL(config.endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 90000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            }
            try {
                val body = JSONObject().apply {
                    put("model", config.model)
                    put("temperature", 0.7)
                    put("messages", org.json.JSONArray().put(
                        JSONObject().put("role", "system").put("content", systemPrompt)
                    ).put(JSONObject().put("role", "user").put("content", userPrompt)))
                }.toString()
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val message = try { JSONObject(response).optJSONObject("error")?.optString("message") } catch (_: Exception) { null }
                    throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "Permintaan AI gagal (HTTP $code).")
                }
                val content = JSONObject(response).optJSONArray("choices")
                    ?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                content?.takeIf { it.isNotBlank() } ?: throw IllegalStateException("Provider tidak mengembalikan teks.")
            } finally {
                connection.disconnect()
            }
        }
}
