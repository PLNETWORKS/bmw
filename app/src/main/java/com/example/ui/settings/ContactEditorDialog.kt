package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ContactRole
import com.example.data.model.ContactValidation
import com.example.data.model.WhatsAppContactEntity
import com.example.ui.theme.LocalAlertaColors

@Composable
fun ContactEditorDialog(
    initialContact: WhatsAppContactEntity?,
    onDismiss: () -> Unit,
    onSave: (id: Long, name: String, phone: String, role: ContactRole, isActive: Boolean) -> Unit
) {
    val palette = LocalAlertaColors.current

    var name by remember(initialContact) { mutableStateOf(initialContact?.name ?: "") }
    var phone by remember(initialContact) { mutableStateOf(initialContact?.phone ?: "+1") }
    var selectedRole by remember(initialContact) {
        mutableStateOf(initialContact?.roleEnum() ?: ContactRole.OPERADOR)
    }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val nameError = if (attemptedSubmit && name.trim().isEmpty()) {
        "Ingresa el nombre del contacto"
    } else {
        null
    }
    val phoneError = if (attemptedSubmit || phone.length > 2) {
        ContactValidation.phoneValidationError(phone)
    } else {
        null
    }
    val canSave = name.trim().isNotEmpty() && ContactValidation.isValidInternationalPhone(phone)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.bg,
        unfocusedContainerColor = palette.bg,
        focusedBorderColor = palette.crimson,
        unfocusedBorderColor = palette.outline,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedLabelColor = palette.crimson,
        unfocusedLabelColor = palette.textSecondary,
        errorBorderColor = palette.crimson,
        errorLabelColor = palette.crimson
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = if (initialContact == null) "Nuevo Contacto WhatsApp" else "Editar Contacto",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del contacto") },
                    placeholder = { Text("Ej. Juan Pérez", color = palette.textMuted) },
                    leadingIcon = {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = palette.cyan)
                    },
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(it, color = palette.crimson) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Teléfono internacional") },
                    placeholder = { Text("+18095550101", color = palette.textMuted) },
                    leadingIcon = {
                        Icon(Icons.Filled.Phone, contentDescription = null, tint = palette.emerald)
                    },
                    isError = phoneError != null,
                    supportingText = {
                        Text(
                            text = phoneError ?: "Formato internacional con '+' y código de país",
                            color = if (phoneError != null) palette.crimson else palette.textMuted
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_phone_input")
                )

                Text(
                    text = "Rol / Nivel de alerta",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )

                ContactRole.entries.forEach { role ->
                    val isSelected = selectedRole == role
                    val accent = if (role == ContactRole.OPERADOR) palette.emerald else palette.amber
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) palette.cardElevated else palette.bg,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) accent else palette.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedRole = role }
                            .testTag("contact_role_${role.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedRole = role },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = accent,
                                    unselectedColor = palette.textSecondary
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = role.displayTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = role.alertDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    attemptedSubmit = true
                    if (canSave) {
                        onSave(
                            initialContact?.id ?: 0L,
                            name.trim(),
                            ContactValidation.normalizeInternationalPhone(phone),
                            selectedRole,
                            initialContact?.isActive ?: true
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.emerald,
                    contentColor = palette.onAccentButton
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_contact_dialog_button")
            ) {
                Text(if (initialContact == null) "Guardar" else "Actualizar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancelar", color = palette.textSecondary)
            }
        }
    )
}

@Composable
fun DirectWhatsAppContactPickerDialog(
    contacts: List<WhatsAppContactEntity>,
    onDismiss: () -> Unit,
    onSelectContact: (WhatsAppContactEntity) -> Unit
) {
    val palette = LocalAlertaColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = "Elegir Destinatario WhatsApp",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Selecciona a qué contacto activo deseas abrir el mensaje prellenado:",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                contacts.forEach { contact ->
                    val isSup = contact.roleEnum() == ContactRole.SUPERVISOR
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.cardElevated,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectContact(contact) }
                            .testTag("picker_contact_${contact.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = if (isSup) palette.amber else palette.emerald
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = contact.phone,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Surface(
                                color = if (isSup) palette.amberContainer else palette.emeraldContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = contact.roleEnum().displayTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSup) palette.amber else palette.emerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = palette.textPrimary)
            }
        }
    )
}
