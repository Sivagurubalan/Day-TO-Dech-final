package com.example.ui.screens

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.EmailCategoryKey
import com.example.data.EmailMessage
import com.example.data.EmailRule
import com.example.data.GmailSyncState
import com.example.ui.components.DechBadge
import com.example.ui.components.DechCard
import com.example.ui.components.DechChip
import com.example.ui.components.DechPrimaryButton
import com.example.ui.components.DechSecondaryButton
import com.example.ui.components.DechSectionTitle
import com.example.ui.theme.CatAdmin
import com.example.ui.theme.CatChores
import com.example.ui.theme.CatFocus
import com.example.ui.theme.CatHealth
import com.example.ui.theme.CatSocial
import com.example.ui.theme.CatWork
import com.example.ui.theme.DechCritical
import com.example.ui.theme.DechWarning
import com.example.ui.theme.MonoFontFamily
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

fun emailCategoryColor(category: EmailCategoryKey): Color = when (category) {
    EmailCategoryKey.IMPORTANT -> CatHealth
    EmailCategoryKey.URGENT -> Color(0xFFEF4444)
    EmailCategoryKey.WORK -> CatWork
    EmailCategoryKey.PERSONAL -> CatFocus
    EmailCategoryKey.EDUCATION -> CatChores
    EmailCategoryKey.FINANCE -> CatAdmin
    EmailCategoryKey.BILLS -> Color(0xFFF97316)
    EmailCategoryKey.SHOPPING -> Color(0xFF8B5CF6)
    EmailCategoryKey.SHIPPING -> Color(0xFFA855F7)
    EmailCategoryKey.TRAVEL -> Color(0xFF0EA5E9)
    EmailCategoryKey.PROMOTIONS -> DechWarning
    EmailCategoryKey.SOCIAL -> Color(0xFFEC4899)
    EmailCategoryKey.NEWSLETTERS -> Color(0xFF6366F1)
    EmailCategoryKey.TECHNOLOGY -> Color(0xFF06B6D4)
    EmailCategoryKey.JOBS -> Color(0xFF10B981)
    EmailCategoryKey.GOVERNMENT -> Color(0xFF64748B)
    EmailCategoryKey.SECURITY -> DechCritical
    EmailCategoryKey.SUBSCRIPTIONS -> Color(0xFF14B8A6)
    EmailCategoryKey.EVENTS -> Color(0xFFF59E0B)
    EmailCategoryKey.RECEIPTS -> Color(0xFF84CC16)
    EmailCategoryKey.SPAM -> Color(0xFFB91C1C)
    EmailCategoryKey.NEEDS_REVIEW -> Color(0xFFEAB308)
    EmailCategoryKey.OTHER -> Color(0xFF71717A)
}

fun emailCategoryIcon(category: EmailCategoryKey): ImageVector = when (category) {
    EmailCategoryKey.IMPORTANT -> Icons.Outlined.PriorityHigh
    EmailCategoryKey.URGENT -> Icons.Outlined.Notifications
    EmailCategoryKey.WORK -> Icons.Outlined.WorkOutline
    EmailCategoryKey.PERSONAL -> Icons.Outlined.PersonOutline
    EmailCategoryKey.EDUCATION -> Icons.Outlined.School
    EmailCategoryKey.FINANCE -> Icons.Outlined.AccountBalance
    EmailCategoryKey.BILLS -> Icons.Outlined.ReceiptLong
    EmailCategoryKey.SHOPPING -> Icons.Outlined.ShoppingBag
    EmailCategoryKey.SHIPPING -> Icons.Outlined.LocalShipping
    EmailCategoryKey.TRAVEL -> Icons.Outlined.FlightTakeoff
    EmailCategoryKey.PROMOTIONS -> Icons.Outlined.LocalOffer
    EmailCategoryKey.SOCIAL -> Icons.Outlined.Forum
    EmailCategoryKey.NEWSLETTERS -> Icons.Outlined.Newspaper
    EmailCategoryKey.TECHNOLOGY -> Icons.Outlined.Code
    EmailCategoryKey.JOBS -> Icons.Outlined.WorkOutline
    EmailCategoryKey.GOVERNMENT -> Icons.Outlined.AccountBalance
    EmailCategoryKey.SECURITY -> Icons.Outlined.Security
    EmailCategoryKey.SUBSCRIPTIONS -> Icons.Outlined.Autorenew
    EmailCategoryKey.EVENTS -> Icons.Outlined.Event
    EmailCategoryKey.RECEIPTS -> Icons.Outlined.ReceiptLong
    EmailCategoryKey.SPAM -> Icons.Outlined.Report
    EmailCategoryKey.NEEDS_REVIEW -> Icons.Outlined.HelpOutline
    EmailCategoryKey.OTHER -> Icons.Outlined.Inbox
}

