package com.anyfilm.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anyfilm.app.data.AppStorage
import com.anyfilm.app.data.Notifications
import com.anyfilm.app.data.Provider
import com.anyfilm.app.data.RealtimeEvent
import com.anyfilm.app.data.RealtimeHub
import com.anyfilm.app.data.SyncService
import com.anyfilm.app.data.WatchHistory
import com.anyfilm.app.data.backend.AppUpdateInfo
import com.anyfilm.app.data.backend.BillingStatusDto
import com.anyfilm.app.data.backend.ProfileDto
import com.anyfilm.app.data.backend.SharedBackendClient
import com.anyfilm.app.data.download.DownloadStorageManager
import com.anyfilm.app.data.download.DownloadStore
import com.anyfilm.app.data.download.PlatformFiles
import com.anyfilm.app.data.download.StorageOption
import com.anyfilm.app.data.network.DOH_PROVIDER_STORAGE_KEY
import com.anyfilm.app.data.network.DohProvider
import com.anyfilm.app.data.network.dnsProviders
import com.anyfilm.app.data.provider.DEFAULT_REGION
import com.anyfilm.app.data.provider.REGION_STORAGE_KEY
import com.anyfilm.app.data.provider.appliedMovieBoxRegion
import com.anyfilm.app.theme.EditorialType
import com.anyfilm.app.theme.LiveRed
import com.anyfilm.app.theme.Slate
import com.anyfilm.app.data.backend.devicePlatform
import com.anyfilm.app.data.backend.deviceSupportsTv
import com.anyfilm.app.ui.tv.TvProfileScreen
import com.anyfilm.app.ui.tv.isTvUi
import com.anyfilm.app.ui.tv.tvClickable
import com.anyfilm.app.theme.Spacing
import com.anyfilm.app.theme.Success
import com.anyfilm.app.theme.TvCinemaCard
import com.anyfilm.app.theme.TvCinemaCardRaised
import com.anyfilm.app.theme.TvCinemaCrimson
import com.anyfilm.app.theme.TvCinemaCrimsonSoft
import com.anyfilm.app.theme.TvCinemaGlassLight
import com.anyfilm.app.theme.TvCinemaInk
import com.anyfilm.app.theme.TvCinemaMuted
import com.anyfilm.app.theme.TvCinemaStroke
import com.anyfilm.app.theme.TvCinemaStrokeMed
import com.anyfilm.app.theme.TvCinemaSurface
import com.anyfilm.app.theme.TvFocusWhite
import com.anyfilm.app.ui.components.ChoicePill
import com.anyfilm.app.ui.components.DarkPill
import com.anyfilm.app.ui.components.PairingDialog
import com.anyfilm.app.ui.components.PlanStatusBadge
import com.anyfilm.app.ui.components.PlanVoucherDialog
import com.anyfilm.app.ui.components.friendlyErrorMessage
import com.anyfilm.app.ui.formatBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Preferences live in AppStorage (NSUserDefaults on iOS) so they survive
// restarts. Region and DNS keys come from the code that reads them, so the
// picker and its consumer can never drift apart.
private const val KEY_PROVIDER = "pref_active_provider"
private const val KEY_SMART_DOWNLOADS_WIFI = "pref_smart_downloads_wifi"

/** Version of this build, compared with the backend's latest version. */
private const val CURRENT_APP_VERSION = "1.04.01"

/** Platform string stored for devices registered by this app. */
private val DEVICE_PLATFORM: String get() = devicePlatform()

/** APNs token kept by Notifications so it can be re-sent after login. */
private const val APNS_TOKEN_KEY = "apns_token"

/** One selectable preference: the persisted value plus its Indonesian label. */
private data class PrefOption(val value: String, val label: String)

private val ProviderChoices = listOf(
    PrefOption(Provider.MovieBox.name, "Film & Serial"),
    PrefOption(Provider.AniFam.name, "Anime"),
)

private val RegionChoices = listOf(
    PrefOption(DEFAULT_REGION, "Indonesia (ID)"),
    PrefOption("SG", "Singapura (SG)"),
    PrefOption("US", "Amerika Serikat (US)"),
    PrefOption("JP", "Jepang (JP)"),
)

private val DnsChoices = dnsProviders.map { provider ->
    PrefOption(provider.name, if (provider == DohProvider.Off) "Nonaktif" else provider.label)
}

/**
 * Profile hub, top to bottom: account (login form while signed out, only the
 * Gmail address while signed in - tapping it opens [AccountScreen]), then
 * Riwayat, Region & DNS, Player, Info Penyimpanan, Notifikasi and Tentang
 * Aplikasi. Every section uses the small black uppercase label + hairline.
 *
 * TV gets its own 10-foot layout ([TvProfileScreen]) instead of this phone
 * page. Pairing is never initiated from a phone: it lives in [AccountScreen]
 * under PERANGKAT and only scans the QR shown on the TV.
 */
