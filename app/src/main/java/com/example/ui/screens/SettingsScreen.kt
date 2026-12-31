package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.DayToDechViewModel
import com.example.ui.components.DechCard
import com.example.ui.components.DechChip
import com.example.ui.components.DechPrimaryButton
import com.example.ui.components.DechScreenHeader
import com.example.ui.components.DechSecondaryButton
import com.example.ui.components.DechSectionTitle

@Composable
fun SettingsScreen(
    viewModel: DayToDechViewModel,
    contentPadding: PaddingValues = PaddingValues(bottom = 104.dp),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val dailyQuoteEnabled by viewModel.dailyQuoteEnabled.collectAsStateWithLifecycle()
    val favoriteQuoteIds by viewModel.favoriteQuoteIds.collectAsStateWithLifecycle()

    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var pinFeedback by remember { mutableStateOf<String?>(null) }

    var contactName by remember { mutableStateOf("") }
    var contactRelation by remember { mutableStateOf("Caregiver") }
    var contactEmail by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }

    var qStart by remember(profile?.quietHoursStart) { mutableStateOf(profile?.quietHoursStart ?: "22:00") }
    var qEnd by remember(profile?.quietHoursEnd) { mutableStateOf(profile?.quietHoursEnd ?: "07:00") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            DechScreenHeader(
                eyebrow = "Preferences & Security",
                title = "Settings",
                subtitle = profile?.email ?: "Signed in with Google",
            )
        }

        // Theme Mode
        item {
            DechCard {
                DechSectionTitle(title = "Appearance")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("dark" to "Dark", "light" to "Light", "system" to "System").forEach { (key, label) ->
                        DechChip(
                            label = label,
                            selected = (profile?.themeMode ?: "dark") == key,
                            onClick = { viewModel.setThemeMode(key) },
                        )
                    }
                }
            }
        }

        // Daily Quote Preferences
        item {
            DechCard {
                DechSectionTitle(title = "Daily Quote")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show on first open each day", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${favoriteQuoteIds.size} saved favorite${if (favoriteQuoteIds.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = dailyQuoteEnabled,
                        onCheckedChange = { viewModel.setDailyQuoteEnabled(it) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                DechSecondaryButton(
                    text = "Open Today's Quote",
                    onClick = { viewModel.openDailyQuoteModal() },
                    modifier = Modifier.testTag("settings_open_quote_button"),
                )
            }
        }

        // Quiet Hours
        item {
            val enabled = profile?.quietHoursEnabled ?: false
            val bypass = profile?.criticalBypass ?: true
            DechCard {
                DechSectionTitle(title = "Quiet Hours")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Enable quiet hours", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = enabled,
                        onCheckedChange = { viewModel.updateQuietHours(it, qStart, qEnd, bypass) },
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = qStart,
                        onValueChange = { qStart = it },
                        label = { Text("Start (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = qEnd,
                        onValueChange = { qEnd = it },
                        label = { Text("End (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Critical tier bypasses quiet hours", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = bypass,
                        onCheckedChange = { viewModel.updateQuietHours(enabled, qStart, qEnd, it) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                DechSecondaryButton(
                    text = "Save Schedule",
                    onClick = { viewModel.updateQuietHours(enabled, qStart, qEnd, bypass) },
                )
            }
        }

        // Vault PIN
        item {
            DechCard {
                DechSectionTitle(title = "Email Vault PIN")
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) currentPin = it },
                    label = { Text("Current PIN (default 2468)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("New PIN (4–8 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (pinFeedback != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        pinFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DechPrimaryButton(
                        text = "Update PIN",
                        enabled = currentPin.length >= 4 && newPin.length >= 4,
                        onClick = {
                            viewModel.updateVaultPin(currentPin, newPin) { ok, msg ->
                                pinFeedback = msg
                                if (ok) {
                                    currentPin = ""
                                    newPin = ""
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (vaultUnlocked) {
                        DechSecondaryButton(
                            text = "Lock",
                            onClick = { viewModel.lockVault() },
                        )
                    }
                }
            }
        }

        // Trusted Contacts
        item {
            DechCard {
                DechSectionTitle(title = "Trusted Contacts")
                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    label = { Text("Full name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = contactRelation,
                        onValueChange = { contactRelation = it },
                        label = { Text("Relation") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Phone (opt)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = contactEmail,
                    onValueChange = { contactEmail = it },
                    label = { Text("Email address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                DechPrimaryButton(
                    text = "Add Contact",
                    enabled = contactName.isNotBlank() && contactEmail.isNotBlank(),
                    onClick = {
                        viewModel.addContact(contactName, contactRelation, contactEmail, contactPhone.ifBlank { null })
                        contactName = ""
                        contactEmail = ""
                        contactPhone = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        items(contacts, key = { it.id }) { contact ->
            DechCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(contact.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${contact.relation} · ${contact.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { viewModel.deleteContact(contact.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove ${contact.name}")
                    }
                }
            }
        }

        // Account Sign Out
        item {
            DechCard {
                DechSectionTitle(title = "Account")
                Text(
                    "${profile?.displayName ?: "Member"} · ${profile?.email.orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                DechSecondaryButton(
                    text = "Sign Out",
                    onClick = { signOutGoogle(credentialManager, scope) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button"),
                )
            }
        }
    }
}
