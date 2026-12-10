package com.anant.fitbuddy.ui.screens

import androidx.compose.ui.res.stringResource

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.anant.fitbuddy.ui.components.drawSantaHat
import com.anant.fitbuddy.ui.theme.isFestiveTheme
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anant.fitbuddy.R
import com.anant.fitbuddy.ui.components.Button
import com.anant.fitbuddy.ui.components.FilledTonalButton
import com.anant.fitbuddy.ui.components.IconButton
import com.anant.fitbuddy.ui.components.OutlinedButton
import com.anant.fitbuddy.ui.components.TextButton
import com.anant.fitbuddy.ui.theme.appShape
import com.anant.fitbuddy.util.SystemToast
import com.anant.fitbuddy.util.TelegramGroupLauncher
import kotlinx.coroutines.delay

private const val RAZORPAY_DONATION_URL = "https://rzp.io/rzp/fitbuddy"
private const val GITHUB_SPONSORS_URL = "https://github.com/sponsors/anantdark"
private const val UPI_PAYMENT_URI =
    "upi://pay?cu=INR&mc=5817&mode=19&pa=anantdark969817.rzp@rxairtel&" +
        "tn=Payment%20To%20Anantdark&tr=TaiXaWZZm9gukCqrv2"
internal const val DEVELOPER_EMAIL = "fitbuddy31@proton.me"
private const val UPI_QR_ASPECT_RATIO = 674f / 1644f
/** Tall enough for the region step (incl. Show donors) without scrolling. */
private const val DONATION_BODY_HEIGHT_FRACTION = 0.72f
private val DONATION_DIALOG_MAX_WIDTH = 560.dp
private val DONATION_BODY_MAX_HEIGHT = 640.dp
private val DONATION_HEART_COLORS = listOf(
    Color(0xFFE91E63),
    Color(0xFFFF5722),
    Color(0xFF9C27B0),
    Color(0xFF1976D2),
    Color(0xFF00897B),
    Color(0xFFFFA000),
)

private enum class DonationStep { REGION, INDIA, INTERNATIONAL, UPI }

internal fun initialDonationHeartColorIndex(): Int =
    (System.currentTimeMillis() % DONATION_HEART_COLORS.size).toInt()

internal fun nextDonationHeartColorIndex(current: Int): Int =
    (current + 1) % DONATION_HEART_COLORS.size

internal fun donationHeartColor(index: Int): Color =
    DONATION_HEART_COLORS[index.mod(DONATION_HEART_COLORS.size)]

@Composable
internal fun MainTopBarTelegramButton(
    onClick: () -> Unit,
    shimmer: Boolean = false,
    onShimmerFinished: () -> Unit = {},
) {
    IconButton(onClick = onClick) {
        TelegramTopBarIcon(
            shimmer = shimmer,
            onShimmerFinished = onShimmerFinished,
        )
    }
}

@Composable
internal fun MainTopBarActions(
    donationColor: Color,
    onDonate: () -> Unit,
    onSettings: () -> Unit,
    queuedCount: Int = 0,
    onQueue: () -> Unit = {},
) {
    if (queuedCount > 0) {
        IconButton(onClick = onQueue) {
            BadgedBox(badge = { Badge { Text(queuedCount.toString()) } }) {
                Icon(
                    imageVector = Icons.Filled.Queue,
                    contentDescription = stringResource(R.string.photo_queue_title),
                )
            }
        }
    } else {
        IconButton(onClick = onDonate) {
            val label = stringResource(R.string.donate_support_fitbuddy)
            if (isFestiveTheme()) {
                Canvas(Modifier.size(26.dp, 24.dp).semantics { contentDescription = label }) {
                    drawSantaHat(Offset.Zero, size)
                }
            } else {
                Icon(Icons.Filled.Favorite, contentDescription = label, tint = donationColor)
            }
        }
    }
    IconButton(onClick = onSettings) {
        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.donate_settings))
    }
}