@Composable
fun ProfileScreen(
    onOpenDownloads: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (isTvUi()) {
        TvProfileScreen(modifier = modifier, onOpenDownloads = onOpenDownloads)
        return
    }
    var loggedIn by remember { mutableStateOf(SharedBackendClient.isLoggedIn) }
    var accountEmail by remember { mutableStateOf(SharedBackendClient.currentUser?.email.orEmpty()) }
    var showAccount by remember { mutableStateOf(false) }
    var quickPairOpen by remember { mutableStateOf(false) }
    var billingStatus by remember { mutableStateOf<BillingStatusDto?>(null) }
    var planDialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(loggedIn) {
        if (!loggedIn) {
            billingStatus = null
            return@LaunchedEffect
        }
        billingStatus = try {
            SharedBackendClient.billingStatus()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            billingStatus
        }
    }

    val isPlus = billingStatus?.isPlus ?: SharedBackendClient.currentUser?.isPlus ?: false
    val daysLeft = billingStatus?.daysLeft ?: 0

    LaunchedEffect(Unit) { DownloadStore.load() }
    val entries = DownloadStore.entries
    val active = DownloadStore.active
    val totalBytes = entries.sumOf { it.sizeBytes }
    val history = WatchHistory.entries
    var confirmClearDownloads by remember { mutableStateOf(false) }

    var freeBytes by remember { mutableStateOf(-1L) }
    var storageOptions by remember { mutableStateOf(emptyList<StorageOption>()) }
    var activeStorageId by remember { mutableStateOf("") }
    var storageRefreshKey by remember { mutableStateOf(0) }
    var smartDownloadsEnabled by remember {
        mutableStateOf(AppStorage.getString(KEY_SMART_DOWNLOADS_WIFI) == "1")
    }
    LaunchedEffect(entries.size, active.size, storageRefreshKey) {
        if (DownloadStorageManager.isSupported) {
            storageOptions = runCatching { DownloadStorageManager.listOptions() }.getOrDefault(emptyList())
            activeStorageId = runCatching { DownloadStorageManager.selectedId() }.getOrDefault("")
        }
        freeBytes = runCatching { PlatformFiles.freeSpace() }.getOrDefault(-1L)
    }

    var permissionStatus by remember { mutableStateOf("Memeriksa…") }
    var permissionChecks by remember { mutableStateOf(0) }
    LaunchedEffect(permissionChecks) {
        Notifications.authorizationStatus { permissionStatus = it }
        if (permissionChecks > 0) {
            // The iOS prompt answers asynchronously: re-read a few times
            // instead of guessing one delay after "Minta izin" was tapped.
            repeat(5) {
                delay(600)
                Notifications.authorizationStatus { permissionStatus = it }
            }
        }
    }

    // Keep the top account row in step with login/logout from any screen
    // (in-app form, account page, session-revoked pushed from another device).
    LaunchedEffect(Unit) {
        while (true) {
            val nowLoggedIn = SharedBackendClient.isLoggedIn
            val email = SharedBackendClient.currentUser?.email.orEmpty()
            if (nowLoggedIn != loggedIn) loggedIn = nowLoggedIn
            if (email != accountEmail) accountEmail = email
            if (!nowLoggedIn) showAccount = false
            delay(500)
        }
    }
    LaunchedEffect(RealtimeHub.lastEvent) {
        val event = RealtimeHub.lastEvent ?: return@LaunchedEffect
        if (event.type == RealtimeEvent.Type.SessionRevoked) {
            loggedIn = SharedBackendClient.isLoggedIn
            accountEmail = SharedBackendClient.currentUser?.email.orEmpty()
            showAccount = false
        }
    }

    if (showAccount && loggedIn) {
        AccountScreen(
            email = accountEmail,
            billingStatus = billingStatus,
            onOpenPlanDialog = { planDialogOpen = true },
            onBack = { showAccount = false },
            onLoggedOut = {
                loggedIn = SharedBackendClient.isLoggedIn
                accountEmail = SharedBackendClient.currentUser?.email.orEmpty()
                billingStatus = null
                showAccount = false
            },
            modifier = modifier,
        )
        if (planDialogOpen) {
            PlanVoucherDialog(
                initialStatus = billingStatus,
                onDismiss = { planDialogOpen = false },
                onRedeemed = { updated -> billingStatus = updated },
            )
        }
        return
    }

    Column(
        modifier
            .fillMaxSize()
            .background(TvCinemaSurface)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TvCinemaInk)
                .padding(horizontal = Spacing.lg, vertical = Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TvCinemaCrimson),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "HF",
                    style = EditorialType.headlineSm.copy(fontWeight = FontWeight.Black, fontSize = 18.sp),
                    color = TvFocusWhite,
                )
            }
            Spacer(Modifier.width(Spacing.md))
            Column {
                Text(
                    text = "HELSFILM",
                    style = EditorialType.headlineMd.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp),
                    color = TvFocusWhite,
                )
                Text("Streaming untuk Android", style = EditorialType.caption, color = TvCinemaMuted)
            }
        }
        HorizontalDivider(color = TvCinemaStroke)

        // ── Akun & Hubungkan TV ────────────────────────────────────────────
        if (!loggedIn) {
            LoginForm(
                onLoggedIn = {
                    loggedIn = SharedBackendClient.isLoggedIn
                    accountEmail = SharedBackendClient.currentUser?.email.orEmpty()
                },
            )
        } else {
            val cardShape = RoundedCornerShape(14.dp)
            Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
                // Account card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(TvCinemaCard)
                        .border(1.dp, TvCinemaStroke, cardShape)
                        .tvClickable(shape = cardShape, focusScale = 1.01f, onClickLabel = "Buka halaman akun") { showAccount = true }
                        .padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val initial = accountEmail.firstOrNull()?.uppercaseChar()?.toString() ?: "A"
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(TvCinemaCardRaised)
                            .border(1.dp, TvCinemaStrokeMed, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = initial,
                            style = EditorialType.headlineSm.copy(fontWeight = FontWeight.Bold),
                            color = TvFocusWhite,
                        )
                    }
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = accountEmail.ifBlank { "Akun tanpa email" },
                            style = EditorialType.bodySm.copy(fontWeight = FontWeight.Bold),
                            color = TvFocusWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        PlanStatusBadge(isPlus = isPlus, daysLeft = daysLeft)
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (RealtimeHub.lastEvent != null) Success else Slate),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Kelola akun & perangkat",
                                style = EditorialType.caption,
                                color = TvCinemaMuted,
                            )
                        }
                    }
                    Text("›", style = EditorialType.headlineSm, color = TvCinemaMuted)
                }

                Spacer(Modifier.height(Spacing.sm))

                // Prominent "Beli Plan / Aktifkan Voucher" card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(if (isPlus) TvCinemaCard else TvCinemaCrimsonSoft)
                        .border(
                            1.dp,
                            if (isPlus) TvCinemaStrokeMed else TvCinemaCrimson.copy(alpha = 0.65f),
                            cardShape,
                        )
                        .tvClickable(shape = cardShape, focusScale = 1.01f, onClickLabel = "Beli Plan atau Aktifkan Voucher") {
                            planDialogOpen = true
                        }
                        .padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isPlus) TvCinemaCrimsonSoft else TvCinemaCrimson)
                            .border(1.dp, TvCinemaCrimson.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+",
                            style = EditorialType.headlineSm.copy(fontWeight = FontWeight.Black),
                            color = if (isPlus) TvCinemaCrimson else TvFocusWhite,
                        )
                    }
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Beli Plan / Aktifkan Voucher",
                            style = EditorialType.bodySm.copy(fontWeight = FontWeight.Bold),
                            color = TvFocusWhite,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isPlus && daysLeft > 0) {
                                "HelsFilm Plus · Aktif $daysLeft hari lagi · Perpanjang voucher"
                            } else {
                                "HelsFilm Plus · Rp 12.000 / bulan · Masukkan kode voucher"
                            },
                            style = EditorialType.caption,
                            color = TvCinemaMuted,
                        )
                    }
                    Text("›", style = EditorialType.headlineSm, color = TvCinemaCrimson)
                }

                Spacer(Modifier.height(Spacing.sm))

                // Prominent quick-access "Hubungkan TV (Scan QR)" card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(TvCinemaCrimsonSoft)
                        .border(1.dp, TvCinemaCrimson.copy(alpha = 0.55f), cardShape)
                        .tvClickable(shape = cardShape, focusScale = 1.01f, onClickLabel = "Hubungkan TV") { quickPairOpen = true }
                        .padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TvCinemaCrimson),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "TV",
                            style = EditorialType.caption.copy(fontWeight = FontWeight.Black),
                            color = TvFocusWhite,
                        )
                    }
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Hubungkan TV (Scan QR)",
                            style = EditorialType.bodySm.copy(fontWeight = FontWeight.Bold),
                            color = TvFocusWhite,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Scan QR di layar Android TV untuk masuk otomatis",
                            style = EditorialType.caption,
                            color = TvCinemaMuted,
                        )
                    }
                    Text("›", style = EditorialType.headlineSm, color = TvCinemaCrimson)
                }

                Spacer(Modifier.height(Spacing.md))

                // Multi-Profile + Optional 4-Digit PIN card
                ViewerProfilesCard()
            }
        }

        UpdateNotice()

        // ── Riwayat ────────────────────────────────────────────────────────
        SmallSectionLabel("Riwayat")
        SettingRow("Lanjutkan menonton", "${history.size} judul")
        history.take(3).forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = EditorialType.bodySm.copy(fontWeight = FontWeight.SemiBold),
                        color = TvFocusWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.episodeLabel} · ${item.positionLabel}",
                        style = EditorialType.caption,
                        color = TvCinemaMuted,
                    )
                }
                Text(
                    text = "✕",
                    style = EditorialType.bodySm,
                    color = TvCinemaMuted,
                    modifier = Modifier
                        .tvClickable(focusScale = 1.15f) { WatchHistory.remove(item.key) }
                        .padding(horizontal = Spacing.xs, vertical = Spacing.sm),
                )
            }
            HorizontalDivider(color = TvCinemaStroke)
        }
        if (history.isNotEmpty()) {
            ActionRow("Hapus riwayat") { WatchHistory.clear() }
        }

        // ── Region & DNS ───────────────────────────────────────────────────
        SmallSectionLabel("Region & DNS")
        ChoiceSetting(
            label = "Region",
            storageKey = REGION_STORAGE_KEY,
            options = RegionChoices,
            default = DEFAULT_REGION,
            note = { selected ->
                if (selected != appliedMovieBoxRegion) "Berlaku setelah app dibuka ulang." else null
            },
        )
        ChoiceSetting(
            label = "DNS provider",
            storageKey = DOH_PROVIDER_STORAGE_KEY,
            options = DnsChoices,
            default = DohProvider.Cloudflare.name,
        )

        // ── Player ─────────────────────────────────────────────────────────
        SmallSectionLabel("Player")
        ChoiceSetting(
            label = "Provider aktif",
            storageKey = KEY_PROVIDER,
            options = ProviderChoices,
            default = Provider.MovieBox.name,
            note = {
                "Disimpan untuk fitur berikutnya; pencarian dan pemutaran saat ini " +
                    "tetap memilih sumber otomatis per judul."
            },
        )
        SettingRow("Pemutar", "Media3 ExoPlayer")
        SettingRow("Pindah perangkat", "Perangkat online · dukungan TV")

        // ── Kelola Memori ──────────────────────────────────────────────────
        if (DownloadStorageManager.isSupported) {
            SmallSectionLabel("Kelola Memori")
            StorageManagerSection(
                options = storageOptions,
                selectedId = activeStorageId,
                onRefresh = { storageRefreshKey += 1 },
                onSelect = { option ->
                    if (DownloadStorageManager.select(option.id)) {
                        activeStorageId = DownloadStorageManager.selectedId()
                        storageRefreshKey += 1
                    }
                },
            )
        }

        // ── Info Penyimpanan ───────────────────────────────────────────────
        SmallSectionLabel("Info Penyimpanan")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvClickable(focusScale = 1.01f, onClickLabel = "Smart Downloads Wi-Fi") {
                    if (!isPlus) {
                        planDialogOpen = true
                    } else {
                        val next = !smartDownloadsEnabled
                        smartDownloadsEnabled = next
                        AppStorage.putString(KEY_SMART_DOWNLOADS_WIFI, if (next) "1" else "0")
                    }
                }
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Smart Downloads (Wi-Fi)",
                    style = EditorialType.bodySm.copy(fontWeight = FontWeight.SemiBold),
                    color = TvFocusWhite,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (isPlus) {
                        "Otomatis unduh episode berikutnya saat di Wi-Fi"
                    } else {
                        "Khusus HelsFilm Plus · Unduh episode berikutnya di Wi-Fi"
                    },
                    style = EditorialType.caption,
                    color = TvCinemaMuted,
                )
            }
            Spacer(Modifier.width(Spacing.md))
            val activeSmart = isPlus && smartDownloadsEnabled
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (activeSmart) Color(0xFF2563EB).copy(alpha = 0.22f) else TvCinemaCardRaised)
                    .border(
                        1.dp,
                        if (activeSmart) Color(0xFF3B82F6) else TvCinemaStrokeMed,
                        CircleShape,
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = when {
                        !isPlus -> "PLUS"
                        activeSmart -> "AKTIF"
                        else -> "MATI"
                    },
                    style = EditorialType.caption.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                    color = if (activeSmart) Color(0xFF60A5FA) else TvCinemaMuted,
                )
            }
        }
        HorizontalDivider(color = TvCinemaStroke)
        SettingRow("Download tersimpan", "${entries.size} judul · ${formatBytes(totalBytes)}")
        if (active.isNotEmpty()) {
            SettingRow("Unduhan berjalan", "${active.size} aktif")
        }
        SettingRow(
            "Ruang bebas",
            if (freeBytes >= 0) formatBytes(freeBytes) else "Tidak tersedia",
        )
        ActionRow("Buka Downloads", onClick = onOpenDownloads)
        ActionRow(
            label = "Hapus semua download",
            enabled = entries.isNotEmpty() || active.isNotEmpty(),
        ) { confirmClearDownloads = true }

        // ── Notifikasi ─────────────────────────────────────────────────────
        SmallSectionLabel("Notifikasi")
        SettingRow("Status izin", permissionStatus)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            DarkPill("Minta izin") {
                Notifications.requestPermission()
                permissionStatus = "Memeriksa…"
                permissionChecks += 1
            }
            DarkPill("Kirim test") {
                Notifications.notify("HelsFilm TV", "Notifikasi uji dari halaman Profil.")
            }
        }
        if (permissionStatus == "Ditolak") {
            Text(
                text = "Izinkan lewat Pengaturan Android → Aplikasi → HelsFilm TV → Notifikasi.",
                style = EditorialType.caption,
                color = TvCinemaMuted,
                modifier = Modifier
                    .padding(horizontal = Spacing.lg)
                    .padding(bottom = Spacing.lg),
            )
        }
        HorizontalDivider(color = TvCinemaStroke)

        // ── Tentang Aplikasi ───────────────────────────────────────────────
        SmallSectionLabel("Tentang Aplikasi")
        SettingRow("Versi", CURRENT_APP_VERSION)
        SettingRow("Minimum Android", "8.0")
        SettingRow("Dibuat dengan", "Compose Multiplatform")

        Spacer(Modifier.height(Spacing.xxl))
    }

    if (quickPairOpen) {
        PairingDialog(
            isTv = false,
            onDismiss = { quickPairOpen = false },
            onPaired = { quickPairOpen = false },
        )
    }

    if (planDialogOpen) {
        PlanVoucherDialog(
            initialStatus = billingStatus,
            onDismiss = { planDialogOpen = false },
            onRedeemed = { updated -> billingStatus = updated },
        )
    }

    if (confirmClearDownloads) {
        AlertDialog(
            onDismissRequest = { confirmClearDownloads = false },
            containerColor = TvCinemaCard,
            title = { Text("Hapus semua download?", style = EditorialType.headlineSm, color = TvFocusWhite) },
            text = {
                Text(
                    text = buildString {
                        append(
                            "Semua file offline (${entries.size} judul · ${formatBytes(totalBytes)}) " +
                                "akan dihapus dari perangkat.",
                        )
                        if (active.isNotEmpty()) append(" Unduhan yang sedang berjalan juga dibatalkan.")
                        append(" Tindakan ini tidak bisa dibatalkan.")
                    },
                    style = EditorialType.bodySm,
                    color = TvCinemaMuted,
                )
            },
            confirmButton = {
                Text(
                    text = "Hapus semua",
                    style = EditorialType.button,
                    color = LiveRed,
                    modifier = Modifier
                        .tvClickable(focusScale = 1.06f) {
                            DownloadStore.active.toList().forEach { it.cancel() }
                            DownloadStore.entries.toList().forEach { DownloadStore.delete(it) }
                            confirmClearDownloads = false
                        }
                        .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                )
            },
            dismissButton = {
                Text(
                    text = "Batal",
                    style = EditorialType.button,
                    color = TvCinemaMuted,
                    modifier = Modifier
                        .tvClickable(focusScale = 1.06f) { confirmClearDownloads = false }
                        .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                )
            },
        )
    }
}

