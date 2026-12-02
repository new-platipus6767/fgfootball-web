package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.local.LocalAuthResult
import com.example.data.local.LocalEmailAccount
import com.example.data.local.LocalEmailAuthRepository
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.FgThemeTokens
import com.example.ui.theme.fgAmbientBackground
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private enum class EmailAuthMode(val label: String) {
    LOGIN("Iniciar sesión"),
    REGISTER("Registrarse"),
    RESET("Cambiar clave")
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Configuración de Google Sign-In no disponible (default_web_client_id).")
        return
    }
    val activity = context as? Activity
    if (activity == null) {
        onAuthError("No se encontró una Activity válida para iniciar sesión.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Tipo de credencial inesperado.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "No se pudo completar el inicio de sesión con Google.")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    localAuthRepo: LocalEmailAuthRepository,
    onAuthSuccess: () -> Unit,
    onLocalEmailSuccess: (LocalEmailAccount) -> Unit,
    onDevModeSuccess: () -> Unit
) {
    val colors = FgThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var checkingSilent by remember { mutableStateOf(true) }
    var isGoogleSigningIn by remember { mutableStateOf(false) }
    var isEmailSubmitting by remember { mutableStateOf(false) }
    var googleError by remember { mutableStateOf<String?>(null) }

    var emailMode by remember { mutableStateOf(EmailAuthMode.LOGIN) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var emailSuccess by remember { mutableStateOf<String?>(null) }

    // Login state
    var loginEmail by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var loginShowPw by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(true) }

    // Register state
    var regName by remember { mutableStateOf("") }
    var regUsername by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var regPasswordConfirm by remember { mutableStateOf("") }
    var regShowPw1 by remember { mutableStateOf(false) }
    var regShowPw2 by remember { mutableStateOf(false) }
    var regTermsAccepted by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    // Change password state
    var resetEmail by remember { mutableStateOf("") }
    var resetUsername by remember { mutableStateOf("") }
    var resetCurrentPw by remember { mutableStateOf("") }
    var resetNewPw by remember { mutableStateOf("") }
    var resetShowCur by remember { mutableStateOf(false) }
    var resetShowNew by remember { mutableStateOf(false) }

    // Developer mode
    var showDevMode by remember { mutableStateOf(false) }
    var devCode by remember { mutableStateOf("") }
    var devError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(180L)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                checkingSilent = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                checkingSilent = false
            },
            scope = scope
        )
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.lineStrong,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textMuted
    )

    val submitLogin = {
        emailError = null
        emailSuccess = null
        isEmailSubmitting = true
        scope.launch {
            when (val res = localAuthRepo.login(loginEmail, loginPassword, rememberMe)) {
                is LocalAuthResult.Success -> {
                    isEmailSubmitting = false
                    onLocalEmailSuccess(res.account)
                }
                is LocalAuthResult.Error -> {
                    isEmailSubmitting = false
                    emailError = res.message
                }
            }
        }
        Unit
    }

    val submitRegister = {
        emailError = null
        emailSuccess = null
        isEmailSubmitting = true
        scope.launch {
            when (val res = localAuthRepo.register(
                nameInput = regName,
                usernameInput = regUsername,
                emailInput = regEmail,
                password = regPassword,
                confirmPassword = regPasswordConfirm,
                acceptedTerms = regTermsAccepted,
                remember = true
            )) {
                is LocalAuthResult.Success -> {
                    isEmailSubmitting = false
                    onLocalEmailSuccess(res.account)
                }
                is LocalAuthResult.Error -> {
                    isEmailSubmitting = false
                    emailError = res.message
                }
            }
        }
        Unit
    }

    val submitReset = {
        emailError = null
        emailSuccess = null
        isEmailSubmitting = true
        scope.launch {
            when (val res = localAuthRepo.changePassword(
                emailInput = resetEmail,
                usernameInput = resetUsername,
                currentPassword = resetCurrentPw,
                newPassword = resetNewPw
            )) {
                is LocalAuthResult.Success -> {
                    isEmailSubmitting = false
                    emailSuccess = res.message
                    loginEmail = res.account.email
                    loginPassword = ""
                    resetCurrentPw = ""
                    resetNewPw = ""
                    emailMode = EmailAuthMode.LOGIN
                }
                is LocalAuthResult.Error -> {
                    isEmailSubmitting = false
                    emailError = res.message
                }
            }
        }
        Unit
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .fgAmbientBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp)
            .testTag("auth_screen"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, colors.lineStrong),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_fg_logo),
                        contentDescription = stringResource(id = R.string.cd_fg_logo),
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.text, fontWeight = FontWeight.ExtraBold)) {
                                append("FG")
                            }
                            withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.ExtraBold)) {
                                append("FootBall")
                            }
                        },
                        fontFamily = BarlowCondensedFontFamily,
                        fontSize = 30.sp
                    )
                }

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = colors.text, fontWeight = FontWeight.ExtraBold)) {
                            append("El fútbol ")
                        }
                        withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.ExtraBold)) {
                            append("no se para.")
                        }
                    },
                    fontFamily = BarlowCondensedFontFamily,
                    fontSize = 32.sp,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Inicia sesión obligatoriamente con tu correo electrónico y contraseña, o continúa con tu cuenta de Google.",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )

                // Segmented Email Auth Mode Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface2)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EmailAuthMode.entries.forEach { mode ->
                        val selected = emailMode == mode
                        Surface(
                            onClick = {
                                emailMode = mode
                                emailError = null
                                emailSuccess = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .testTag("auth_mode_${mode.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) colors.surface3 else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, colors.accent.copy(alpha = 0.6f)) else null
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                                Text(
                                    text = mode.label,
                                    color = if (selected) colors.accent else colors.textMuted,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (!emailSuccess.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.live.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, colors.live.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = emailSuccess!!,
                            color = colors.text,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        )
                    }
                }

                if (!emailError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.danger.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = emailError!!,
                            color = colors.text,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        )
                    }
                }

                when (emailMode) {
                    EmailAuthMode.LOGIN -> {
                        OutlinedTextField(
                            value = loginEmail,
                            onValueChange = { loginEmail = it; emailError = null },
                            label = { Text("Correo electrónico *") },
                            placeholder = { Text("tu-correo@ejemplo.com", color = colors.textFaint) },
                            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = colors.textMuted) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth().testTag("login_email_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )

                        OutlinedTextField(
                            value = loginPassword,
                            onValueChange = { loginPassword = it; emailError = null },
                            label = { Text("Contraseña *") },
                            placeholder = { Text("••••••••", color = colors.textFaint) },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.textMuted) },
                            trailingIcon = {
                                IconButton(onClick = { loginShowPw = !loginShowPw }) {
                                    Icon(
                                        imageVector = if (loginShowPw) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (loginShowPw) "Ocultar contraseña" else "Mostrar contraseña",
                                        tint = colors.textMuted
                                    )
                                }
                            },
                            visualTransformation = if (loginShowPw) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitLogin() }),
                            modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { rememberMe = !rememberMe }
                            ) {
                                Checkbox(checked = rememberMe, onCheckedChange = { rememberMe = it })
                                Text("Recordarme", color = colors.textMuted, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = {
                                emailMode = EmailAuthMode.RESET
                                resetEmail = loginEmail
                                emailError = null
                            }) {
                                Text("Cambiar contraseña", color = colors.accent, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Button(
                            onClick = submitLogin,
                            enabled = !isEmailSubmitting && !isGoogleSigningIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("email_login_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White)
                        ) {
                            if (isEmailSubmitting) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Verificando…", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Iniciar sesión con correo", fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("¿No tienes cuenta?", color = colors.textMuted, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { emailMode = EmailAuthMode.REGISTER; emailError = null }) {
                                Text("Regístrate gratis", color = colors.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    EmailAuthMode.REGISTER -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = regName,
                                onValueChange = { regName = it; emailError = null },
                                label = { Text("Nombre *") },
                                placeholder = { Text("Tu nombre", color = colors.textFaint) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier.weight(1f).testTag("register_name_input"),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors
                            )
                            OutlinedTextField(
                                value = regUsername,
                                onValueChange = { regUsername = it; emailError = null },
                                label = { Text("Usuario *") },
                                placeholder = { Text("aficion_9", color = colors.textFaint) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier.weight(1f).testTag("register_username_input"),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors
                            )
                        }

                        OutlinedTextField(
                            value = regEmail,
                            onValueChange = { regEmail = it; emailError = null },
                            label = { Text("Correo electrónico *") },
                            placeholder = { Text("tu-correo@ejemplo.com", color = colors.textFaint) },
                            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = colors.textMuted) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth().testTag("register_email_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )

                        OutlinedTextField(
                            value = regPassword,
                            onValueChange = { regPassword = it; emailError = null },
                            label = { Text("Contraseña (mín. 8) *") },
                            placeholder = { Text("Mínimo 8 caracteres", color = colors.textFaint) },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.textMuted) },
                            trailingIcon = {
                                IconButton(onClick = { regShowPw1 = !regShowPw1 }) {
                                    Icon(
                                        imageVector = if (regShowPw1) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (regShowPw1) "Ocultar contraseña" else "Mostrar contraseña",
                                        tint = colors.textMuted
                                    )
                                }
                            },
                            visualTransformation = if (regShowPw1) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth().testTag("register_password_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )

                        val score = LocalEmailAuthRepository.passwordScore(regPassword)
                        val scoreColor = when (score) {
                            0, 1 -> colors.danger
                            2 -> colors.warn
                            else -> colors.live
                        }
                        val scoreLabel = when (score) {
                            0 -> "Usa mayúsculas, números y símbolos"
                            1 -> "Seguridad baja"
                            2 -> "Seguridad media"
                            3 -> "Seguridad buena"
                            else -> "Contraseña muy segura"
                        }
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                repeat(4) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(if (idx < score) scoreColor else colors.surface3)
                                    )
                                }
                            }
                            Text(
                                text = scoreLabel,
                                color = if (regPassword.isEmpty()) colors.textFaint else scoreColor,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        OutlinedTextField(
                            value = regPasswordConfirm,
                            onValueChange = { regPasswordConfirm = it; emailError = null },
                            label = { Text("Repetir contraseña *") },
                            placeholder = { Text("Repite la contraseña", color = colors.textFaint) },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.textMuted) },
                            trailingIcon = {
                                IconButton(onClick = { regShowPw2 = !regShowPw2 }) {
                                    Icon(
                                        imageVector = if (regShowPw2) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (regShowPw2) "Ocultar contraseña" else "Mostrar contraseña",
                                        tint = colors.textMuted
                                    )
                                }
                            },
                            visualTransformation = if (regShowPw2) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitRegister() }),
                            modifier = Modifier.fillMaxWidth().testTag("register_confirm_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { regTermsAccepted = !regTermsAccepted },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = regTermsAccepted, onCheckedChange = { regTermsAccepted = it })
                            Text(
                                text = "Acepto el aviso legal y la política de privacidad",
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { showPrivacyDialog = true }) {
                                Text("Ver", color = colors.accent, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Button(
                            onClick = submitRegister,
                            enabled = !isEmailSubmitting && !isGoogleSigningIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("email_register_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White)
                        ) {
                            if (isEmailSubmitting) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Creando cuenta…", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Crear cuenta con correo", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    EmailAuthMode.RESET -> {
                        Text(
                            text = "Las cuentas locales con correo se cifran en tu dispositivo. Introduce tu correo, usuario y contraseña actual para cambiarla.",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = resetEmail,
                            onValueChange = { resetEmail = it; emailError = null },
                            label = { Text("Correo electrónico *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth().testTag("reset_email_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )
                        OutlinedTextField(
                            value = resetUsername,
                            onValueChange = { resetUsername = it; emailError = null },
                            label = { Text("Usuario *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth().testTag("reset_username_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )
                        OutlinedTextField(
                            value = resetCurrentPw,
                            onValueChange = { resetCurrentPw = it; emailError = null },
                            label = { Text("Contraseña actual *") },
                            trailingIcon = {
                                IconButton(onClick = { resetShowCur = !resetShowCur }) {
                                    Icon(
                                        imageVector = if (resetShowCur) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Mostrar contraseña",
                                        tint = colors.textMuted
                                    )
                                }
                            },
                            visualTransformation = if (resetShowCur) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth().testTag("reset_current_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )
                        OutlinedTextField(
                            value = resetNewPw,
                            onValueChange = { resetNewPw = it; emailError = null },
                            label = { Text("Nueva contraseña (mín. 8) *") },
                            trailingIcon = {
                                IconButton(onClick = { resetShowNew = !resetShowNew }) {
                                    Icon(
                                        imageVector = if (resetShowNew) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Mostrar contraseña",
                                        tint = colors.textMuted
                                    )
                                }
                            },
                            visualTransformation = if (resetShowNew) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitReset() }),
                            modifier = Modifier.fillMaxWidth().testTag("reset_new_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )
                        Button(
                            onClick = submitReset,
                            enabled = !isEmailSubmitting && !isGoogleSigningIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("email_reset_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White)
                        ) {
                            Text("Guardar nueva contraseña", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Divider before Google Sign-In
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = colors.lineStrong)
                    Text("o inicia con Google", color = colors.textFaint, style = MaterialTheme.typography.labelSmall)
                    HorizontalDivider(modifier = Modifier.weight(1f), color = colors.lineStrong)
                }

                if (!googleError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.danger.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = googleError!!,
                            color = colors.text,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        )
                    }
                }

                if (checkingSilent) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.accent, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Comprobando sesión de Google…", color = colors.textMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }

                OutlinedButton(
                    onClick = {
                        googleError = null
                        isGoogleSigningIn = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isGoogleSigningIn = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isGoogleSigningIn = false
                                googleError = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isGoogleSigningIn = false
                            }
                        )
                    },
                    enabled = !isGoogleSigningIn && !isEmailSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.lineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.surface2,
                        contentColor = colors.text
                    )
                ) {
                    if (isGoogleSigningIn) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.accent, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Conectando con Google…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Rounded.Login, contentDescription = "Iniciar sesión con Google", tint = colors.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Continuar con Google (Nube)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = {
                        showDevMode = !showDevMode
                        devError = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .testTag("developer_mode_toggle"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (showDevMode) colors.accent else colors.line),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (showDevMode) colors.accent else colors.textFaint
                    )
                ) {
                    Text(
                        text = if (showDevMode) "Ocultar modo desarrollador" else "Modo desarrollador",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (showDevMode) {
                    val submitDevCode = {
                        if (devCode.trim() == "4526") {
                            devError = null
                            onDevModeSuccess()
                        } else {
                            devError = "Código de desarrollador incorrecto"
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface2,
                        border = BorderStroke(1.dp, colors.lineStrong)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Acceso Desarrollador (sin sesión)",
                                color = colors.text,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = devCode,
                                onValueChange = {
                                    devCode = it
                                    devError = null
                                },
                                placeholder = { Text("Código de acceso", color = colors.textFaint) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitDevCode() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("developer_code_input"),
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors
                            )
                            if (!devError.isNullOrBlank()) {
                                Text(
                                    text = devError!!,
                                    color = colors.danger,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Button(
                                onClick = submitDevCode,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("developer_enter_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.surface3,
                                    contentColor = colors.accent
                                )
                            ) {
                                Text("Entrar sin iniciar sesión", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = colors.surface,
            title = { Text("Privacidad y seguridad de cuenta", color = colors.text) },
            text = {
                Text(
                    "Tu cuenta con correo electrónico se guarda localmente en este dispositivo. La contraseña nunca se almacena en claro: se deriva mediante PBKDF2-SHA256 con 150.000 iteraciones y sal aleatoria. Si deseas sincronización en la nube entre dispositivos, utiliza 'Continuar con Google'.",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Entendido", color = colors.accent)
                }
            }
        )
    }
}
