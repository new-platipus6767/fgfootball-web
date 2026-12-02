package com.example.data.local

import android.content.Context
import android.util.Patterns
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.ceil

private val Context.fgLocalAuthDataStore by preferencesDataStore(name = "fgfootball_local_auth")

data class LocalEmailAccount(
    val email: String,
    val username: String,
    val name: String,
    val saltHex: String,
    val hashHex: String,
    val createdIso: String,
    val lastLoginIso: String,
    val failedAttempts: Int = 0,
    val lockedUntilMs: Long = 0L
)

sealed interface LocalAuthResult {
    data class Success(val account: LocalEmailAccount, val message: String = "") : LocalAuthResult
    data class Error(val message: String) : LocalAuthResult
}

class LocalEmailAuthRepository private constructor(private val appContext: Context) {

    private object Keys {
        val ACCOUNTS_JSON = stringPreferencesKey("accounts_json")
        val SESSION_EMAIL = stringPreferencesKey("session_email")
    }

    private val _activeAccount = MutableStateFlow<LocalEmailAccount?>(null)
    val activeAccount: StateFlow<LocalEmailAccount?> = _activeAccount.asStateFlow()

    private val _initialized = MutableStateFlow(false)
    val initialized: StateFlow<Boolean> = _initialized.asStateFlow()

    suspend fun ensureLoaded() {
        if (_initialized.value) return
        val prefs = appContext.fgLocalAuthDataStore.data.first()
        val sessionEmail = prefs[Keys.SESSION_EMAIL].orEmpty().trim().lowercase()
        if (sessionEmail.isNotBlank()) {
            val map = parseAccounts(prefs[Keys.ACCOUNTS_JSON])
            _activeAccount.value = map[sessionEmail]
        }
        _initialized.value = true
    }

    suspend fun login(
        emailInput: String,
        password: String,
        remember: Boolean
    ): LocalAuthResult {
        val email = emailInput.trim().lowercase()
        if (!isValidEmail(email)) {
            return LocalAuthResult.Error("Introduce un correo electrónico válido.")
        }
        if (password.isEmpty()) {
            return LocalAuthResult.Error("Escribe tu contraseña.")
        }

        val accounts = readAccountsMap()
        val account = accounts[email]
            ?: return LocalAuthResult.Error("Correo o contraseña incorrectos.")

        val now = System.currentTimeMillis()
        if (account.lockedUntilMs > now) {
            val mins = ceil((account.lockedUntilMs - now) / 60_000.0).toInt().coerceAtLeast(1)
            return LocalAuthResult.Error("Demasiados intentos. Vuelve a probar en $mins min.")
        }

        val computedHash = hashPassword(password, account.saltHex)
        if (!constantTimeEquals(computedHash, account.hashHex)) {
            val nextFailed = account.failedAttempts + 1
            val updated = if (nextFailed >= MAX_ATTEMPTS) {
                account.copy(failedAttempts = 0, lockedUntilMs = now + LOCK_MINUTES * 60_000L)
            } else {
                account.copy(failedAttempts = nextFailed)
            }
            accounts[email] = updated
            writeAccountsMap(accounts)
            return LocalAuthResult.Error(
                if (nextFailed >= MAX_ATTEMPTS) {
                    "Demasiados intentos fallidos. Cuenta bloqueada durante $LOCK_MINUTES minutos."
                } else {
                    "Correo o contraseña incorrectos."
                }
            )
        }

        val updated = account.copy(
            failedAttempts = 0,
            lockedUntilMs = 0L,
            lastLoginIso = nowIso()
        )
        accounts[email] = updated
        writeAccountsMap(accounts)
        setPersistedSessionEmail(if (remember) email else "")
        _activeAccount.value = updated
        _initialized.value = true
        return LocalAuthResult.Success(updated)
    }