/**
 * Signed-out account block: login with any email or register with a plain
 * @gmail.com address. A successful login starts sync + realtime immediately
 * (the shell only watches the login flag).
 */
@Composable
private fun LoginForm(onLoggedIn: () -> Unit) {
    val scope = rememberCoroutineScope()
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var authBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    /** The token may have arrived while signed out; after login the device can register it. */
    suspend fun resendApnsToken() {
        val token = AppStorage.getString(APNS_TOKEN_KEY)?.trim().orEmpty()
        if (token.isEmpty()) return
        try {
            SharedBackendClient.registerPushToken(token)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            println("[Profile] registerPushToken failed: ${error.message}")
        }
    }

    fun submitAuth(register: Boolean) {
        if (authBusy) return
        val email = emailInput.trim()
        if (email.isEmpty() || passwordInput.isEmpty()) {
            authError = "Email dan password wajib diisi."
            return
        }
        scope.launch {
            authBusy = true
            authError = null
            try {
                if (register) {
                    SharedBackendClient.register(email, passwordInput)
                } else {
                    SharedBackendClient.login(email, passwordInput)
                }
                emailInput = ""
                passwordInput = ""
                SyncService.start()
                RealtimeHub.start()
                resendApnsToken()
                onLoggedIn()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                authError = error.message ?: ""
            } finally {
                authBusy = false
            }
        }
    }

    val cardShape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
            .clip(cardShape)
            .background(TvCinemaCard)
            .border(1.dp, TvCinemaStroke, cardShape)
            .padding(Spacing.md),
    ) {
        Text(
            text = "Masuk untuk menyinkronkan riwayat, watchlist, dan perangkat.",
            style = EditorialType.bodySm,
            color = TvCinemaMuted,
        )
        Spacer(Modifier.height(Spacing.lg))
        AccountTextField(
            value = emailInput,
            onValueChange = { emailInput = it },
            placeholder = "Email",
            keyboardType = KeyboardType.Email,
        )
        Spacer(Modifier.height(Spacing.md))
        AccountTextField(
            value = passwordInput,
            onValueChange = { passwordInput = it },
            placeholder = "Password",
            password = true,
            keyboardType = KeyboardType.Password,
        )
        Spacer(Modifier.height(Spacing.lg))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            DarkPill(if (authBusy) "Memproses…" else "Masuk") {
                if (!authBusy) submitAuth(register = false)
            }
            DarkPill("Daftar") {
                if (!authBusy) submitAuth(register = true)
            }
        }
        if (authBusy) {
            Spacer(Modifier.height(Spacing.md))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(Spacing.xxs),
                color = TvCinemaCrimson,
                trackColor = TvCinemaStroke,
            )
        }
        val error = authError
        if (error != null) {
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = friendlyErrorMessage(error),
                style = EditorialType.caption,
                color = LiveRed,
            )
        }
    }
}

