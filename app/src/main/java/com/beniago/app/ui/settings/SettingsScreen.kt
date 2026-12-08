package com.beniago.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.beniago.app.BuildConfig
import com.beniago.app.data.db.*
import com.beniago.app.domain.calculator.FinancialCalculator
import com.beniago.app.ui.BeniagoUiState
import com.beniago.app.ui.BeniagoViewModel
import com.beniago.app.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class SettingsSubPage(val title: String) {
    MENU("Lainnya & Pengaturan"),
    PROFILE("Profil Pengguna dan Usaha"),
    APPEARANCE("Tampilan"),
    RECORDING("Pengaturan Pencatatan"),
    DATA_BACKUP("Data dan Cadangan"),
    ACCOUNTS_CATEGORIES("Akun Kas, Kategori & Metode Bayar"),
    ABOUT("Tentang Beniago")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel,
    onOpenDebts: () -> Unit,
    onOpenReportsExport: () -> Unit
) {
    var activeSubPage by remember { mutableStateOf(SettingsSubPage.MENU) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(activeSubPage.title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (activeSubPage != SettingsSubPage.MENU) {
                        IconButton(onClick = { activeSubPage = SettingsSubPage.MENU }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Kembali")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (activeSubPage) {
                SettingsSubPage.MENU -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Kartu Identitas Singkat
                        val profile = uiState.profile
                        SectionCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BusinessLogoAvatar(
                                    logoPath = profile?.logoPath,
                                    businessName = profile?.businessName ?: "Beniago",
                                    size = 52.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile?.businessName ?: "Beniago",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (!profile?.ownerName.isNullOrBlank()) "Pemilik: ${profile?.ownerName}" else profile?.businessType ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Fitur Operasional Tambahan
                        Text("Modul Usaha", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        SectionCard {
                            SettingsMenuRow(
                                icon = Icons.Default.ReceiptLong,
                                title = "Utang & Piutang",
                                subtitle = "Catat tempo harian/bulanan & riwayat cicilan",
                                onClick = onOpenDebts
                            )
                            HorizontalDivider()
                            SettingsMenuRow(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = "Akun Kas, Kategori & Metode Bayar",
                                subtitle = "Tambah rekening, dompet usaha, dan kategori",
                                onClick = { activeSubPage = SettingsSubPage.ACCOUNTS_CATEGORIES }
                            )
                        }

                        // 5 Menu Pengaturan Utama sesuai Spesifikasi
                        Text("Pengaturan Aplikasi", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        SectionCard {
                            SettingsMenuRow(
                                icon = Icons.Default.Store,
                                title = "Profil Pengguna dan Usaha",
                                subtitle = "Ubah nama pemilik, nama usaha, logo, dan alamat",
                                onClick = { activeSubPage = SettingsSubPage.PROFILE }
                            )
                            HorizontalDivider()
                            SettingsMenuRow(
                                icon = Icons.Default.Palette,
                                title = "Tampilan",
                                subtitle = "Tema terang/gelap dan ukuran tulisan",
                                onClick = { activeSubPage = SettingsSubPage.APPEARANCE }
                            )
                            HorizontalDivider()
                            SettingsMenuRow(
                                icon = Icons.Default.Tune,
                                title = "Pengaturan Pencatatan",
                                subtitle = "Mata uang, format tanggal, awal minggu, HPP & stok negatif",
                                onClick = { activeSubPage = SettingsSubPage.RECORDING }
                            )
                            HorizontalDivider()
                            SettingsMenuRow(
                                icon = Icons.Default.Backup,
                                title = "Data dan Cadangan",
                                subtitle = "Cadangkan, pulihkan file lokal, ekspor & reset aplikasi",
                                onClick = { activeSubPage = SettingsSubPage.DATA_BACKUP }
                            )
                            HorizontalDivider()
                            SettingsMenuRow(
                                icon = Icons.Default.Info,
                                title = "Tentang Beniago",
                                subtitle = "Versi aplikasi & informasi penyimpanan offline",
                                onClick = { activeSubPage = SettingsSubPage.ABOUT }
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                SettingsSubPage.PROFILE -> ProfileSettingsSubPage(uiState, viewModel) {
                    activeSubPage = SettingsSubPage.MENU
                }

                SettingsSubPage.APPEARANCE -> AppearanceSettingsSubPage(uiState, viewModel)

                SettingsSubPage.RECORDING -> RecordingSettingsSubPage(uiState, viewModel)

                SettingsSubPage.DATA_BACKUP -> DataBackupSettingsSubPage(uiState, viewModel, onOpenReportsExport)

                SettingsSubPage.ACCOUNTS_CATEGORIES -> AccountsCategoriesSubPage(uiState, viewModel)

                SettingsSubPage.ABOUT -> AboutBeniagoSubPage()
            }
        }
    }
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileSettingsSubPage(
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = uiState.profile ?: return

    var ownerName by remember(profile) { mutableStateOf(profile.ownerName) }
    var businessName by remember(profile) { mutableStateOf(profile.businessName) }
    var businessType by remember(profile) { mutableStateOf(profile.businessType) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var address by remember(profile) { mutableStateOf(profile.address) }
    var description by remember(profile) { mutableStateOf(profile.description) }
    var logoPath by remember(profile) { mutableStateOf(profile.logoPath) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            logoPath = LocalLogoStorage.saveUriToInternalLogos(context, uri)
        }
    }

    val presetTypes = listOf("Makanan & Minuman", "Toko & Retail", "Usaha Jasa", "Produksi", "Perdagangan")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard {
            Text(
                "Perubahan nama pemilik, nama usaha, maupun logo tidak akan mengubah atau menghapus riwayat transaksi dan stok sebelumnya.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BusinessLogoAvatar(logoPath = logoPath, businessName = businessName.ifBlank { "Beniago" }, size = 60.dp)
                OutlinedButton(onClick = { logoPicker.launch("image/*") }) {
                    Text(if (logoPath == null) "Unggah Logo" else "Ganti Logo")
                }
                if (logoPath != null) {
                    TextButton(onClick = { logoPath = null }) {
                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            OutlinedTextField(
                value = businessName,
                onValueChange = { businessName = it },
                label = { Text("Nama Usaha *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = ownerName,
                onValueChange = { ownerName = it },
                label = { Text("Nama Pemilik") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Jenis Usaha", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presetTypes.forEach { t ->
                    FilterChip(
                        selected = businessType == t,
                        onClick = { businessType = t },
                        label = { Text(t) }
                    )
                }
            }
            OutlinedTextField(
                value = businessType,
                onValueChange = { businessType = it },
                label = { Text("Jenis Usaha (Dapat Ditulis Bebas)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Nomor Telepon") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Alamat Usaha") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Keterangan Usaha") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = {
                if (businessName.isBlank()) {
                    viewModel.showFeedback("Nama usaha tidak boleh kosong.")
                    return@Button
                }
                scope.launch {
                    viewModel.repository.updateBusinessProfile(
                        profile.copy(
                            ownerName = ownerName.trim(),
                            businessName = businessName.trim(),
                            businessType = businessType.trim().ifBlank { "Usaha Umum" },
                            phone = phone.trim(),
                            address = address.trim(),
                            description = description.trim(),
                            logoPath = logoPath
                        )
                    )
                    viewModel.showFeedback("Profil usaha diperbarui.")
                    onSaved()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Simpan Perubahan Profil")
        }
    }
}

@Composable
private fun AppearanceSettingsSubPage(
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel
) {
    val scope = rememberCoroutineScope()
    val settings = uiState.settings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard {
            Text("Tema Tampilan", style = MaterialTheme.typography.titleMedium)
            ThemeMode.entries.forEach { mode ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                viewModel.repository.updateAppSettings(settings.copy(themeMode = mode.name))
                            }
                        }
                ) {
                    RadioButton(
                        selected = settings.themeMode == mode.name,
                        onClick = {
                            scope.launch {
                                viewModel.repository.updateAppSettings(settings.copy(themeMode = mode.name))
                            }
                        }
                    )
                    Text(mode.label)
                }
            }
        }

        SectionCard {
            Text("Ukuran Tulisan", style = MaterialTheme.typography.titleMedium)
            FontScaleMode.entries.forEach { fontMode ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                viewModel.repository.updateAppSettings(settings.copy(fontSize = fontMode.name))
                            }
                        }
                ) {
                    RadioButton(
                        selected = settings.fontSize == fontMode.name,
                        onClick = {
                            scope.launch {
                                viewModel.repository.updateAppSettings(settings.copy(fontSize = fontMode.name))
                            }
                        }
                    )
                    Text(fontMode.label)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordingSettingsSubPage(
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel
) {
    val scope = rememberCoroutineScope()
    val settings = uiState.settings
    val profile = uiState.profile

    val currencies = listOf("IDR", "USD", "SGD", "MYR", "SAR", "EUR")
    val dateFormats = listOf("dd/MM/yyyy", "dd-MM-yyyy", "dd MMM yyyy", "yyyy-MM-dd")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard {
            Text("Mata Uang", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                currencies.forEach { cur ->
                    FilterChip(
                        selected = (profile?.currency ?: "IDR") == cur,
                        onClick = {
                            if (profile != null) {
                                scope.launch {
                                    viewModel.repository.updateBusinessProfile(profile.copy(currency = cur))
                                }
                            }
                        },
                        label = { Text(cur) }
                    )
                }
            }
        }

        SectionCard {
            Text("Format Tanggal", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                dateFormats.forEach { fmt ->
                    FilterChip(
                        selected = settings.dateFormat == fmt,
                        onClick = {
                            scope.launch {
                                viewModel.repository.updateAppSettings(settings.copy(dateFormat = fmt))
                            }
                        },
                        label = { Text(fmt) }
                    )
                }
            }

            HorizontalDivider()
            Text("Awal Minggu Laporan", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.weekStartDay == 1,
                    onClick = {
                        scope.launch { viewModel.repository.updateAppSettings(settings.copy(weekStartDay = 1)) }
                    },
                    label = { Text("Senin") }
                )
                FilterChip(
                    selected = settings.weekStartDay == 7,
                    onClick = {
                        scope.launch { viewModel.repository.updateAppSettings(settings.copy(weekStartDay = 7)) }
                    },
                    label = { Text("Minggu") }
                )
            }

            HorizontalDivider()
            Text("Periode Laporan Bawaan", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ReportPeriodType.DAILY, ReportPeriodType.WEEKLY, ReportPeriodType.MONTHLY, ReportPeriodType.YEARLY).forEach { p ->
                    FilterChip(
                        selected = settings.defaultPeriod == p.name,
                        onClick = {
                            scope.launch { viewModel.repository.updateAppSettings(settings.copy(defaultPeriod = p.name)) }
                        },
                        label = { Text(p.label) }
                    )
                }
            }
        }

        SectionCard {
            Text("Metode HPP Bawaan", style = MaterialTheme.typography.titleMedium)
            listOf(HppMethod.AUTO_AVERAGE, HppMethod.MANUAL).forEach { method ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch { viewModel.repository.updateAppSettings(settings.copy(defaultHppMethod = method.name)) }
                        }
                ) {
                    RadioButton(
                        selected = settings.defaultHppMethod == method.name,
                        onClick = {
                            scope.launch { viewModel.repository.updateAppSettings(settings.copy(defaultHppMethod = method.name)) }
                        }
                    )
                    Text(method.label)
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Izinkan Stok Negatif", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Jika nonaktif, penjualan ditolak bila stok barang kurang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.allowNegativeStock,
                    onCheckedChange = { allowed ->
                        scope.launch { viewModel.repository.updateAppSettings(settings.copy(allowNegativeStock = allowed)) }
                    }
                )
            }
        }
    }
}

@Composable
private fun DataBackupSettingsSubPage(
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel,
    onOpenReportsExport: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var resetStep by remember { mutableIntStateOf(0) } // 0 = tutup, 1 = konfirmasi pertama, 2 = konfirmasi akhir

    val dbSizeText = remember(uiState.transactions.size, uiState.products.size) {
        val dbFile = context.getDatabasePath(BeniagoDatabase.DATABASE_NAME)
        val bytes = if (dbFile.exists()) dbFile.length() else 0L
        val kb = bytes / 1024.0
        String.format("%.1f KB", kb)
    }

    // SAF Buat File Cadangan Lokal
    val backupCreateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = withContext(Dispatchers.IO) { viewModel.repository.exportFullBackupJson() }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                    viewModel.showFeedback("Cadangan data lengkap berhasil disimpan ke perangkat.")
                } catch (e: Exception) {
                    viewModel.showFeedback("Gagal membuat cadangan: ${e.message}")
                }
            }
        }
    }

    // SAF Pilih File Cadangan untuk Dipulihkan
    val restoreOpenLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }
                    if (content.isNullOrBlank() || !content.contains("\"appName\":\"Beniago\"")) {
                        viewModel.showFeedback("File tidak valid atau bukan cadangan resmi Beniago.")
                    } else {
                        pendingRestoreJson = content
                    }
                } catch (e: Exception) {
                    viewModel.showFeedback("Gagal membaca file cadangan: ${e.message}")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard {
            Text("Cadangkan & Pulihkan Lokal", style = MaterialTheme.typography.titleMedium)
            Text(
                "Menyimpan seluruh data usaha, produk, stok, transaksi, shift, HPP, utang-piutang, dan pengaturan tanpa koneksi internet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = {
                    val safeBiz = (uiState.profile?.businessName ?: "Beniago").replace(Regex("[^a-zA-Z0-9]"), "_")
                    backupCreateLauncher.launch("Cadangan_${safeBiz}_${System.currentTimeMillis()}.json")
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.SaveAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Cadangkan Data ke Folder HP")
            }

            OutlinedButton(
                onClick = { restoreOpenLauncher.launch(arrayOf("application/json", "*/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Restore, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Pulihkan Data dari File Cadangan")
            }

            OutlinedButton(
                onClick = onOpenReportsExport,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Ekspor Laporan (Excel, PDF, CSV)")
            }
        }

        SectionCard {
            Text("Informasi Penyimpanan Lokal", style = MaterialTheme.typography.titleMedium)
            Text("Ukuran Database SQLite: $dbSizeText", style = MaterialTheme.typography.bodyMedium)
            Text("Jumlah Transaksi: ${uiState.transactions.size}", style = MaterialTheme.typography.bodySmall)
            Text("Jumlah Produk & Jasa: ${uiState.products.size}", style = MaterialTheme.typography.bodySmall)
            Text("Jumlah Catatan Utang/Piutang: ${uiState.debts.size}", style = MaterialTheme.typography.bodySmall)
        }

        SectionCard {
            Text("Reset Aplikasi", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
            Text(
                "Menghapus seluruh data usaha dari perangkat ini secara permanen. Cadangkan data Anda terlebih dahulu.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(
                onClick = { resetStep = 1 },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Reset Semua Data Aplikasi")
            }
        }
    }

    // Konfirmasi Pemulihan Data
    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text("Konfirmasi Pemulihan Data") },
            text = {
                Text("Data usaha yang ada di HP saat ini akan diganti dengan isi file cadangan terpilih. Pastikan Anda sudah mencadangkan data terbaru jika diperlukan.")
            },
            confirmButton = {
                Button(onClick = {
                    val raw = pendingRestoreJson ?: return@Button
                    pendingRestoreJson = null
                    scope.launch {
                        try {
                            viewModel.repository.restoreFromBackupJson(raw)
                            viewModel.showFeedback("Seluruh data berhasil dipulihkan.")
                        } catch (e: Exception) {
                            viewModel.showFeedback("Pemulihan dibatalkan: ${e.message}")
                        }
                    }
                }) { Text("Ya, Pulihkan Sekarang") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null }) { Text("Batal") }
            }
        )
    }

    // Konfirmasi Berlapis Tahap 1 untuk Reset
    if (resetStep == 1) {
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            title = { Text("Peringatan Reset Data (1/2)") },
            text = { Text("Apakah Anda yakin ingin menghapus semua transaksi, stok, produk, utang-piutang, dan profil usaha?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = { resetStep = 2 }
                ) { Text("Lanjutkan") }
            },
            dismissButton = {
                TextButton(onClick = { resetStep = 0 }) { Text("Batal") }
            }
        )
    }

    // Konfirmasi Berlapis Tahap 2 untuk Reset
    if (resetStep == 2) {
        var confirmWord by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            title = { Text("Konfirmasi Akhir Reset (2/2)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ketik HAPUS untuk mengonfirmasi penghapusan permanen seluruh data lokal.")
                    OutlinedTextField(
                        value = confirmWord,
                        onValueChange = { confirmWord = it },
                        singleLine = true,
                        label = { Text("Ketik HAPUS") }
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmWord.trim().equals("HAPUS", ignoreCase = true),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        resetStep = 0
                        scope.launch {
                            viewModel.repository.resetAllApplicationData()
                        }
                    }
                ) { Text("Hapus Permanen") }
            },
            dismissButton = {
                TextButton(onClick = { resetStep = 0 }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountsCategoriesSubPage(
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel
) {
    val scope = rememberCoroutineScope()
    val currency = uiState.profile?.currency ?: "IDR"

    var newAccName by remember { mutableStateOf("") }
    var newAccBalance by remember { mutableLongStateOf(0L) }
    var newCatName by remember { mutableStateOf("") }
    var newCatType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var newMethodName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Akun Kas & Rekening
        SectionCard {
            Text("Akun Kas & Rekening", style = MaterialTheme.typography.titleMedium)
            uiState.cashAccounts.forEach { acc ->
                val bal = uiState.accountBalances[acc.id] ?: acc.openingBalance
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(acc.name, fontWeight = FontWeight.Medium)
                    Text(FinancialCalculator.formatRupiah(bal, currency), fontWeight = FontWeight.Bold)
                }
            }
            HorizontalDivider()
            OutlinedTextField(
                value = newAccName,
                onValueChange = { newAccName = it },
                label = { Text("Nama Akun Kas / Rekening Baru") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            RupiahInputField(
                value = newAccBalance,
                onValueChange = { newAccBalance = it },
                label = "Saldo Awal Akun"
            )
            Button(onClick = {
                val bizId = uiState.profile?.id ?: return@Button
                if (newAccName.isNotBlank()) {
                    scope.launch {
                        viewModel.repository.saveCashAccount(
                            CashAccountEntity(
                                businessId = bizId,
                                name = newAccName.trim(),
                                accountType = "BANK",
                                openingBalance = newAccBalance
                            )
                        )
                        newAccName = ""
                        newAccBalance = 0L
                        viewModel.showFeedback("Akun kas baru ditambahkan.")
                    }
                }
            }) { Text("Tambah Akun Kas") }
        }

        // Kategori Transaksi
        SectionCard {
            Text("Kategori Transaksi", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                uiState.categories.forEach { cat ->
                    AssistChip(onClick = {}, label = { Text(cat.name) })
                }
            }
            HorizontalDivider()
            OutlinedTextField(
                value = newCatName,
                onValueChange = { newCatName = it },
                label = { Text("Nama Kategori Baru") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(TransactionType.SALE, TransactionType.EXPENSE, TransactionType.OTHER_INCOME).forEach { t ->
                    FilterChip(
                        selected = newCatType == t,
                        onClick = { newCatType = t },
                        label = { Text(t.label) }
                    )
                }
            }
            Button(onClick = {
                if (newCatName.isNotBlank()) {
                    viewModel.saveCategory(newCatName, newCatType)
                    newCatName = ""
                }
            }) { Text("Tambah Kategori") }
        }

        // Metode Pembayaran
        SectionCard {
            Text("Metode Pembayaran", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                uiState.paymentMethods.forEach { m ->
                    AssistChip(onClick = {}, label = { Text(m.name) })
                }
            }
            OutlinedTextField(
                value = newMethodName,
                onValueChange = { newMethodName = it },
                label = { Text("Nama Metode Pembayaran Baru") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = {
                val bizId = uiState.profile?.id ?: return@Button
                if (newMethodName.isNotBlank()) {
                    scope.launch {
                        viewModel.repository.savePaymentMethod(
                            PaymentMethodEntity(businessId = bizId, name = newMethodName.trim())
                        )
                        newMethodName = ""
                        viewModel.showFeedback("Metode pembayaran ditambahkan.")
                    }
                }
            }) { Text("Tambah Metode Bayar") }
        }
    }
}

@Composable
private fun AboutBeniagoSubPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard {
            Text("Beniago", style = MaterialTheme.typography.headlineSmall)
            Text("Versi ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            HorizontalDivider()
            Text(
                "Aplikasi pencatatan keuangan, HPP otomatis, pengelolaan shift kasir, utang-piutang, dan persediaan stok usaha yang bekerja 100% offline langsung di perangkat Android Anda.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Seluruh data keuangan disimpan secara lokal di database SQLite perangkat tanpa server atau koneksi internet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