    suspend fun register(
        nameInput: String,
        usernameInput: String,
        emailInput: String,
        password: String,
        confirmPassword: String,
        acceptedTerms: Boolean,
        remember: Boolean
    ): LocalAuthResult {
        val name = nameInput.trim()
        val username = usernameInput.trim()
        val email = emailInput.trim().lowercase()

        if (name.length < 2) {
            return LocalAuthResult.Error("El nombre debe tener al menos 2 caracteres.")
        }
        if (!USERNAME_REGEX.matches(username)) {
            return LocalAuthResult.Error("El usuario debe tener entre 3 y 20 caracteres (letras, números o _).")
        }
        if (!isValidEmail(email)) {
            return LocalAuthResult.Error("El correo electrónico es obligatorio y debe ser válido.")
        }
        if (password.length < MIN_PASSWORD_LEN) {
            return LocalAuthResult.Error("La contraseña debe tener al menos $MIN_PASSWORD_LEN caracteres.")
        }
        if (password != confirmPassword) {
            return LocalAuthResult.Error("Las contraseñas no coinciden.")
        }
        if (!acceptedTerms) {
            return LocalAuthResult.Error("Debes aceptar el aviso legal y la política de privacidad.")
        }

        val accounts = readAccountsMap()
        if (accounts.containsKey(email)) {
            return LocalAuthResult.Error("Ya existe una cuenta registrada con este correo.")
        }
        if (accounts.values.any { it.username.equals(username, ignoreCase = true) }) {
            return LocalAuthResult.Error("Este nombre de usuario ya está en uso.")
        }

        val saltHex = randomHex(16)
        val hashHex = hashPassword(password, saltHex)
        val now = nowIso()
        val newAccount = LocalEmailAccount(
            email = email,
            username = username,
            name = name,
            saltHex = saltHex,
            hashHex = hashHex,
            createdIso = now,
            lastLoginIso = now
        )
        accounts[email] = newAccount
        writeAccountsMap(accounts)
        setPersistedSessionEmail(if (remember) email else "")
        _activeAccount.value = newAccount
        _initialized.value = true
        return LocalAuthResult.Success(newAccount)
    }

    suspend fun changePassword(
        emailInput: String,
        usernameInput: String,
        currentPassword: String,
        newPassword: String
    ): LocalAuthResult {
        val email = emailInput.trim().lowercase()
        val username = usernameInput.trim()
        if (!isValidEmail(email)) {
            return LocalAuthResult.Error("Introduce un correo electrónico válido.")
        }
        if (username.isEmpty()) {
            return LocalAuthResult.Error("Escribe tu nombre de usuario.")
        }
        if (currentPassword.isEmpty()) {
            return LocalAuthResult.Error("Escribe tu contraseña actual.")
        }
        if (newPassword.length < MIN_PASSWORD_LEN) {
            return LocalAuthResult.Error("La nueva contraseña debe tener al menos $MIN_PASSWORD_LEN caracteres.")
        }

        val accounts = readAccountsMap()
        val account = accounts[email]
        if (account == null || !account.username.equals(username, ignoreCase = true)) {
            return LocalAuthResult.Error("No encontramos una cuenta con ese correo y usuario.")
        }

        val now = System.currentTimeMillis()
        if (account.lockedUntilMs > now) {
            val mins = ceil((account.lockedUntilMs - now) / 60_000.0).toInt().coerceAtLeast(1)
            return LocalAuthResult.Error("Demasiados intentos. Vuelve a probar en $mins min.")
        }

        val currentHash = hashPassword(currentPassword, account.saltHex)
        if (!constantTimeEquals(currentHash, account.hashHex)) {
            return LocalAuthResult.Error("La contraseña actual es incorrecta.")
        }

        val nextSalt = randomHex(16)
        val nextHash = hashPassword(newPassword, nextSalt)
        val updated = account.copy(
            saltHex = nextSalt,
            hashHex = nextHash,
            failedAttempts = 0,
            lockedUntilMs = 0L
        )
        accounts[email] = updated
        writeAccountsMap(accounts)
        if (_activeAccount.value?.email == email) {
            _activeAccount.value = updated
        }
        return LocalAuthResult.Success(updated, "Contraseña actualizada correctamente. Ya puedes iniciar sesión.")
    }

    suspend fun logout() {
        setPersistedSessionEmail("")
        _activeAccount.value = null
    }