@Composable
fun GmailVerifyGate(
    defaultEmail: String?,
    onConfirmVerified: (enteredEmail: String, verifiedGoogleEmail: String) -> Pair<Boolean, String>,
    contentPadding: PaddingValues = PaddingValues(bottom = 104.dp),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var emailInput by remember(defaultEmail) { mutableStateOf(defaultEmail.orEmpty()) }
    var isVerifying by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val authUser = try {
        Firebase.auth.currentUser
    } catch (_: IllegalStateException) {
        null
    }
    val signedInVerifiedEmail = authUser?.email?.takeIf { authUser.isEmailVerified }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(bottom = contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DechCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = "Verify Gmail",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Text("Verify Your Gmail", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Enter your Gmail address and verify ownership with Google to unlock 23-category automated email sorting, custom rules, and Gmail API label sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = emailInput,
                    onValueChange = {
                        emailInput = it
                        errorMessage = null
                    },
                    label = { Text("Gmail address") },
                    placeholder = { Text("you@gmail.com") },
                    leadingIcon = { Icon(Icons.Outlined.MailOutline, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { msg -> { Text(msg) } },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gmail_verify_input"),
                )

                if (!signedInVerifiedEmail.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Google verified: $signedInVerifiedEmail",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                DechPrimaryButton(
                    text = if (isVerifying) "Verifying…" else "Verify & Continue",
                    enabled = !isVerifying && emailInput.trim().contains("@"),
                    onClick = {
                        val entered = emailInput.trim().lowercase()
                        if (!entered.contains("@") || !entered.contains(".")) {
                            errorMessage = "Enter a valid Gmail address."
                            return@DechPrimaryButton
                        }
                        if (!signedInVerifiedEmail.isNullOrBlank() && entered == signedInVerifiedEmail.lowercase()) {
                            val (ok, msg) = onConfirmVerified(entered, signedInVerifiedEmail)
                            if (!ok) errorMessage = msg
                            return@DechPrimaryButton
                        }

                        val activity = context.findActivity() ?: run {
                            errorMessage = "Unable to open Google verification from this screen."
                            return@DechPrimaryButton
                        }
                        val clientId = resolveDefaultWebClientId(context) ?: run {
                            errorMessage = "Google verification configuration missing (add google-services.json)."
                            return@DechPrimaryButton
                        }
                        isVerifying = true
                        errorMessage = null
                        val option = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                        scope.launch {
                            try {
                                val cred = credentialManager.getCredential(activity, request).credential
                                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                                    val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                                    val verifiedEmail = googleCred.id.trim().lowercase()
                                    val (ok, msg) = onConfirmVerified(entered, verifiedEmail)
                                    if (!ok) errorMessage = msg
                                } else {
                                    errorMessage = "Could not verify Google account identity."
                                }
                            } catch (_: GetCredentialCancellationException) {
                                errorMessage = "Verification cancelled."
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.w("GmailVerify", "Google verification failed", e)
                                errorMessage = e.localizedMessage ?: "Google verification failed. Try again."
                            } finally {
                                isVerifying = false
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gmail_verify_button"),
                )

                if (isVerifying) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }
        }
    }
}

@Composable
fun CategoryBreakdownDashboard(
    emails: List<EmailMessage>,
    selectedCategoryKey: String,
    onSelectCategory: (String) -> Unit,
) {
    val total = emails.size.coerceAtLeast(1)
    val counts = remember(emails) {
        EmailCategoryKey.entries.associateWith { cat ->
            emails.count { EmailCategoryKey.fromKey(it.categoryKey) == cat }
        }
    }

    DechCard(contentPadding = 16.dp) {
        DechSectionTitle(
            title = "22+1 AI Email Categories",
            trailing = {
                Text(
                    text = "${emails.size} sorted",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )

        if (emails.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                EmailCategoryKey.entries.forEach { cat ->
                    val c = counts[cat] ?: 0
                    if (c > 0) {
                        Box(
                            modifier = Modifier
                                .weight(c.toFloat() / total.toFloat())
                                .fillMaxSize()
                                .background(emailCategoryColor(cat)),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Compact horizontally scrollable grid of all 15 category cards (3 rows x 5 cols layout via chunks)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EmailCategoryKey.entries.forEach { cat ->
                    val count = counts[cat] ?: 0
                    val isSelected = selectedCategoryKey == cat.key
                    val accent = emailCategoryColor(cat)

                    Surface(
                        modifier = Modifier
                            .width(126.dp)
                            .heightIn(min = 68.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectCategory(if (isSelected) "all" else cat.key) }
                            .testTag("email_cat_card_${cat.key}"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.outline,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = emailCategoryIcon(cat),
                                    contentDescription = cat.label,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmailRowCard(
    email: EmailMessage,
    onClick: () -> Unit,
    onToggleImportant: () -> Unit,
) {
    val category = EmailCategoryKey.fromKey(email.categoryKey)
    val catColor = emailCategoryColor(category)
    val isSpam = email.verdict == "fake_spam" || category == EmailCategoryKey.SPAM
    val tone = when {
        isSpam -> "critical"
        email.verdict == "suspicious" -> "warning"
        email.important -> "primary"
        else -> "neutral"
    }
    DechCard(
        modifier = Modifier.clickable(onClick = onClick),
        tone = if (isSpam) "critical" else if (email.verdict == "suspicious") "warning" else "default",
        contentPadding = 16.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(catColor),
                )
                DechBadge(label = category.label, tone = tone)
                if (email.needsReply && !isSpam) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Reply,
                        contentDescription = "Needs reply",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
                if (email.gmailLabelApplied) {
                    Icon(
                        Icons.Outlined.Label,
                        contentDescription = "Gmail label applied",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            IconButton(onClick = onToggleImportant) {
                Icon(
                    imageVector = if (email.important) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (email.important) "Unstar email" else "Star email",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Text(
            text = email.subject,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (email.read) FontWeight.Normal else FontWeight.Bold,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${email.sender} · ${email.receivedAt.orEmpty()} · Trust ${email.trustScore}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = email.summary ?: email.snippet,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun EmailComposerDialog(
    onDismiss: () -> Unit,
    onAnalyze: (String, String, String) -> Unit,
) {
    var sender by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                Text("Analyze & Categorize")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sender,
                    onValueChange = { sender = it },
                    label = { Text("Sender email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Email body") },
                    minLines = 4,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            DechPrimaryButton(
                text = "Analyze",
                enabled = subject.isNotBlank() || body.isNotBlank(),
                onClick = { onAnalyze(sender, subject, body) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun EmailDetailDialog(
    email: EmailMessage,
    threadSummary: String? = null,
    onDismiss: () -> Unit,
    onToggleRead: () -> Unit,
    onToggleImportant: () -> Unit,
    onToggleSpam: () -> Unit,
    onDelete: () -> Unit,
    onChangeCategory: ((EmailCategoryKey) -> Unit)? = null,
    onChangePriority: ((com.example.data.EmailPriorityLevel) -> Unit)? = null,
    onSummarizeThread: (() -> Unit)? = null,
    onGenerateDraft: ((guidance: String, onReady: (String) -> Unit) -> Unit)? = null,
    onSendApprovedReply: ((body: String, onDone: (Boolean) -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    val currentCategory = EmailCategoryKey.fromKey(email.categoryKey)
    val isSpam = email.verdict == "fake_spam" || currentCategory == EmailCategoryKey.SPAM
    var draftText by remember(email.id, email.suggestedReply) { mutableStateOf(email.suggestedReply.orEmpty()) }
    var isDrafting by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var showReplyEditor by remember(email.id) { mutableStateOf(email.needsReply && !email.suggestedReply.isNullOrBlank()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(email.subject, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(email.sender, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!email.recipients.isNullOrBlank()) {
                    Text("To: ${email.recipients}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!email.cc.isNullOrBlank()) {
                    Text("CC: ${email.cc}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DechBadge(label = email.verdict, tone = if (isSpam) "critical" else if (email.verdict == "suspicious") "warning" else "success")
                    DechBadge(label = "${email.priority} · ${email.trustScore}% trust · ${email.confidence}% conf", tone = "neutral")
                    if (email.needsReply) DechBadge(label = "Needs My Response", tone = "warning")
                    if (email.gmailLabelApplied) DechBadge(label = "AI ORGANISATION Labeled", tone = "success")
                }
                if (email.secondaryCategories.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Also tagged:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        email.secondaryCategories.forEach { k ->
                            DechBadge(label = EmailCategoryKey.fromKey(k).label, tone = "neutral")
                        }
                    }
                }
                if (email.attachmentNames.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(
                            "Attachments (read-only metadata): ${email.attachmentNames.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (onChangePriority != null) {
                    Text("Priority Level", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val activeP = com.example.data.EmailPriorityLevel.fromKey(email.priorityLevel)
                        com.example.data.EmailPriorityLevel.entries.forEach { lvl ->
                            DechChip(
                                label = lvl.label,
                                selected = activeP == lvl,
                                onClick = { onChangePriority(lvl) },
                            )
                        }
                    }
                }
                if (onChangeCategory != null) {
                    Text(
                        "Move Category (learns sender preference for your account)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        EmailCategoryKey.entries.forEach { cat ->
                            DechChip(
                                label = cat.label,
                                selected = currentCategory == cat,
                                dotColor = emailCategoryColor(cat),
                                onClick = { onChangeCategory(cat) },
                            )
                        }
                    }
                }
                if (!email.summary.isNullOrBlank()) {
                    Text("AI Summary: ${email.summary}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                }
                if (!threadSummary.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "Thread Summary: $threadSummary",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                if (!email.replyReason.isNullOrBlank() && email.needsReply) {
                    Text("Why reply needed: ${email.replyReason}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (!email.recommendedAction.isNullOrBlank()) {
                    Text("Next step: ${email.recommendedAction}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!email.gmailUrl.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(email.gmailUrl)),
                                    )
                                }
                            },
                        ) { Text("Open in Gmail") }
                    }
                    if (onSummarizeThread != null && !email.threadId.isNullOrBlank()) {
                        TextButton(onClick = onSummarizeThread) { Text("Summarize Thread") }
                    }
                    if (onGenerateDraft != null && !isSpam) {
                        TextButton(
                            onClick = {
                                showReplyEditor = true
                                isDrafting = true
                                onGenerateDraft("") { draft ->
                                    draftText = draft
                                    isDrafting = false
                                }
                            },
                        ) { Text(if (isDrafting) "Drafting…" else "Draft AI Reply") }
                    }
                }
                if (showReplyEditor && onSendApprovedReply != null) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        label = { Text("Review & edit reply before sending") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DechPrimaryButton(
                        text = if (isSending) "Sending…" else "Approve & Send Reply",
                        enabled = draftText.isNotBlank() && !isSending,
                        onClick = {
                            isSending = true
                            onSendApprovedReply(draftText) { ok ->
                                isSending = false
                                if (ok) showReplyEditor = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(email.body, style = MaterialTheme.typography.bodyMedium)
                if (email.spamSignals.isNotEmpty()) {
                    Text(
                        "Signals: ${email.spamSignals.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    IconButton(onClick = onToggleRead) {
                        Icon(Icons.Outlined.MarkEmailRead, contentDescription = "Toggle read")
                    }
                    IconButton(onClick = onToggleImportant) {
                        Icon(
                            if (email.important) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Toggle important",
                        )
                    }
                    IconButton(onClick = onToggleSpam) {
                        Icon(Icons.Outlined.Report, contentDescription = if (isSpam) "Mark authentic" else "Mark spam")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete email")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun CustomRulesDialog(
    rules: List<EmailRule>,
    learnedCount: Int,
    onAddRule: (keyword: String, matchField: String, category: EmailCategoryKey) -> Unit,
    onDeleteRule: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var keyword by remember { mutableStateOf("") }
    var target by remember { mutableStateOf(EmailCategoryKey.WORK) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Categorization Rules") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Learned preferences: $learnedCount sender domain${if (learnedCount == 1) "" else "s"} automatically saved from your manual moves.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text("Keyword or sender domain") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EmailCategoryKey.entries.forEach { cat ->
                        DechChip(
                            label = cat.label,
                            selected = target == cat,
                            dotColor = emailCategoryColor(cat),
                            onClick = { target = cat },
                        )
                    }
                }
                DechPrimaryButton(
                    text = "Add Rule",
                    enabled = keyword.isNotBlank(),
                    onClick = {
                        onAddRule(keyword, "any", target)
                        keyword = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (rules.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    rules.forEach { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("\"${r.keyword}\"", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "→ ${r.targetCategory.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onDeleteRule(r.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove rule")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

@Composable
fun GmailApiConnectDialog(
    syncState: GmailSyncState,
    onSyncWithToken: (String) -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    var tokenInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gmail API OAuth Sync") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DechBadge(
                    label = if (syncState.connected) "Connected" else "OAuth Token Needed",
                    tone = if (syncState.connected) "success" else "warning",
                )
                Text(
                    syncState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "To read live inbox messages and automatically apply Dech/* labels using the official Gmail REST API (without deleting any message), authorize scope gmail.modify in Google Cloud OAuth and provide your short-lived Bearer access token. Tokens stay in memory only and are never saved to Firestore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("OAuth 2.0 Access Token (ya29.…)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (syncState.connected) {
                    DechSecondaryButton(
                        text = "Disconnect & Revoke",
                        onClick = {
                            onDisconnect()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            DechPrimaryButton(
                text = "Sync & Label",
                enabled = tokenInput.trim().length >= 20,
                onClick = {
                    onSyncWithToken(tokenInput.trim())
                    tokenInput = ""
                    onDismiss()
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