// ── Halaman akun (dibuka dengan mengetuk alamat Gmail) ──────────────────

/** One row of the account device list, reduced to what the account page shows. */
private data class AccountDevice(
    val id: String,
    val name: String,
    val platform: String,
    val online: Boolean,
    val supportsTv: Boolean = false,
    val activeTitle: String? = null,
)

/**
 * Account page: active-device rename, every device of the account with
 * presence + per-device logout, change password, and the session actions
 * (keluar, keluar semua perangkat, hapus akun).
 */
@Composable
private fun AccountScreen(
    email: String,
    billingStatus: BillingStatusDto? = null,
    onOpenPlanDialog: () -> Unit = {},
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()

    var accountEmail by remember { mutableStateOf(email.ifBlank { SharedBackendClient.currentUser?.email.orEmpty() }) }
    var currentDeviceId by remember { mutableStateOf(SharedBackendClient.currentDevice?.id) }
    var deviceName by remember { mutableStateOf(SharedBackendClient.currentDevice?.name.orEmpty()) }

    var accountBusy by remember { mutableStateOf(false) }
    var accountError by remember { mutableStateOf<String?>(null) }
    var devicesLoading by remember { mutableStateOf(false) }
    var devicesError by remember { mutableStateOf<String?>(null) }
    var devices by remember { mutableStateOf(emptyList<AccountDevice>()) }
    var refreshKey by remember { mutableStateOf(0) }
    var confirmDeleteAccount by remember { mutableStateOf(false) }
    var pairDialogOpen by remember { mutableStateOf(false) }
    var remoteTarget by remember { mutableStateOf<AccountDevice?>(null) }

    var currentPasswordInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var passwordBusy by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var passwordNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(RealtimeHub.lastEvent) {
        val event = RealtimeHub.lastEvent ?: return@LaunchedEffect
        if (event.type == RealtimeEvent.Type.SessionRevoked) {
            SyncService.stop()
            RealtimeHub.stop()
            onLoggedOut()
        }
    }

    fun syncAccountState() {
        accountEmail = SharedBackendClient.currentUser?.email.orEmpty()
        currentDeviceId = SharedBackendClient.currentDevice?.id
        deviceName = SharedBackendClient.currentDevice?.name.orEmpty()
    }

    fun startBackendServices() {
        SyncService.start()
        RealtimeHub.start()
    }

    fun stopBackendServices() {
        SyncService.stop()
        RealtimeHub.stop()
        RealtimeHub.lastEvent = null
    }

    suspend fun resendApnsToken() {
        val token = AppStorage.getString(APNS_TOKEN_KEY)?.trim().orEmpty()
        if (token.isEmpty()) return
        try {
            SharedBackendClient.registerPushToken(token)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            println("[Profile] registerPushToken failed: ${error.message}")
        }
    }

    fun runAccountAction(action: suspend () -> Unit) {
        if (accountBusy) return
        scope.launch {
            accountBusy = true
            accountError = null
            try {
                action()
                syncAccountState()
                if (SharedBackendClient.isLoggedIn) {
                    startBackendServices()
                    resendApnsToken()
                    refreshKey += 1
                } else {
                    // Signed out (logout/logout-all/delete): tear the session
                    // down instead of leaving sync and realtime running.
                    stopBackendServices()
                    devices = emptyList()
                    devicesError = null
                    onLoggedOut()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                accountError = error.message ?: ""
            } finally {
                accountBusy = false
            }
        }
    }

    fun submitPasswordChange() {
        if (passwordBusy) return
        val current = currentPasswordInput
        val new = newPasswordInput
        val validation = when {
            current.isEmpty() -> "Password lama wajib diisi."
            new.length < 6 -> "Password baru minimal 6 karakter."
            new != confirmPasswordInput -> "Konfirmasi password tidak sama."
            else -> null
        }
        if (validation != null) {
            passwordError = validation
            passwordNotice = null
            return
        }
        scope.launch {
            passwordBusy = true
            passwordError = null
            passwordNotice = null
            try {
                SharedBackendClient.changePassword(current, new)
                currentPasswordInput = ""
                newPasswordInput = ""
                confirmPasswordInput = ""
                passwordNotice = "Password berhasil diubah."
                syncAccountState()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                passwordError = error.message ?: ""
            } finally {
                passwordBusy = false
            }
        }
    }

    // Device list refreshes when an action completes and every 10s while the
    // page is open, so online/offline presence follows the heartbeat.
    LaunchedEffect(refreshKey) {
        if (!SharedBackendClient.isLoggedIn) return@LaunchedEffect
        if (devices.isEmpty()) devicesLoading = true
        devicesError = null
        try {
            devices = SharedBackendClient.listDevices().mapNotNull { device ->
                val id = device.id.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                AccountDevice(
                    id = id,
                    name = device.name.ifBlank { "Perangkat" },
                    platform = device.platform,
                    online = device.online,
                    supportsTv = device.supportsTv,
                    activeTitle = device.activeTitle,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            devicesError = error.message ?: ""
        }
        devicesLoading = false
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000)
            refreshKey += 1
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(TvCinemaSurface)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TvCinemaInk)
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "‹ Kembali",
                style = EditorialType.bodySm.copy(fontWeight = FontWeight.SemiBold),
                color = TvFocusWhite,
                modifier = Modifier
                    .tvClickable(focusScale = 1.04f, onClick = onBack)
                    .padding(vertical = Spacing.xs),
            )
        }
        HorizontalDivider(color = TvCinemaStroke)

        Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.lg)) {
            Text("AKUN", style = EditorialType.labelBlack, color = TvCinemaCrimson)
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = accountEmail.ifBlank { "Akun tanpa email" },
                style = EditorialType.headlineMd.copy(fontWeight = FontWeight.Bold),
                color = TvFocusWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Spacing.sm))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                PlanStatusBadge(
                    isPlus = billingStatus?.isPlus ?: SharedBackendClient.currentUser?.isPlus ?: false,
                    daysLeft = billingStatus?.daysLeft ?: 0,
                )
                Spacer(Modifier.weight(1f))
                DarkPill("Plan & Voucher") { onOpenPlanDialog() }
            }
        }
        HorizontalDivider(color = TvCinemaStroke)

        val deviceId = currentDeviceId
        Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
            Text("Nama perangkat aktif", style = EditorialType.caption, color = TvCinemaMuted)
            Spacer(Modifier.height(Spacing.xs))
            AccountTextField(
                value = deviceName,
                onValueChange = { deviceName = it },
                placeholder = "Android",
            )
            Spacer(Modifier.height(Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (deviceId == null) {
                    DarkPill("Daftarkan perangkat") {
                        if (!accountBusy) {
                            runAccountAction {
                                SharedBackendClient.registerDevice(
                                    deviceName.trim().ifBlank { "Android" },
                                    DEVICE_PLATFORM,
                                    supportsTv = deviceSupportsTv(),
                                )
                            }
                        }
                    }
                } else {
                    DarkPill("Simpan nama") {
                        if (!accountBusy) {
                            val name = deviceName.trim()
                            if (name.isEmpty()) {
                                accountError = "Nama perangkat tidak boleh kosong."
                            } else {
                                runAccountAction { SharedBackendClient.renameDevice(deviceId, name) }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = TvCinemaStroke)

        Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
            Text("PERANGKAT", style = EditorialType.labelBlack, color = TvFocusWhite)
            Spacer(Modifier.height(Spacing.sm))
            // Pairing is TV-initiated: the phone only scans the QR shown on the
            // TV to attach that TV to this account.
            val pairCardShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(pairCardShape)
                    .background(TvCinemaCrimsonSoft)
                    .border(1.dp, TvCinemaCrimson.copy(alpha = 0.55f), pairCardShape)
                    .tvClickable(shape = pairCardShape, focusScale = 1.02f, onClickLabel = "Hubungkan TV") { pairDialogOpen = true }
                    .padding(horizontal = Spacing.md, vertical = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Hubungkan TV (Scan QR)",
                        style = EditorialType.bodySm.copy(fontWeight = FontWeight.Bold),
                        color = TvFocusWhite,
                    )
                    Spacer(Modifier.height(Spacing.xxs))
                    Text(
                        text = "Scan QR yang tampil di layar TV untuk menghubungkan TV ke akun ini.",
                        style = EditorialType.caption,
                        color = TvCinemaMuted,
                    )
                }
                Spacer(Modifier.width(Spacing.sm))
                Text("›", style = EditorialType.headlineSm, color = TvCinemaCrimson)
            }
            Spacer(Modifier.height(Spacing.md))
            if (devicesLoading && devices.isEmpty()) {
                Text("Memuat perangkat…", style = EditorialType.caption, color = TvCinemaMuted)
            }
            val listError = devicesError
            if (listError != null) {
                Text(
                    text = friendlyErrorMessage(listError),
                    style = EditorialType.caption,
                    color = LiveRed,
                )
            }
            if (!devicesLoading && listError == null && devices.isEmpty()) {
                Text(
                    text = "Belum ada perangkat terdaftar.",
                    style = EditorialType.caption,
                    color = TvCinemaMuted,
                )
            }
            devices.forEach { device ->
                Spacer(Modifier.height(Spacing.sm))
                val isCurrent = device.id == deviceId
                val isOnlineTv = !isCurrent && device.online &&
                    (device.supportsTv || device.platform.contains("tv", ignoreCase = true))
                AccountDeviceRow(
                    device = device,
                    isCurrent = isCurrent,
                    onRemoteClick = if (isOnlineTv) {
                        { remoteTarget = device }
                    } else {
                        null
                    },
                    onLogout = if (isCurrent) null else {
                        {
                            if (!accountBusy) {
                                runAccountAction { SharedBackendClient.logoutDevice(device.id) }
                            }
                        }
                    },
                )
            }
        }
        HorizontalDivider(color = TvCinemaStroke)

        Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
            Text("UBAH PASSWORD", style = EditorialType.labelBlack, color = TvFocusWhite)
            Spacer(Modifier.height(Spacing.sm))
            AccountTextField(
                value = currentPasswordInput,
                onValueChange = { currentPasswordInput = it },
                placeholder = "Password lama",
                password = true,
                keyboardType = KeyboardType.Password,
            )
            Spacer(Modifier.height(Spacing.md))
            AccountTextField(
                value = newPasswordInput,
                onValueChange = { newPasswordInput = it },
                placeholder = "Password baru (min. 6 karakter)",
                password = true,
                keyboardType = KeyboardType.Password,
            )
            Spacer(Modifier.height(Spacing.md))
            AccountTextField(
                value = confirmPasswordInput,
                onValueChange = { confirmPasswordInput = it },
                placeholder = "Konfirmasi password baru",
                password = true,
                keyboardType = KeyboardType.Password,
            )
            Spacer(Modifier.height(Spacing.lg))
            DarkPill(if (passwordBusy) "Menyimpan…" else "Simpan") {
                if (!passwordBusy) submitPasswordChange()
            }
            if (passwordBusy) {
                Spacer(Modifier.height(Spacing.md))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(Spacing.xxs),
                    color = TvCinemaCrimson,
                    trackColor = TvCinemaStroke,
                )
            }
            val changeError = passwordError
            if (changeError != null) {
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = friendlyErrorMessage(changeError),
                    style = EditorialType.caption,
                    color = LiveRed,
                )
            }
            val changeNotice = passwordNotice
            if (changeNotice != null) {
                Spacer(Modifier.height(Spacing.sm))
                Text(text = changeNotice, style = EditorialType.caption, color = Success)
            }
        }
        HorizontalDivider(color = TvCinemaStroke)

        SmallSectionLabel("Sesi")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            DarkPill("Keluar") {
                if (!accountBusy) runAccountAction { SharedBackendClient.logout() }
            }
            DarkPill("Keluar semua perangkat") {
                if (!accountBusy) runAccountAction { SharedBackendClient.logoutAll() }
            }
            DarkPill("Hapus akun") {
                if (!accountBusy) confirmDeleteAccount = true
            }
        }
        if (accountBusy) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(Spacing.xxs),
                color = TvCinemaCrimson,
                trackColor = TvCinemaStroke,
            )
        }
        val actionError = accountError
        if (actionError != null) {
            Text(
                text = friendlyErrorMessage(actionError),
                style = EditorialType.caption,
                color = LiveRed,
                modifier = Modifier
                    .padding(horizontal = Spacing.lg)
                    .padding(bottom = Spacing.md),
            )
        }
        HorizontalDivider(color = TvCinemaStroke)

        SettingRow("Server backend", SharedBackendClient.baseUrl)
        Spacer(Modifier.height(Spacing.xxl))
    }

    if (pairDialogOpen) {
        PairingDialog(
            isTv = false,
            onDismiss = { pairDialogOpen = false },
            onPaired = {
                pairDialogOpen = false
                refreshKey += 1
            },
        )
    }

    remoteTarget?.let { target ->
        MiniRemoteTvDialog(
            device = target,
            onDismiss = { remoteTarget = null },
        )
    }

    if (confirmDeleteAccount) {
        AlertDialog(
            onDismissRequest = { if (!accountBusy) confirmDeleteAccount = false },
            containerColor = TvCinemaCard,
            title = {
                Text("Hapus akun?", style = EditorialType.headlineSm, color = TvFocusWhite)
            },
            text = {
                Text(
                    text = "Akun ${accountEmail.ifBlank { "ini" }} beserta perangkat, riwayat, " +
                        "dan watchlist di server akan dihapus permanen. Tindakan ini tidak bisa dibatalkan.",
                    style = EditorialType.bodySm,
                    color = TvCinemaMuted,
                )
            },
            confirmButton = {
                Text(
                    text = "Hapus akun",
                    style = EditorialType.button,
                    color = LiveRed,
                    modifier = Modifier
                        .tvClickable(focusScale = 1.06f) {
                            confirmDeleteAccount = false
                            runAccountAction { SharedBackendClient.deleteAccount() }
                        }
                        .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                )
            },
            dismissButton = {
                Text(
                    text = "Batal",
                    style = EditorialType.button,
                    color = TvCinemaMuted,
                    modifier = Modifier
                        .tvClickable(focusScale = 1.06f) { confirmDeleteAccount = false }
                        .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                )
            },
        )
    }
}

