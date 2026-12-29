package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.AppUserRole
import com.example.data.firebase.AuthorizedUserRecord
import com.example.data.firebase.EmailValidation
import com.example.ui.theme.LocalAlertaColors

@Composable
fun AuthorizedUsersSection(
    users: List<AuthorizedUserRecord>,
    isOnline: Boolean,
    onSaveUser: (email: String, fullName: String, whatsappPhone: String, role: AppUserRole, active: Boolean, alsoAddWhatsAppContact: Boolean) -> Unit,
    onToggleActive: (email: String, active: Boolean) -> Unit,
    onDeleteUser: (email: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAlertaColors.current
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<AuthorizedUserRecord?>(null) }
    var deletingUser by remember { mutableStateOf<AuthorizedUserRecord?>(null) }

    val activeCount = users.count { it.active }
    val supervisorCount = users.count { it.roleEnum() == AppUserRole.SUPERVISOR }
    val operatorCount = users.count { it.roleEnum() == AppUserRole.OPERADOR }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.card,
        border = BorderStroke(1.dp, palette.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("authorized_users_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = palette.crimson,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Usuarios y Roles",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Solo Superusuario · $activeCount activos ($supervisorCount Sup · $operatorCount Op)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
                Button(
                    onClick = {
                        editingUser = null
                        showEditorDialog = true
                    },
                    enabled = isOnline,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.crimson,
                        contentColor = palette.onAccentButton
                    ),
                    modifier = Modifier.testTag("add_authorized_user_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Agregar", fontWeight = FontWeight.Bold)
                }
            }

            if (!isOnline) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.amberContainer,
                    border = BorderStroke(1.dp, palette.amber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Sin conexión: la administración de usuarios requiere conexión a internet para sincronizar con Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.amber,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (users.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.cardMuted,
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Cargando usuarios autorizados desde Cloud Firestore...",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    users.forEach { user ->
                        AuthorizedUserCard(
                            user = user,
                            isOnline = isOnline,
                            onToggleActive = { active ->
                                onToggleActive(user.normalizedEmail(), active)
                            },
                            onEdit = {
                                editingUser = user
                                showEditorDialog = true
                            },
                            onDelete = {
                                deletingUser = user
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        AuthorizedUserEditorDialog(
            existing = editingUser,
            onDismiss = { showEditorDialog = false },
            onSave = { email, fullName, phone, role, active, alsoAddWhatsApp ->
                showEditorDialog = false
                onSaveUser(email, fullName, phone, role, active, alsoAddWhatsApp)
            }
        )
    }

    deletingUser?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingUser = null },
            title = { Text("Eliminar acceso de usuario") },
            text = {
                Text(
                    "¿Deseas revocar y eliminar permanentemente el acceso de ${target.fullName.ifBlank { target.normalizedEmail() }} (${target.normalizedEmail()})?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val emailToRemove = target.normalizedEmail()
                        deletingUser = null
                        onDeleteUser(emailToRemove)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.crimson,
                        contentColor = palette.onAccentButton
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingUser = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun AuthorizedUserCard(
    user: AuthorizedUserRecord,
    isOnline: Boolean,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalAlertaColors.current
    val role = user.roleEnum()
    val isSuperuser = role == AppUserRole.SUPERUSER

    val (badgeBg, badgeFg, badgeLabel) = when (role) {
        AppUserRole.SUPERUSER -> Triple(palette.crimsonContainer, palette.crimson, "SUPERUSUARIO · ÚNICO")
        AppUserRole.SUPERVISOR -> Triple(palette.amberContainer, palette.amber, "SUPERVISOR")
        AppUserRole.OPERADOR -> Triple(palette.cyanContainer, palette.cyan, "OPERADOR")
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.cardMuted,
        border = BorderStroke(
            1.dp,
            if (isSuperuser) palette.crimson.copy(alpha = 0.45f) else palette.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("authorized_user_card_${user.normalizedEmail()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.fullName.ifBlank { user.normalizedEmail() },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = user.normalizedEmail(),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isSuperuser) {
                    Switch(
                        checked = user.active,
                        onCheckedChange = onToggleActive,
                        enabled = isOnline,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccentButton,
                            checkedTrackColor = palette.emerald
                        )
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = "Superusuario único protegido",
                        tint = palette.crimson,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }

                    if (!user.active && !isSuperuser) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.cardElevated
                        ) {
                            Text(
                                text = "INACTIVO",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (user.whatsappPhone.isNotBlank()) {
                        Text(
                            text = user.whatsappPhone,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!isSuperuser) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            enabled = isOnline
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Editar usuario",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            enabled = isOnline
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Eliminar usuario",
                                tint = palette.crimson,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthorizedUserEditorDialog(
    existing: AuthorizedUserRecord?,
    onDismiss: () -> Unit,
    onSave: (
        email: String,
        fullName: String,
        whatsappPhone: String,
        role: AppUserRole,
        active: Boolean,
        alsoAddWhatsAppContact: Boolean
    ) -> Unit
) {
    val palette = LocalAlertaColors.current
    val isEditing = existing != null
    var email by remember(existing) { mutableStateOf(existing?.normalizedEmail() ?: "") }
    var fullName by remember(existing) { mutableStateOf(existing?.fullName ?: "") }
    var whatsappPhone by remember(existing) { mutableStateOf(existing?.whatsappPhone ?: "") }
    var selectedRole by remember(existing) {
        mutableStateOf(
            when (existing?.roleEnum()) {
                AppUserRole.SUPERVISOR -> AppUserRole.SUPERVISOR
                else -> AppUserRole.OPERADOR
            }
        )
    }
    var isActive by remember(existing) { mutableStateOf(existing?.active ?: true) }
    var alsoAddWhatsAppContact by remember(existing) { mutableStateOf(!isEditing) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "Editar Usuario" else "Nuevo Usuario Autorizado",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        validationError = null
                    },
                    enabled = !isEditing,
                    label = { Text("Correo de Google") },
                    placeholder = { Text("usuario@gmail.com") },
                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_dialog_email_input")
                )

                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        validationError = null
                    },
                    label = { Text("Nombre completo") },
                    placeholder = { Text("Ej. Juan Pérez") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_dialog_name_input")
                )

                OutlinedTextField(
                    value = whatsappPhone,
                    onValueChange = { whatsappPhone = it },
                    label = { Text("Teléfono WhatsApp (opcional)") },
                    placeholder = { Text("+18095551234") },
                    leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_dialog_phone_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Rol asignado (Superusuario es único)",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(AppUserRole.SUPERVISOR, AppUserRole.OPERADOR).forEach { role ->
                            val selected = selectedRole == role
                            FilterChip(
                                selected = selected,
                                onClick = { selectedRole = role },
                                label = { Text(role.displayTitle) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (role == AppUserRole.SUPERVISOR) {
                                            Icons.Filled.AdminPanelSettings
                                        } else {
                                            Icons.Filled.Group
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.crimsonContainer,
                                    selectedLabelColor = palette.crimson
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("user_dialog_role_${role.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = selectedRole.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Cuenta activa",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it }
                    )
                }

                if (!isEditing && whatsappPhone.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Vincular a contactos WhatsApp",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Agrega este teléfono para alertas y escalamientos.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = alsoAddWhatsAppContact,
                            onCheckedChange = { alsoAddWhatsAppContact = it }
                        )
                    }
                }

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.crimson,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normEmail = EmailValidation.normalize(email)
                    val cleanName = fullName.trim()
                    when {
                        !EmailValidation.isValid(normEmail) ->
                            validationError = "Ingresa un correo de Google válido."
                        cleanName.length < 2 ->
                            validationError = "Ingresa el nombre completo del usuario."
                        else -> onSave(
                            normEmail,
                            cleanName,
                            whatsappPhone.trim(),
                            selectedRole,
                            isActive,
                            alsoAddWhatsAppContact && whatsappPhone.isNotBlank()
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.crimson,
                    contentColor = palette.onAccentButton
                ),
                modifier = Modifier.testTag("user_dialog_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
