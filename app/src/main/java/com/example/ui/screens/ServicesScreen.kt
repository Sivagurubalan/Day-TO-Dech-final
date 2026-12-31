package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PriorityTier
import com.example.data.TabKey
import com.example.data.TaskCategory
import com.example.ui.DayToDechViewModel
import com.example.ui.components.DechBadge
import com.example.ui.components.DechCard
import com.example.ui.components.DechPrimaryButton
import com.example.ui.components.DechScreenHeader
import com.example.ui.components.DechSecondaryButton
import com.example.ui.components.DechSectionTitle
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

@Composable
fun ServicesScreen(
    viewModel: DayToDechViewModel,
    contentPadding: PaddingValues = PaddingValues(bottom = 104.dp),
) {
    val context = LocalContext.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val emails by viewModel.emails.collectAsStateWithLifecycle()
    val isLocationBusy by viewModel.isLocationBusy.collectAsStateWithLifecycle()

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) viewModel.detectGpsAndWeather()
        else viewModel.showToast("Location permission denied")
    }

    val lat = profile?.latitude
    val lon = profile?.longitude
    val billingCount = emails.count {
        it.categoryKey in setOf("finance", "bills", "receipts") && it.verdict != "fake_spam"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("services_screen"),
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
                eyebrow = "Connected Utility Hub",
                title = "Services",
                subtitle = "Live GPS telemetry, weather, caregiver dispatch, and quick presets.",
            )
        }

        // GPS & Maps
        item {
            DechCard {
                DechSectionTitle(
                    title = "High-Accuracy GPS",
                    leading = { Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    trailing = {
                        if (profile?.accuracyMeters != null) {
                            DechBadge(label = "±${profile!!.accuracyMeters!!.toInt()} m", tone = "success")
                        }
                    },
                )
                Text(
                    text = if (lat != null && lon != null) {
                        "${profile?.city.orEmpty()} (${String.format(Locale.US, "%.4f, %.4f", lat, lon)})"
                    } else {
                        "No live GPS fix recorded yet."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DechPrimaryButton(
                        text = if (isLocationBusy) "Locating…" else "Refresh GPS",
                        enabled = !isLocationBusy,
                        onClick = {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("services_gps_button"),
                    )
                    if (lat != null && lon != null) {
                        DechSecondaryButton(
                            text = "Maps",
                            onClick = {
                                val uri = Uri.parse("geo:$lat,$lon?q=$lat,$lon")
                                val intent = Intent(Intent.ACTION_VIEW, uri)
                                runCatching { context.startActivity(intent) }
                                    .onFailure { viewModel.showToast("No maps app available") }
                            },
                            modifier = Modifier.testTag("open_maps_button"),
                        )
                    }
                }
            }
        }

        // Weather Telemetry
        item {
            DechCard {
                DechSectionTitle(
                    title = "Live Weather Telemetry",
                    leading = { Icon(Icons.Outlined.WbSunny, contentDescription = null, modifier = Modifier.size(20.dp)) },
                )
                if (liveWeather != null) {
                    val w = liveWeather!!
                    Text(
                        "${w.temperatureC.toInt()}°C · ${w.condition}",
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Feels like ${w.feelsLikeC?.toInt() ?: "--"}°C · Humidity ${w.humidityPct ?: "--"}% · Wind ${w.windKmh?.toInt() ?: "--"} km/h",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        "Tap Refresh GPS above to pull real-time Open-Meteo conditions for your coordinates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Billing shortcut
        item {
            DechCard {
                DechSectionTitle(
                    title = "Bills & Statements",
                    leading = { Icon(Icons.Outlined.MailOutline, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    trailing = { DechBadge(label = "$billingCount found", tone = "primary") },
                )
                Text(
                    "Review finance statements and due dates flagged inside your PIN-protected Email Vault.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                DechSecondaryButton(
                    text = "Open Email Vault",
                    onClick = { viewModel.navigate(TabKey.INBOX) },
                )
            }
        }

        // Quick reminder presets
        item {
            DechCard {
                DechSectionTitle(
                    title = "Quick Presets",
                    leading = { Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(20.dp)) },
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        DechSecondaryButton(
                            text = "Hydrate 11:00",
                            onClick = { viewModel.addReminder("Hydration & stretch break", TaskCategory.HEALTH, PriorityTier.IMPORTANT, "11:00") },
                            modifier = Modifier.weight(1f),
                        )
                        DechSecondaryButton(
                            text = "Bills 18:00",
                            onClick = { viewModel.addReminder("Check pending bills", TaskCategory.ADMIN, PriorityTier.ROUTINE, "18:00") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        DechSecondaryButton(
                            text = "Meds 20:00",
                            onClick = { viewModel.addReminder("Evening medication", TaskCategory.HEALTH, PriorityTier.CRITICAL, "20:00") },
                            modifier = Modifier.weight(1f),
                        )
                        DechSecondaryButton(
                            text = "Walk 17:30",
                            onClick = { viewModel.addReminder("Afternoon outdoor walk", TaskCategory.HEALTH, PriorityTier.ROUTINE, "17:30") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Trusted contacts check-in
        item {
            DechSectionTitle(
                title = "Caregiver Network (${contacts.size})",
                leading = { Icon(Icons.Outlined.SupportAgent, contentDescription = null, modifier = Modifier.size(20.dp)) },
            )
        }
        if (contacts.isEmpty()) {
            item {
                DechCard {
                    Text(
                        "Add a trusted caregiver or family contact in Settings to enable check-in dispatches.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    DechSecondaryButton(
                        text = "Open Settings",
                        onClick = { viewModel.navigate(TabKey.SETTINGS) },
                    )
                }
            }
        } else {
            items(contacts, key = { it.id }) { contact ->
                DechCard(contentPadding = 16.dp) {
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
                        DechSecondaryButton(
                            text = "Check In",
                            onClick = { viewModel.dispatchCaregiverCheckin(contact) },
                        )
                    }
                }
            }
        }
    }
}