/**
 * Selectable preference stored in AppStorage under [storageKey].
 */
@Composable
private fun ChoiceSetting(
    label: String,
    storageKey: String,
    options: List<PrefOption>,
    default: String,
    note: ((selected: String) -> String?)? = null,
) {
    val initial = remember(storageKey) {
        AppStorage.getString(storageKey)
            ?.takeIf { saved -> options.any { it.value == saved } }
            ?: default
    }
    var selected by remember(storageKey) { mutableStateOf(initial) }
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
            Text(label, style = EditorialType.bodySm.copy(fontWeight = FontWeight.SemiBold), color = TvFocusWhite)
            Spacer(Modifier.height(Spacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                options.forEach { option ->
                    ChoicePill(
                        text = option.label,
                        selected = option.value == selected,
                        onClick = {
                            selected = option.value
                            AppStorage.putString(storageKey, option.value)
                        },
                    )
                }
            }
            val noteText = note?.invoke(selected)
            if (noteText != null) {
                Spacer(Modifier.height(Spacing.sm))
                Text(text = noteText, style = EditorialType.caption, color = TvCinemaMuted)
            }
        }
        HorizontalDivider(color = TvCinemaStroke)
    }
}

/** One row of label + value; long values truncate instead of wrapping. */
@Composable
private fun SettingRow(label: String, value: String) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = EditorialType.bodySm.copy(fontWeight = FontWeight.SemiBold), color = TvFocusWhite)
            Spacer(Modifier.width(Spacing.lg))
            Text(
                text = value,
                style = EditorialType.bodySm,
                color = TvCinemaMuted,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(color = TvCinemaStroke)
    }
}

