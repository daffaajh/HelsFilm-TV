package com.anyfilm.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anyfilm.app.data.backend.BackendException
import com.anyfilm.app.data.backend.BillingStatusDto
import com.anyfilm.app.data.backend.SharedBackendClient
import com.anyfilm.app.theme.AppFontFamily
import com.anyfilm.app.theme.EditorialType
import com.anyfilm.app.theme.Graphite
import com.anyfilm.app.theme.LiveRed
import com.anyfilm.app.theme.Spacing
import com.anyfilm.app.theme.Success
import com.anyfilm.app.theme.TvCinemaCard
import com.anyfilm.app.theme.TvCinemaCardRaised
import com.anyfilm.app.theme.TvCinemaCrimson
import com.anyfilm.app.theme.TvCinemaCrimsonSoft
import com.anyfilm.app.theme.TvCinemaMuted
import com.anyfilm.app.theme.TvCinemaStroke
import com.anyfilm.app.theme.TvCinemaStrokeMed
import com.anyfilm.app.theme.TvFocusWhite
import com.anyfilm.app.ui.tv.tvClickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val DEFAULT_PLUS_BENEFITS = listOf(
    "Akses Android TV & STB",
    "QR Pairing & Pindah Perangkat",
    "Hingga 5 perangkat & 5 profil + PIN",
    "Sync riwayat & watchlist realtime",
    "Fitur Player Plus (multi-audio, boost & sleep timer)",
)

/**
 * Compact pill showing the account's current subscription tier:
 * Electric Blue `HELSFILM PLUS` (with optional remaining days) or neutral `FREE`.
 */
