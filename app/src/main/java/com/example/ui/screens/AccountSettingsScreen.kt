package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.AlertLogEntity
import com.example.data.model.*
import com.example.ui.components.AvatarImageHelper
import com.example.ui.components.CompetitionLogo
import com.example.ui.components.FgIcons
import com.example.ui.theme.FgThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountSettingsScreen(
    settings: AppSettings,
    userEmail: String?,
    googlePhotoUrl: String?,
    isDeveloperMode: Boolean = false,
    isLocalEmailAccount: Boolean = false,
    alertLogs: List<AlertLogEntity>,
    onThemeChange: (ThemeMode) -> Unit,
    onThemeColorChange: (ThemeColor) -> Unit,
    onDefaultLeagueChange: (String) -> Unit,
    onAlertScopeChange: (AlertScope) -> Unit,
    onUpdateProfile: (name: String, handle: String) -> Unit,
    onAvatarUriChange: (String) -> Unit,
    onClearAlerts: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteLocalAccount: (() -> Unit)? = null,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors
    val context = LocalContext.current
    val density = LocalDensity.current
    val avatarPx = remember(density) { with(density) { 62.dp.roundToPx() }.coerceAtLeast(96) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf(false) }
    var showLeagueMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAvatarUriChange(uri.toString())
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission response handled silently; app still displays in-app goal banner */ }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("account_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "account_header") {
            Text(
                text = "Cuenta y Ajustes",
                color = colors.text,
                style = MaterialTheme.typography.headlineSmall
            )
        }

        // Profile Card
        item(key = "account_profile") {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(colors.surface2)
                        .border(1.5.dp, colors.accent, CircleShape)
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("pick_avatar_button"),
                    contentAlignment = Alignment.Center
                ) {
                    val resolvedAvatar = remember(settings.avatarUri, googlePhotoUrl) {
                        val candidate = settings.avatarUri.trim()
                        val validCandidate = if (candidate.startsWith("content://")) "" else candidate
                        validCandidate.ifBlank { googlePhotoUrl.orEmpty() }
                    }
                    val avatarModel = remember(resolvedAvatar) {
                        AvatarImageHelper.decodeAvatarModel(resolvedAvatar)
                    }
                    if (avatarModel != null) {
                        val avatarRequest = remember(avatarModel, avatarPx, context) {
                            ImageRequest.Builder(context)
                                .data(avatarModel)
                                .size(avatarPx, avatarPx)
                                .bitmapConfig(Bitmap.Config.RGB_565)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = avatarRequest,
                            contentDescription = "Avatar de perfil",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(Icons.Rounded.Person, contentDescription = "Cambiar foto", tint = colors.accent, modifier = Modifier.size(30.dp))
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = settings.userName,
                        color = colors.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = settings.userHandle,
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (isDeveloperMode) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 3.dp)
                        ) {
                            Icon(
                                imageVector = FgIcons.Code,
                                contentDescription = "Modo Desarrollador",
                                tint = colors.warn,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Modo Desarrollador · Sin sesión (4526)",
                                color = colors.warn,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    } else if (isLocalEmailAccount && !userEmail.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = "Cuenta local por correo",
                                tint = colors.accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Cuenta local · $userEmail",
                                color = colors.accent,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    } else if (!userEmail.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 3.dp)
                        ) {
                            Icon(
                                imageVector = FgIcons.VerifiedUser,
                                contentDescription = "Cuenta Google sincronizada",
                                tint = colors.live,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = userEmail,
                                color = colors.live,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { showEditProfile = true },
                    modifier = Modifier.testTag("edit_profile_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Editar perfil", tint = colors.accent)
                }
            }
        }
        }

        // Theme Mode & App Color
        item(key = "account_theme") {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Apariencia y color", color = colors.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Tema de la app", color = colors.textMuted, style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }
                HorizontalDivider(color = colors.line)
                Text("Color principal", color = colors.textMuted, style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeColor.entries.forEach { tc ->
                        val selected = settings.themeColor == tc
                        val swatchColor = Color(if (colors.isDark) tc.darkHex else tc.lightHex)
                        Surface(
                            onClick = { onThemeColorChange(tc) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("theme_color_chip_${tc.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) colors.surface3 else colors.surface2,
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) swatchColor else colors.line)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Seleccionado",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = tc.label,
                                    color = if (selected) colors.text else colors.textMuted,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        // Default Competition
        item(key = "account_league") {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line)
        ) {
            val normalizedDefaultId = Competitions.normalizeSelectableId(settings.defaultLeagueId)
            val defaultComp = Competitions.get(normalizedDefaultId)
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Liga inicial", color = colors.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Box {
                    OutlinedButton(
                        onClick = { showLeagueMenu = true },
                        modifier = Modifier.fillMaxWidth().testTag("default_league_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.lineStrong)
                    ) {
                        CompetitionLogo(competition = defaultComp, size = 24.dp, selected = true)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = defaultComp.name,
                            color = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = colors.textMuted)
                    }
                    DropdownMenu(expanded = showLeagueMenu, onDismissRequest = { showLeagueMenu = false }) {
                        Competitions.SELECTABLE.forEach { c ->
                            DropdownMenuItem(
                                leadingIcon = {
                                    CompetitionLogo(
                                        competition = c,
                                        size = 24.dp,
                                        selected = c.id == normalizedDefaultId
                                    )
                                },
                                text = { Text(c.name) },
                                onClick = {
                                    onDefaultLeagueChange(c.id)
                                    showLeagueMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }
        }

        // Goal Monitor & Alerts
        item(key = "account_alerts") {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Monitor de goles", color = colors.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AlertScope.entries.forEach { scope ->
                        Surface(
                            onClick = {
                                onAlertScopeChange(scope)
                                if (scope != AlertScope.OFF && Build.VERSION.SDK_INT >= 33) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (settings.alertScope == scope) colors.surface3 else colors.surface2,
                            border = BorderStroke(1.dp, if (settings.alertScope == scope) colors.accent else colors.line)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.alertScope == scope,
                                    onClick = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(scope.label, color = colors.text, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        }

        // Alert Inbox
        item(key = "account_inbox") {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Buzón de alertas (${alertLogs.size})", color = colors.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (alertLogs.isNotEmpty()) {
                        TextButton(onClick = onClearAlerts) { Text("Limpiar", color = colors.accent) }
                    }
                }
                if (alertLogs.isEmpty()) {
                    Text("Sin avisos de goles recientes.", color = colors.textMuted, style = MaterialTheme.typography.bodySmall)
                } else {
                    alertLogs.take(6).forEach { log ->
                        Text("• ${log.message}", color = colors.text, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        }

        // Legal & Sources
        item(key = "account_legal") {
        Surface(
            onClick = { showLegalDialog = true },
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth().testTag("legal_info_button")
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Privacidad, créditos y fuentes de datos", color = colors.text, style = MaterialTheme.typography.titleSmall)
                Icon(FgIcons.ChevronRight, contentDescription = null, tint = colors.textMuted)
            }
        }
        }

        // Sign Out button
        item(key = "account_signout") {
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sign_out_button"),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.65f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger)
        ) {
            Icon(
                imageVector = FgIcons.Logout,
                contentDescription = "Cerrar sesión",
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isDeveloperMode) "Salir del modo desarrollador" else "Cerrar sesión",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        }

        if (isLocalEmailAccount && onDeleteLocalAccount != null) {
            item(key = "account_delete_local") {
            TextButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delete_local_account_button")
            ) {
                Text(
                    text = "Eliminar mi cuenta local",
                    color = colors.danger.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
            }
        }
    }

    if (showEditProfile) {
        var name by remember { mutableStateOf(settings.userName) }
        var handle by remember { mutableStateOf(settings.userHandle) }
        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            containerColor = colors.surface,
            title = { Text("Editar perfil local", color = colors.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true)
                    OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text("Usuario (@)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateProfile(name, handle)
                    showEditProfile = false
                }) { Text("Guardar", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfile = false }) { Text("Cancelar", color = colors.textMuted) }
            }
        )
    }

    if (showLegalDialog) {
        AlertDialog(
            onDismissRequest = { showLegalDialog = false },
            containerColor = colors.surface,
            title = { Text("FGFootBall · Información", color = colors.text) },
            text = {
                Text(
                    "Los datos deportivos en directo, clasificaciones, fichas, fotos y trayectorias se consultan en tiempo real desde ESPN, FotMob (1ª y 2ª RFEF), TheSportsDB y Wikipedia/Wikidata. Las cuentas por correo electrónico cifran la contraseña en este dispositivo con PBKDF2-SHA256; si inicias sesión con Google sincronizarás favoritos, pizarras tácticas y ajustes en Cloud Firestore.",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showLegalDialog = false }) { Text("Entendido", color = colors.accent) }
            }
        )
    }

    if (showDeleteConfirm && onDeleteLocalAccount != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surface,
            title = { Text("Eliminar cuenta local", color = colors.text) },
            text = {
                Text(
                    "Se eliminará tu cuenta local (${userEmail.orEmpty()}) de este dispositivo y volverás a la pantalla de acceso.",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteLocalAccount()
                }) { Text("Eliminar", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar", color = colors.textMuted) }
            }
        )
    }
}