/** Tappable navigation row with a chevron; dims when disabled. */
@Composable
private fun ActionRow(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvClickable(enabled = enabled, focusScale = 1.01f, onClick = onClick)
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = EditorialType.bodySm.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) TvFocusWhite else Slate,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "›",
                style = EditorialType.headlineSm,
                color = if (enabled) TvCinemaMuted else Slate,
            )
        }
        HorizontalDivider(color = TvCinemaStroke)
    }
}

/** Sub-section label with crimson accent bar. */
@Composable
private fun SmallSectionLabel(title: String) {
    Column(Modifier.padding(horizontal = Spacing.lg)) {
        Spacer(Modifier.height(Spacing.xl))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(TvCinemaCrimson),
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(
                text = title.uppercase(),
                style = EditorialType.labelBlack,
                color = TvFocusWhite,
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        HorizontalDivider(color = TvCinemaStroke)
    }
}

/**
 * Version notice from the backend.
 */
@Composable
private fun UpdateNotice() {
    var updateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    LaunchedEffect(Unit) {
        updateInfo = try {
            SharedBackendClient.getUpdateInfo()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
    val info = updateInfo ?: return
    if (info.latestVersion.isBlank() || info.latestVersion == CURRENT_APP_VERSION) return
    Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
        Text(
            text = "Update tersedia: v${info.latestVersion}",
            style = EditorialType.bodySm.copy(fontWeight = FontWeight.Bold),
            color = TvCinemaCrimson,
        )
        if (info.message.isNotBlank()) {
            Spacer(Modifier.height(Spacing.xxs))
            Text(info.message, style = EditorialType.caption, color = TvCinemaMuted)
        }
        if (info.url.isNotBlank()) {
            Spacer(Modifier.height(Spacing.xxs))
            Text(info.url, style = EditorialType.caption, color = TvCinemaMuted)
        }
    }
    HorizontalDivider(color = TvCinemaStroke)
}

/** Paired device card with online dot, TV/HP platform badge, activeTitle, Remote TV, and per-device logout. */
@Composable
private fun AccountDeviceRow(
    device: AccountDevice,
    isCurrent: Boolean,
    onRemoteClick: (() -> Unit)? = null,
    onLogout: (() -> Unit)?,
) {
    val isTvDevice = device.platform.contains("tv", ignoreCase = true) || device.supportsTv
    val cardShape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(TvCinemaCard)
            .border(1.dp, TvCinemaStroke, cardShape)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (device.online) Success else Slate),
        )
        Spacer(Modifier.width(Spacing.sm))
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = device.name.ifBlank { "Perangkat" },
                    style = EditorialType.bodySm.copy(fontWeight = FontWeight.SemiBold),
                    color = TvFocusWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (isTvDevice) TvCinemaCrimsonSoft else TvCinemaGlassLight)
                        .border(
                            1.dp,
                            if (isTvDevice) TvCinemaCrimson.copy(alpha = 0.5f) else TvCinemaStroke,
                            RoundedCornerShape(5.dp),
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = if (isTvDevice) "TV" else "HP",
                        style = EditorialType.caption.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = if (isTvDevice) TvCinemaCrimson else TvFocusWhite,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildString {
                    if (isCurrent) append("Perangkat ini · ")
                    append(if (device.online) "Online" else "Offline")
                },
                style = EditorialType.caption,
                color = if (device.online) Success else TvCinemaMuted,
            )
            if (!device.activeTitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Sedang memutar: ${device.activeTitle}",
                    style = EditorialType.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xFF3B82F6),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onRemoteClick != null) {
            Spacer(Modifier.width(Spacing.sm))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF2563EB).copy(alpha = 0.18f))
                    .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .tvClickable(focusScale = 1.06f, onClick = onRemoteClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Remote TV",
                    style = EditorialType.caption.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF60A5FA),
                )
            }
        }
        if (onLogout != null) {
            Spacer(Modifier.width(Spacing.sm))
            Text(
                text = "Keluar",
                style = EditorialType.button,
                color = LiveRed,
                modifier = Modifier
                    .tvClickable(focusScale = 1.08f, onClick = onLogout)
                    .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
            )
        }
    }
}

/** Sleek Mini Remote TV dialog for controlling playback on an online paired TV. */
@Composable
private fun MiniRemoteTvDialog(
    device: AccountDevice,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    fun send(label: String, command: String, deltaMs: Long = 0L) {
        if (sending) return
        scope.launch {
            sending = true
            feedback = "Mengirim $label…"
            try {
                val ok = SharedBackendClient.sendRemoteCommand(device.id, command, deltaMs)
                feedback = if (ok) "Perintah \"$label\" terkirim ✓" else "TV tidak merespons perintah."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                feedback = friendlyErrorMessage(e.message.orEmpty())
            } finally {
                sending = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TvCinemaCard,
        title = {
            Column {
                Text(
                    text = "REMOTE TV",
                    style = EditorialType.labelBlack,
                    color = Color(0xFF3B82F6),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = device.name,
                    style = EditorialType.headlineSm.copy(fontWeight = FontWeight.Bold),
                    color = TvFocusWhite,
                )
                if (!device.activeTitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Sedang memutar: ${device.activeTitle}",
                        style = EditorialType.caption,
                        color = Color(0xFF60A5FA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    RemoteActionTile(
                        label = "-10s",
                        enabled = !sending,
                        modifier = Modifier.weight(1f),
                    ) { send("-10s", "seek_delta", -10_000L) }
                    RemoteActionTile(
                        label = "Play / Pause",
                        emphasized = true,
                        enabled = !sending,
                        modifier = Modifier.weight(1.4f),
                    ) { send("Play / Pause", "toggle") }
                    RemoteActionTile(
                        label = "+10s",
                        enabled = !sending,
                        modifier = Modifier.weight(1f),
                    ) { send("+10s", "seek_delta", 10_000L) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    RemoteActionTile(
                        label = "‹ Prev Ep",
                        enabled = !sending,
                        modifier = Modifier.weight(1f),
                    ) { send("Prev Ep", "prev_ep") }
                    RemoteActionTile(
                        label = "Next Ep ›",
                        enabled = !sending,
                        modifier = Modifier.weight(1f),
                    ) { send("Next Ep", "next_ep") }
                }
                feedback?.let { msg ->
                    Text(
                        text = msg,
                        style = EditorialType.caption,
                        color = if (msg.contains("✓")) Success else TvCinemaMuted,
                    )
                }
            }
        },
        confirmButton = {
            Text(
                text = "Tutup",
                style = EditorialType.button,
                color = TvFocusWhite,
                modifier = Modifier
                    .tvClickable(focusScale = 1.06f, onClick = onDismiss)
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            )
        },
    )
}

@Composable
private fun RemoteActionTile(
    label: String,
    enabled: Boolean,
    emphasized: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(if (emphasized) Color(0xFF2563EB) else TvCinemaCardRaised)
            .border(
                1.dp,
                if (emphasized) Color(0xFF60A5FA) else TvCinemaStrokeMed,
                shape,
            )
            .tvClickable(enabled = enabled, shape = shape, focusScale = 1.04f, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = EditorialType.caption.copy(fontWeight = FontWeight.Bold),
            color = TvFocusWhite,
            maxLines = 1,
        )
    }
}

/** Obsidian input field used by the account form. */
@Composable
private fun AccountTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val fieldShape = RoundedCornerShape(10.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        textStyle = EditorialType.body.copy(color = TvFocusWhite),
        singleLine = true,
        cursorBrush = SolidColor(TvCinemaCrimson),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(fieldShape)
                    .background(TvCinemaCardRaised)
                    .border(1.dp, TvCinemaStroke, fieldShape)
                    .padding(horizontal = Spacing.md, vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(placeholder, style = EditorialType.bodySm, color = TvCinemaMuted)
                }
                innerTextField()
            }
        },
    )
}