@Composable
fun PlanStatusBadge(
    isPlus: Boolean,
    daysLeft: Int = 0,
    showDays: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val pillShape = CircleShape
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(pillShape)
                .background(if (isPlus) TvCinemaCrimsonSoft else TvCinemaCardRaised)
                .border(
                    width = 1.dp,
                    color = if (isPlus) TvCinemaCrimson.copy(alpha = 0.7f) else TvCinemaStrokeMed,
                    shape = pillShape,
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isPlus) "HELSFILM PLUS" else "FREE",
                color = if (isPlus) TvCinemaCrimson else TvCinemaMuted,
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                letterSpacing = 1.sp,
                maxLines = 1,
            )
        }
        if (isPlus && showDays && daysLeft > 0) {
            Text(
                text = "Aktif · $daysLeft hari lagi",
                style = EditorialType.caption.copy(fontWeight = FontWeight.SemiBold),
                color = Success,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Obsidian Cinema modal for viewing HelsFilm Plus benefits and redeeming a
 * voucher code (`HELS-XXXX-XXXX`). Works on both mobile touch and TV D-pad.
 */
@Composable
fun PlanVoucherDialog(
    initialStatus: BillingStatusDto? = null,
    onDismiss: () -> Unit,
    onRedeemed: (BillingStatusDto) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var status by remember(initialStatus) { mutableStateOf(initialStatus) }
    var voucherCode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (SharedBackendClient.isLoggedIn) {
            try {
                val fresh = SharedBackendClient.billingStatus()
                status = fresh
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep initialStatus / fallback defaults if network fails.
            }
        }
    }

    val isPlus = status?.isPlus ?: SharedBackendClient.currentUser?.isPlus ?: false
    val daysLeft = status?.daysLeft ?: 0
    val planName = status?.planName?.takeIf { it.isNotBlank() } ?: "HelsFilm Plus"
    val priceText = formatPriceIdr(status?.priceIdr ?: 12000)
    val benefits = status?.benefits?.takeIf { it.isNotEmpty() } ?: DEFAULT_PLUS_BENEFITS

    fun submitVoucher() {
        if (busy) return
        val clean = voucherCode.trim().uppercase()
        if (clean.isEmpty()) {
            error = "Masukkan kode voucher terlebih dahulu."
            return
        }
        busy = true
        error = null
        successMessage = null
        scope.launch {
            try {
                val updated = SharedBackendClient.redeemVoucher(clean)
                status = updated
                voucherCode = ""
                successMessage = if (updated.daysLeft > 0) {
                    "HelsFilm Plus aktif! (${updated.daysLeft} hari lagi)"
                } else {
                    "HelsFilm Plus aktif!"
                }
                onRedeemed(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = when (e) {
                    is BackendException -> e.message?.takeIf { it.isNotBlank() } ?: "Kode voucher tidak valid."
                    else -> friendlyErrorMessage(e.message.orEmpty())
                }
            } finally {
                busy = false
            }
        }
    }

    val cardShape = RoundedCornerShape(12.dp)
    val buttonShape = RoundedCornerShape(10.dp)

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = TvCinemaCard,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PlanStatusBadge(isPlus = isPlus, daysLeft = daysLeft)
                Text(
                    text = planName,
                    style = EditorialType.headlineSm.copy(fontWeight = FontWeight.Black),
                    color = TvFocusWhite,
                )
                Text(
                    text = "$priceText / bulan",
                    style = EditorialType.bodySm.copy(fontWeight = FontWeight.Bold),
                    color = TvCinemaCrimson,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                // Benefits list
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(TvCinemaCardRaised)
                        .border(1.dp, TvCinemaStroke, cardShape)
                        .padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    benefits.forEach { benefit ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(TvCinemaCrimson),
                            )
                            Text(
                                text = benefit,
                                style = EditorialType.bodySm,
                                color = TvFocusWhite,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Download offline tetap bebas untuk semua plan.",
                        style = EditorialType.caption,
                        color = TvCinemaMuted,
                    )
                }

                Spacer(Modifier.height(Spacing.md))

                Text(
                    text = "Masukkan Kode Voucher",
                    style = EditorialType.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = TvFocusWhite,
                )
                Spacer(Modifier.height(Spacing.xs))
                OutlinedTextField(
                    value = voucherCode,
                    onValueChange = { voucherCode = it.uppercase().take(32) },
                    placeholder = { Text("HELS-XXXX-XXXX", style = EditorialType.bodySm, color = TvCinemaMuted) },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TvFocusWhite,
                        unfocusedTextColor = TvFocusWhite,
                        disabledTextColor = TvCinemaMuted,
                        focusedBorderColor = TvCinemaCrimson,
                        unfocusedBorderColor = Graphite,
                        cursorColor = TvCinemaCrimson,
                    ),
                )

                if (busy) {
                    Spacer(Modifier.height(Spacing.sm))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = TvCinemaCrimson,
                        trackColor = TvCinemaStroke,
                    )
                }

                val msgSuccess = successMessage
                if (msgSuccess != null) {
                    Spacer(Modifier.height(Spacing.sm))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Success.copy(alpha = 0.14f))
                            .border(1.dp, Success.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = msgSuccess,
                            style = EditorialType.caption.copy(fontWeight = FontWeight.Bold),
                            color = Success,
                        )
                    }
                }

                val msgError = error
                if (msgError != null) {
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        text = msgError,
                        style = EditorialType.caption,
                        color = LiveRed,
                    )
                }

                Spacer(Modifier.height(Spacing.md))

                val canSubmit = !busy && voucherCode.isNotBlank()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(buttonShape)
                        .background(if (canSubmit) TvCinemaCrimson else Graphite)
                        .tvClickable(
                            enabled = canSubmit,
                            shape = buttonShape,
                            focusScale = 1.03f,
                            glowColor = TvFocusWhite,
                            role = Role.Button,
                            onClickLabel = "Aktifkan Voucher",
                            onClick = { submitVoucher() },
                        )
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (busy) "Mengaktifkan…" else "Aktifkan Voucher",
                        style = EditorialType.button.copy(fontWeight = FontWeight.Bold),
                        color = if (canSubmit) TvFocusWhite else TvCinemaMuted,
                    )
                }
            }
        },
        confirmButton = {
            Text(
                text = "Tutup",
                style = EditorialType.button,
                color = TvCinemaMuted,
                modifier = Modifier
                    .tvClickable(enabled = !busy, focusScale = 1.06f, glowColor = TvFocusWhite) { onDismiss() }
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            )
        },
    )
}

private fun formatPriceIdr(amount: Int): String {
    val digits = amount.coerceAtLeast(0).toString()
    val formatted = digits.reversed().chunked(3).joinToString(".").reversed()
    return "Rp $formatted"
}