    suspend fun deleteActiveAccount() {
        val current = _activeAccount.value ?: return
        val accounts = readAccountsMap()
        accounts.remove(current.email)
        writeAccountsMap(accounts)
        setPersistedSessionEmail("")
        _activeAccount.value = null
    }

    private suspend fun readAccountsMap(): MutableMap<String, LocalEmailAccount> {
        val raw = appContext.fgLocalAuthDataStore.data.first()[Keys.ACCOUNTS_JSON]
        return parseAccounts(raw)
    }

    private suspend fun writeAccountsMap(map: Map<String, LocalEmailAccount>) {
        val root = JSONObject()
        map.forEach { (email, acc) ->
            root.put(
                email,
                JSONObject().apply {
                    put("email", acc.email)
                    put("username", acc.username)
                    put("name", acc.name)
                    put("saltHex", acc.saltHex)
                    put("hashHex", acc.hashHex)
                    put("createdIso", acc.createdIso)
                    put("lastLoginIso", acc.lastLoginIso)
                    put("failedAttempts", acc.failedAttempts)
                    put("lockedUntilMs", acc.lockedUntilMs)
                }
            )
        }
        appContext.fgLocalAuthDataStore.edit { prefs ->
            prefs[Keys.ACCOUNTS_JSON] = root.toString()
        }
    }

    private suspend fun setPersistedSessionEmail(email: String) {
        appContext.fgLocalAuthDataStore.edit { prefs ->
            prefs[Keys.SESSION_EMAIL] = email
        }
    }

    private fun parseAccounts(raw: String?): MutableMap<String, LocalEmailAccount> {
        val out = mutableMapOf<String, LocalEmailAccount>()
        if (raw.isNullOrBlank()) return out
        runCatching {
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.optJSONObject(key) ?: continue
                val email = obj.optString("email", key).trim().lowercase()
                if (email.isBlank()) continue
                out[email] = LocalEmailAccount(
                    email = email,
                    username = obj.optString("username"),
                    name = obj.optString("name", "Aficionado"),
                    saltHex = obj.optString("saltHex"),
                    hashHex = obj.optString("hashHex"),
                    createdIso = obj.optString("createdIso"),
                    lastLoginIso = obj.optString("lastLoginIso"),
                    failedAttempts = obj.optInt("failedAttempts", 0),
                    lockedUntilMs = obj.optLong("lockedUntilMs", 0L)
                )
            }
        }
        return out
    }

    private suspend fun hashPassword(password: String, saltHex: String): String =
        withContext(Dispatchers.Default) {
            val saltBytes = hexToBytes(saltHex)
            val spec = PBEKeySpec(password.toCharArray(), saltBytes, PBKDF2_ITERATIONS, 256)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            try {
                val hash = factory.generateSecret(spec).encoded
                bytesToHex(hash)
            } finally {
                spec.clearPassword()
            }
        }

    private fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))

    private fun randomHex(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return bytesToHex(bytes)
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            out[i] = clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return out
    }

    private fun nowIso(): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())

    companion object {
        const val MIN_PASSWORD_LEN = 8
        private const val PBKDF2_ITERATIONS = 150_000
        private const val MAX_ATTEMPTS = 5
        private const val LOCK_MINUTES = 5
        private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]{3,20}$")

        fun isValidEmail(email: String): Boolean {
            val trimmed = email.trim()
            return trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
        }

        fun passwordScore(pw: String): Int {
            var s = 0
            if (pw.length >= 8) s++
            if (pw.length >= 12) s++
            if (pw.any { it.isUpperCase() } && pw.any { it.isLowerCase() }) s++
            if (pw.any { it.isDigit() }) s++
            if (pw.any { !it.isLetterOrDigit() }) s++
            return s.coerceAtMost(4)
        }

        @Volatile
        private var INSTANCE: LocalEmailAuthRepository? = null

        fun getInstance(context: Context): LocalEmailAuthRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalEmailAuthRepository(context.applicationContext).also { INSTANCE = it }
            }
    }
}