/**
 * Obsidian Cinema card section for picking where offline downloads are stored
 * (internal storage, MicroSD card, or USB flash drives).
 */
@Composable
private fun StorageManagerSection(
    options: List<StorageOption>,
    selectedId: String,
    onRefresh: () -> Unit,
    onSelect: (StorageOption) -> Unit,
) {
    val cardShape = RoundedCornerShape(14.dp)
    val itemShape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
            .clip(cardShape)
            .background(TvCinemaCard)
            .border(1.dp, TvCinemaStroke, cardShape)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Penyimpanan Unduhan",
                    style = EditorialType.bodySm.copy(fontWeight = FontWeight.Bold),
                    color = TvFocusWhite,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Pilih memori untuk menyimpan film offline",
                    style = EditorialType.caption,
                    color = TvCinemaMuted,
                )
            }
            Spacer(Modifier.width(Spacing.sm))
            DarkPill("Muat ulang", onClick = onRefresh)
        }

        if (options.isEmpty()) {
            Text(
                text = "Memuat daftar penyimpanan…",
                style = EditorialType.caption,
                color = TvCinemaMuted,
                modifier = Modifier.padding(vertical = Spacing.xs),
            )
        } else {
            options.forEach { option ->
                val isSelected = option.id == selectedId && option.isWritable
                val hasCapacity = option.totalBytes > 0L && option.freeBytes >= 0L
                val usedFraction = if (hasCapacity) {
                    ((option.totalBytes - option.freeBytes).toFloat() / option.totalBytes.toFloat())
                        .coerceIn(0f, 1f)
                } else {
                    0f
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(itemShape)
                        .background(if (isSelected) TvCinemaCrimsonSoft else TvCinemaCardRaised)
                        .border(
                            width = 1.dp,
                            color = when {
                                isSelected -> TvCinemaCrimson.copy(alpha = 0.65f)
                                option.isWritable -> TvCinemaStroke
                                else -> TvCinemaStroke.copy(alpha = 0.5f)
                            },
                            shape = itemShape,
                        )
                        .tvClickable(
                            shape = itemShape,
                            enabled = option.isWritable,
                            focusScale = 1.01f,
                            onClickLabel = "Pilih ${option.label}",
                        ) {
                            if (option.isWritable) onSelect(option)
                        }
                        .padding(Spacing.md),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                style = EditorialType.bodySm.copy(fontWeight = FontWeight.Bold),
                                color = if (option.isWritable) TvFocusWhite else TvCinemaMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = option.subtitle,
                                style = EditorialType.caption,
                                color = if (option.isWritable) TvCinemaMuted else Slate,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(Spacing.sm))
                        when {
                            isSelected -> {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(TvCinemaCrimson)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "Aktif",
                                        style = EditorialType.caption.copy(fontWeight = FontWeight.Bold),
                                        color = TvFocusWhite,
                                    )
                                }
                            }
                            !option.isWritable -> {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(TvCinemaCard)
                                        .border(1.dp, TvCinemaStroke, RoundedCornerShape(percent = 50))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "Belum siap",
                                        style = EditorialType.caption.copy(fontWeight = FontWeight.SemiBold),
                                        color = TvCinemaMuted,
                                    )
                                }
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(TvCinemaGlassLight)
                                        .border(1.dp, TvCinemaStrokeMed, RoundedCornerShape(percent = 50))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "Pilih",
                                        style = EditorialType.caption.copy(fontWeight = FontWeight.SemiBold),
                                        color = TvFocusWhite,
                                    )
                                }
                            }
                        }
                    }

                    if (hasCapacity) {
                        Spacer(Modifier.height(Spacing.sm))
                        val barColor = when {
                            usedFraction >= 0.90f -> LiveRed
                            isSelected -> TvCinemaCrimson
                            else -> TvFocusWhite.copy(alpha = 0.75f)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(percent = 50))
                                .background(TvCinemaStroke),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(usedFraction)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(barColor),
                            )
                        }
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            text = "${formatBytes(option.freeBytes)} bebas dari ${formatBytes(option.totalBytes)}",
                            style = EditorialType.caption,
                            color = TvCinemaMuted,
                        )
                    }
                }
            }
        }
    }
}

private val ProfileAvatarPalette = listOf(
    "#E50914",
    "#2563EB",
    "#10B981",
    "#F59E0B",
    "#8B5CF6",
    "#EC4899",
)

private fun parseProfileColor(hex: String): Color {
    val clean = hex.trim().removePrefix("#")
    val parsed = clean.toLongOrNull(16) ?: return TvCinemaCrimson
    return when (clean.length) {
        6 -> Color(0xFF000000L or parsed)
        8 -> Color(parsed)
        else -> TvCinemaCrimson
    }
}