@Composable
private fun TelegramTopBarIcon(
    shimmer: Boolean,
    onShimmerFinished: () -> Unit,
) {
    val shift = remember { Animatable(-0.4f) }
    val onFinished by rememberUpdatedState(onShimmerFinished)
    LaunchedEffect(shimmer) {
        if (!shimmer) return@LaunchedEffect
        delay(450)
        repeat(2) {
            shift.snapTo(-0.4f)
            shift.animateTo(
                targetValue = 1.4f,
                animationSpec = tween(durationMillis = 850, easing = LinearEasing),
            )
            delay(180)
        }
        onFinished()
    }
    Icon(
        painter = painterResource(R.drawable.ic_telegram),
        contentDescription = stringResource(R.string.donate_join_telegram_group),
        modifier = Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val t = shift.value
                if (t <= -0.35f || t >= 1.35f) return@drawWithContent
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.9f),
                            Color.Transparent,
                        ),
                        start = Offset(size.width * (t - 0.28f), 0f),
                        end = Offset(size.width * (t + 0.12f), size.height),
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
            },
    )
}

@Composable
internal fun TelegramJoinDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val hasTelegramClient = remember(context) {
        TelegramGroupLauncher.hasTelegramClient(context)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                painter = painterResource(R.drawable.ic_telegram),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
            )
        },
        title = { Text(stringResource(R.string.donate_join_the_telegram_group)) },
        text = {
            Text(
                stringResource(R.string.donate_come_hang_out_for_release_notes),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    openTelegramGroup(context)
                    onDismiss()
                },
            ) {
                Text(if (hasTelegramClient) stringResource(R.string.donate_open_in_telegram) else "Open in browser")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.donate_not_now))
            }
        },
    )
}

@Composable
internal fun DonationDialog(
    onDismiss: () -> Unit,
    onShowDonors: () -> Unit = {},
) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableStateOf(DonationStep.REGION) }
    var showQr by rememberSaveable { mutableStateOf(false) }
    val title = when (step) {
        DonationStep.REGION -> stringResource(R.string.donate_reminder_fuel_the_free_app)
        DonationStep.INDIA -> stringResource(R.string.donate_donate_india)
        DonationStep.INTERNATIONAL -> stringResource(R.string.donate_donate_internationally)
        DonationStep.UPI -> stringResource(R.string.donate_pay_with_upi)
    }
    val navigateBack = {
        step = when (step) {
            DonationStep.REGION -> DonationStep.REGION
            DonationStep.INDIA, DonationStep.INTERNATIONAL -> DonationStep.REGION
            DonationStep.UPI -> DonationStep.INDIA
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (step == DonationStep.REGION) onDismiss() else navigateBack()
        },
        modifier = donationDialogModifier(),
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            DonationDialogContent {
                when (step) {
                    DonationStep.REGION -> DonationRegionContent(
                        context = context,
                        onIndia = { step = DonationStep.INDIA },
                        onInternational = { step = DonationStep.INTERNATIONAL },
                        onShowDonors = onShowDonors,
                    )
                    DonationStep.INDIA -> IndiaDonationContent(
                        context = context,
                        onUpi = {
                            showQr = false
                            step = DonationStep.UPI
                        },
                    )
                    DonationStep.INTERNATIONAL -> InternationalDonationContent(context)
                    DonationStep.UPI -> UpiDonationContent(
                        context = context,
                        showQr = showQr,
                        onShowQr = { showQr = true },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            if (step == DonationStep.REGION) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.donate_close)) }
            } else {
                DonationNavigationActions(
                    onBack = navigateBack,
                    onClose = onDismiss,
                )
            }
        },
    )
}

@Composable
private fun DonationRegionContent(
    context: Context,
    onIndia: () -> Unit,
    onInternational: () -> Unit,
    onShowDonors: () -> Unit,
) {
    DonationInfoCard(
        icon = Icons.Filled.Favorite,
        text = stringResource(R.string.donate_fitbuddy_stays_free_and_open_source),
    )
    DonationSectionTitle(stringResource(R.string.donate_where))
    Button(
        onClick = onIndia,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Filled.LocationOn, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.donate_india_upi_or_card))
    }
    FilledTonalButton(
        onClick = onInternational,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Filled.Public, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.donate_international_github_sponsors))
    }
    HorizontalDivider()
    DonationSectionTitle(stringResource(R.string.donate_say_hi))
    Text(
        DEVELOPER_EMAIL,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
    )
    OutlinedButton(
        onClick = { copyDeveloperEmail(context) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Filled.ContentCopy, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.donate_copy_email))
    }
    OutlinedButton(
        onClick = onShowDonors,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Filled.Favorite, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.donate_show_donors))
    }
}