@Composable
private fun ViewerProfilesCard() {
    var profiles by remember { mutableStateOf<List<ProfileDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableStateOf(0) }
    var activeProfileId by remember { mutableStateOf(SharedBackendClient.activeProfileId) }
    var createOpen by remember { mutableStateOf(false) }
    var pinTarget by remember { mutableStateOf<ProfileDto?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refreshKey) {
        if (!SharedBackendClient.isLoggedIn) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        error = null
        try {
            val loaded = SharedBackendClient.listProfiles()
            profiles = loaded
            if (activeProfileId == null && loaded.isNotEmpty()) {
                val first = loaded.firstOrNull { !it.hasPin } ?: loaded.first()
                SharedBackendClient.setActiveProfile(first)
                activeProfileId = first.id
            }
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            error = friendlyErrorMessage(e.message.orEmpty())
        } finally {
            loading = false
        }
    }

    val cardShape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(TvCinemaCard)
            .border(1.dp, TvCinemaStroke, cardShape)
            .padding(Spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Profil Penonton",
                    style = EditorialType.bodySm.copy(fontWeight = FontWeight.Bold),
                    color = TvFocusWhite,
                )
                Text(
                    text = SharedBackendClient.activeProfileName?.let { "Aktif: $it" }
                        ?: "Pilih atau tambah profil keluarga",
                    style = EditorialType.caption,
                    color = TvCinemaMuted,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(TvCinemaCardRaised)
                    .border(1.dp, TvCinemaStrokeMed, RoundedCornerShape(percent = 50))
                    .tvClickable(shape = RoundedCornerShape(percent = 50), focusScale = 1.04f) {
                        createOpen = true
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "+ Tambah Profil",
                    style = EditorialType.caption.copy(fontWeight = FontWeight.Bold),
                    color = TvFocusWhite,
                )
            }
        }

        Spacer(Modifier.height(Spacing.md))

        when {
            loading && profiles.isEmpty() -> {
                Text("Memuat profil…", style = EditorialType.caption, color = TvCinemaMuted)
            }
            error != null && profiles.isEmpty() -> {
                Text(error.orEmpty(), style = EditorialType.caption, color = LiveRed)
            }
            profiles.isEmpty() -> {
                Text(
                    text = "Belum ada profil. Ketuk + Tambah Profil untuk membuat.",
                    style = EditorialType.caption,
                    color = TvCinemaMuted,
                )
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    profiles.forEach { profile ->
                        val isActive = profile.id == activeProfileId
                        val rowShape = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(if (isActive) TvCinemaCrimsonSoft else TvCinemaCardRaised)
                                .border(
                                    1.dp,
                                    if (isActive) TvCinemaCrimson.copy(alpha = 0.6f) else TvCinemaStroke,
                                    rowShape,
                                )
                                .tvClickable(shape = rowShape, focusScale = 1.01f) {
                                    if (profile.hasPin && !isActive) {
                                        pinTarget = profile
                                    } else {
                                        SharedBackendClient.setActiveProfile(profile)
                                        activeProfileId = profile.id
                                    }
                                }
                                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(parseProfileColor(profile.avatarColor)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = profile.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                                    style = EditorialType.bodySm.copy(fontWeight = FontWeight.Black),
                                    color = TvFocusWhite,
                                )
                            }
                            Spacer(Modifier.width(Spacing.md))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = profile.name,
                                    style = EditorialType.bodySm.copy(fontWeight = FontWeight.SemiBold),
                                    color = TvFocusWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (profile.isKids) {
                                        Text(
                                            text = "Anak",
                                            style = EditorialType.caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = Success,
                                        )
                                    }
                                    if (profile.hasPin) {
                                        Text(
                                            text = "PIN",
                                            style = EditorialType.caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = TvCinemaMuted,
                                        )
                                    }
                                }
                            }
                            if (isActive) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(TvCinemaCrimson)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = "Aktif",
                                        style = EditorialType.caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = TvFocusWhite,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (createOpen) {
        var name by remember { mutableStateOf("") }
        var colorHex by remember { mutableStateOf(ProfileAvatarPalette.first()) }
        var isKids by remember { mutableStateOf(false) }
        var pin by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        var createError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!busy) createOpen = false },
            containerColor = TvCinemaCard,
            title = { Text("Tambah Profil", style = EditorialType.headlineSm, color = TvFocusWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("Nama profil", style = EditorialType.caption, color = TvCinemaMuted)
                    val inputShape = RoundedCornerShape(10.dp)
                    BasicTextField(
                        value = name,
                        onValueChange = { if (it.length <= 24) name = it },
                        singleLine = true,
                        textStyle = EditorialType.body.copy(color = TvFocusWhite),
                        cursorBrush = SolidColor(TvCinemaCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(inputShape)
                            .background(TvCinemaCardRaised)
                            .border(1.dp, TvCinemaStrokeMed, inputShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                    Text("Warna avatar", style = EditorialType.caption, color = TvCinemaMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        ProfileAvatarPalette.forEach { hex ->
                            val selected = colorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(parseProfileColor(hex))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) TvFocusWhite else TvCinemaStroke,
                                        shape = CircleShape,
                                    )
                                    .tvClickable(shape = CircleShape, focusScale = 1.1f) { colorHex = hex },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Profil Anak", style = EditorialType.bodySm, color = TvFocusWhite)
                        ChoicePill(if (isKids) "Aktif" else "Mati", selected = isKids) {
                            isKids = !isKids
                        }
                    }
                    Text("PIN 4 digit (opsional)", style = EditorialType.caption, color = TvCinemaMuted)
                    BasicTextField(
                        value = pin,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(4)
                            pin = digits
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done,
                        ),
                        textStyle = EditorialType.body.copy(color = TvFocusWhite),
                        cursorBrush = SolidColor(TvCinemaCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(inputShape)
                            .background(TvCinemaCardRaised)
                            .border(1.dp, TvCinemaStrokeMed, inputShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                    createError?.let { msg ->
                        Text(msg, style = EditorialType.caption, color = LiveRed)
                    }
                }
            },
            confirmButton = {
                DarkPill(if (busy) "Menyimpan…" else "Simpan") {
                    if (busy) return@DarkPill
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        createError = "Nama profil wajib diisi."
                        return@DarkPill
                    }
                    if (pin.isNotEmpty() && pin.length != 4) {
                        createError = "PIN harus tepat 4 digit atau kosongkan."
                        return@DarkPill
                    }
                    busy = true
                    createError = null
                    scope.launch {
                        try {
                            val created = SharedBackendClient.createProfile(
                                name = trimmed,
                                avatarColor = colorHex,
                                isKids = isKids,
                                pin = pin.takeIf { it.length == 4 },
                            )
                            SharedBackendClient.setActiveProfile(created)
                            activeProfileId = created.id
                            createOpen = false
                            refreshKey += 1
                        } catch (c: CancellationException) {
                            throw c
                        } catch (e: Exception) {
                            createError = friendlyErrorMessage(e.message.orEmpty())
                        } finally {
                            busy = false
                        }
                    }
                }
            },
            dismissButton = {
                Text(
                    text = "Batal",
                    style = EditorialType.bodySm,
                    color = TvCinemaMuted,
                    modifier = Modifier
                        .tvClickable(focusScale = 1.05f) { if (!busy) createOpen = false }
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                )
            },
        )
    }

    pinTarget?.let { target ->
        var pinInput by remember(target.id) { mutableStateOf("") }
        var busy by remember(target.id) { mutableStateOf(false) }
        var pinError by remember(target.id) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!busy) pinTarget = null },
            containerColor = TvCinemaCard,
            title = { Text("Masukkan PIN · ${target.name}", style = EditorialType.headlineSm, color = TvFocusWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("Masukkan 4 digit PIN untuk beralih ke profil ini.", style = EditorialType.caption, color = TvCinemaMuted)
                    val inputShape = RoundedCornerShape(10.dp)
                    BasicTextField(
                        value = pinInput,
                        onValueChange = { raw -> pinInput = raw.filter { it.isDigit() }.take(4) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done,
                        ),
                        textStyle = EditorialType.headlineSm.copy(color = TvFocusWhite, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(TvCinemaCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(inputShape)
                            .background(TvCinemaCardRaised)
                            .border(1.dp, TvCinemaStrokeMed, inputShape)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    )
                    pinError?.let { msg ->
                        Text(msg, style = EditorialType.caption, color = LiveRed)
                    }
                }
            },
            confirmButton = {
                DarkPill(if (busy) "Memeriksa…" else "Buka") {
                    if (busy) return@DarkPill
                    if (pinInput.length != 4) {
                        pinError = "PIN harus 4 digit."
                        return@DarkPill
                    }
                    busy = true
                    pinError = null
                    scope.launch {
                        try {
                            val ok = SharedBackendClient.verifyProfilePin(target.id, pinInput)
                            if (ok) {
                                SharedBackendClient.setActiveProfile(target)
                                activeProfileId = target.id
                                pinTarget = null
                            } else {
                                pinError = "PIN salah. Coba lagi."
                            }
                        } catch (c: CancellationException) {
                            throw c
                        } catch (e: Exception) {
                            pinError = friendlyErrorMessage(e.message.orEmpty())
                        } finally {
                            busy = false
                        }
                    }
                }
            },
            dismissButton = {
                Text(
                    text = "Batal",
                    style = EditorialType.bodySm,
                    color = TvCinemaMuted,
                    modifier = Modifier
                        .tvClickable(focusScale = 1.05f) { if (!busy) pinTarget = null }
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                )
            },
        )
    }
}