@Composable
private fun IndiaDonationContent(
    context: Context,
    onUpi: () -> Unit,
) {
    DonationInfoCard(
        icon = Icons.Filled.AccountBalanceWallet,
        text = stringResource(R.string.donate_upi_is_fastest_razorpay_works_if),
    )
    DonationSectionTitle(stringResource(R.string.donate_payment_method))
    Button(
        onClick = onUpi,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.donate_pay_with_upi))
    }
    OutlinedButton(
        onClick = { openRazorpayPaymentPage(context) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Filled.CreditCard, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.donate_pay_by_card_with_razorpay))
    }
    DonationPrivacyNote(
        stringResource(R.string.donate_payment_apps_open_only_when_choose_them),
    )
}

@Composable
private fun InternationalDonationContent(context: Context) {
    DonationInfoCard(
        icon = Icons.Filled.Public,
        text = stringResource(R.string.donate_github_sponsors_is_the_easiest_way),
    )
    DonationSectionTitle(stringResource(R.string.donate_international_payment))
    Button(
        onClick = { openGitHubSponsorsPage(context) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.donate_sponsor_on_github))
    }
    DonationPrivacyNote(
        stringResource(R.string.donate_github_opens_only_when_tap_fitbuddy_does),
    )
}

@Composable
private fun UpiDonationContent(
    context: Context,
    showQr: Boolean,
    onShowQr: () -> Unit,
) {
    DonationInfoCard(
        icon = Icons.Filled.AccountBalanceWallet,
        text = stringResource(R.string.donate_open_a_upi_app_on_this),
    )
    Button(
        onClick = { openUpiApp(context) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.donate_pay_with_upi_app))
    }
    OutlinedButton(
        onClick = onShowQr,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Filled.QrCode2, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.donate_show_upi_qr))
    }

    if (showQr) {
        HorizontalDivider()
        DonationSectionTitle(stringResource(R.string.donate_scan_another_device))
        Image(
            painter = painterResource(R.drawable.donation_upi_qr),
            contentDescription = stringResource(R.string.donate_upi_qr_code_for_supporting_fitbuddy),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(UPI_QR_ASPECT_RATIO)
                .clip(appShape(12.dp)),
        )
        Text(
            stringResource(R.string.donate_before_paying_verify_that_the_recipient),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DonationDialogContent(content: @Composable ColumnScope.() -> Unit) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * DONATION_BODY_HEIGHT_FRACTION)
        .dp
        .coerceAtMost(DONATION_BODY_MAX_HEIGHT)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun DonationInfoCard(
    icon: ImageVector,
    text: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = appShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun DonationSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun DonationPrivacyNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DonationNavigationActions(
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.backup_back)) }
        TextButton(onClick = onClose) { Text(stringResource(R.string.donate_close)) }
    }
}

private fun donationDialogModifier(): Modifier = Modifier
    .fillMaxWidth()
    .widthIn(max = DONATION_DIALOG_MAX_WIDTH)

private fun copyDeveloperEmail(context: Context) {
    copyToClipboard(
        context = context,
        label = context.getString(R.string.donate_fitbuddy_developer_email),
        text = DEVELOPER_EMAIL,
        confirmation = context.getString(R.string.donate_email_copied),
    )
}

private fun copyToClipboard(
    context: Context,
    label: String,
    text: String,
    confirmation: String,
) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    if (clipboard == null) {
        SystemToast.show(context, context.getString(R.string.donate_couldn_t_access_the_clipboard))
        return
    }
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    SystemToast.show(context, confirmation)
}

private fun openUpiApp(context: Context) {
    launchExternalIntent(
        context = context,
        intent = Intent(Intent.ACTION_VIEW, Uri.parse(UPI_PAYMENT_URI)),
        errorMessage = context.getString(R.string.donate_no_upi_app_found),
    )
}

private fun openRazorpayPaymentPage(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(RAZORPAY_DONATION_URL)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
    }
    launchExternalIntent(context, intent, context.getString(R.string.donate_couldn_t_open_payment_page))
}

private fun openGitHubSponsorsPage(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_SPONSORS_URL)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
    }
    launchExternalIntent(context, intent, context.getString(R.string.donate_couldn_t_open_github_sponsors))
}

private fun openTelegramGroup(context: Context) {
    runCatching { TelegramGroupLauncher.open(context) }
        .onFailure { SystemToast.show(context, context.getString(R.string.donate_couldn_t_open_telegram)) }
}

private fun launchExternalIntent(
    context: Context,
    intent: Intent,
    errorMessage: String,
) {
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { SystemToast.show(context, errorMessage) }
}
