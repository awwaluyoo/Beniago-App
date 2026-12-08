package com.beniago.app.ui.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.beniago.app.data.db.*
import com.beniago.app.domain.calculator.FinancialCalculator
import com.beniago.app.export.ReportExportManager
import com.beniago.app.ui.BeniagoUiState
import com.beniago.app.ui.BeniagoViewModel
import com.beniago.app.ui.components.DateUtil
import com.beniago.app.ui.components.SectionCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.max

private enum class ExportFormat(val label: String, val mimeType: String, val ext: String) {
    EXCEL("Excel (.xlsx)", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx"),
    PDF("Dokumen PDF (.pdf)", "application/pdf", "pdf"),
    CSV("Spreadsheet CSV (.csv)", "text/csv", "csv")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currency = uiState.profile?.currency ?: "IDR"
    val dateFormat = uiState.settings.dateFormat

    val initialPeriod = remember(uiState.settings.defaultPeriod) {
        ReportPeriodType.entries.firstOrNull { it.name == uiState.settings.defaultPeriod } ?: ReportPeriodType.MONTHLY
    }
    var selectedPeriod by remember(initialPeriod) { mutableStateOf(initialPeriod) }
    var customStart by remember { mutableLongStateOf(DateUtil.startOfToday() - 6L * 24 * 60 * 60 * 1000) }
    var customEnd by remember { mutableLongStateOf(DateUtil.endOfToday()) }
    var enableComparison by remember { mutableStateOf(false) }

    // Filter tambahan untuk laporan & ekspor
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var selectedAccountId by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf(ExportFormat.EXCEL) }
    var selectedDetailTx by remember { mutableStateOf<TransactionWithDetails?>(null) }

    val (periodStart, periodEnd) = remember(selectedPeriod, customStart, customEnd, uiState.settings.weekStartDay) {
        computePeriodRange(selectedPeriod, customStart, customEnd, uiState.settings.weekStartDay)
    }
    val periodDuration = max(1L, periodEnd - periodStart)
    val prevStart = periodStart - periodDuration - 1L
    val prevEnd = periodStart - 1L

    val periodLabel = remember(selectedPeriod, periodStart, periodEnd, dateFormat) {
        "${selectedPeriod.label} (${DateUtil.formatDate(periodStart, dateFormat)} - ${DateUtil.formatDate(periodEnd, dateFormat)})"
    }

    // Filter transaksi sesuai rentang periode, kategori, dan akun kas
    val filteredPeriodDetails = remember(uiState.transactions, periodStart, periodEnd, selectedCategoryId, selectedAccountId) {
        uiState.transactions.filter { detail ->
            val tx = detail.transaction
            val inDate = tx.transactionDate in periodStart..periodEnd
            val matchCat = selectedCategoryId == null || tx.categoryId == selectedCategoryId
            val matchAcc = selectedAccountId == null || detail.payments.any { it.cashAccountId == selectedAccountId }
            inDate && matchCat && matchAcc
        }
    }

    val rawAllTx = remember(uiState.transactions) { uiState.transactions.map { it.transaction } }
    val allPayments = remember(uiState.transactions) { uiState.transactions.flatMap { it.payments } }
    val rawDebts = remember(uiState.debts) { uiState.debts.map { it.debt } }
    val allDebtPayments = remember(uiState.debts) { uiState.debts.flatMap { it.payments } }

    val currentSummary = remember(filteredPeriodDetails, uiState.cashAccounts, uiState.products, uiState.debts, periodStart, periodEnd) {
        FinancialCalculator.calculateFinancialSummary(
            accounts = uiState.cashAccounts,
            allTransactions = rawAllTx,
            periodTransactions = filteredPeriodDetails.map { it.transaction },
            allPayments = allPayments,
            products = uiState.products,
            debts = rawDebts,
            debtPayments = allDebtPayments,
            periodStart = periodStart,
            periodEnd = periodEnd
        )
    }

    val previousSummary = remember(enableComparison, uiState.transactions, prevStart, prevEnd) {
        if (!enableComparison) null
        else {
            val prevTx = rawAllTx.filter { it.transactionDate in prevStart..prevEnd }
            FinancialCalculator.calculateFinancialSummary(
                accounts = uiState.cashAccounts,
                allTransactions = rawAllTx,
                periodTransactions = prevTx,
                allPayments = allPayments,
                products = uiState.products,
                debts = rawDebts,
                debtPayments = allDebtPayments,
                periodStart = prevStart,
                periodEnd = prevEnd
            )
        }
    }

    // Produk paling laku & kategori biaya terbesar pada periode aktif
    val topProducts = remember(filteredPeriodDetails) {
        filteredPeriodDetails
            .filter { it.transaction.transactionType == TransactionType.SALE.name && it.transaction.status == TransactionStatus.COMPLETED.name }
            .flatMap { it.items }
            .groupBy { it.itemNameSnapshot }
            .mapValues { (_, items) -> items.sumOf { it.quantity } to items.sumOf { it.lineTotal } }
            .toList()
            .sortedByDescending { it.second.second }
            .take(5)
    }

    val topExpenses = remember(filteredPeriodDetails) {
        filteredPeriodDetails
            .filter { it.transaction.transactionType == TransactionType.EXPENSE.name && it.transaction.status == TransactionStatus.COMPLETED.name }
            .groupBy { it.category?.name ?: "Biaya Umum" }
            .mapValues { (_, list) -> list.sumOf { it.transaction.grandTotal } }
            .toList()
            .sortedByDescending { it.second }
            .take(5)
    }

    val shiftsInPeriod = remember(uiState.allShifts, periodStart, periodEnd) {
        uiState.allShifts.filter { it.startTime in periodStart..periodEnd }
    }

    // Launcher SAF CreateDocument untuk Ekspor File Lokal
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val profile = uiState.profile
        if (uri != null && profile != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        when (pendingExportFormat) {
                            ExportFormat.EXCEL -> ReportExportManager.exportToExcel(
                                context = context,
                                uri = uri,
                                profile = profile,
                                periodLabel = periodLabel,
                                dateFormat = dateFormat,
                                summary = currentSummary,
                                transactions = filteredPeriodDetails
                            )
                            ExportFormat.PDF -> ReportExportManager.exportToPdf(
                                context = context,
                                uri = uri,
                                profile = profile,
                                periodLabel = periodLabel,
                                dateFormat = dateFormat,
                                summary = currentSummary,
                                transactions = filteredPeriodDetails
                            )
                            ExportFormat.CSV -> ReportExportManager.exportToCsv(
                                context = context,
                                uri = uri,
                                profile = profile,
                                periodLabel = periodLabel,
                                dateFormat = dateFormat,
                                transactions = filteredPeriodDetails
                            )
                        }
                    }
                    viewModel.showFeedback("Laporan berhasil diekspor ke ${pendingExportFormat.label}.")
                } catch (e: Exception) {
                    viewModel.showFeedback("Gagal mengekspor laporan: ${e.message}")
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Laporan Keuangan", fontWeight = FontWeight.Bold) },
                actions = {
                    FilledTonalButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ekspor")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Pemilih Periode & Perbandingan
            SectionCard {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ReportPeriodType.entries) { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { selectedPeriod = period },
                            label = { Text(period.label) }
                        )
                    }
                }

                if (selectedPeriod == ReportPeriodType.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { DateUtil.showDatePicker(context, customStart) { customStart = it } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(DateUtil.formatDate(customStart, dateFormat))
                        }
                        OutlinedButton(
                            onClick = { DateUtil.showDatePicker(context, customEnd) { customEnd = it } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(DateUtil.formatDate(customEnd, dateFormat))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Bandingkan dengan Periode Sebelumnya", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = enableComparison, onCheckedChange = { enableComparison = it })
                }

                Text(
                    text = periodLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Grafik Batang Sederhana (Pendapatan vs HPP vs Biaya vs Laba Bersih)
            SectionCard {
                Text("Visualisasi Laba Rugi", style = MaterialTheme.typography.titleMedium)
                val maxChartVal = max(
                    1L,
                    listOf(
                        currentSummary.salesRevenue + currentSummary.otherIncome,
                        currentSummary.totalHpp,
                        currentSummary.operatingExpense,
                        max(0L, currentSummary.netProfit)
                    ).max()
                )
                SimpleBarRow("Pendapatan", currentSummary.salesRevenue + currentSummary.otherIncome, maxChartVal, Color(0xFF059669), currency)
                SimpleBarRow("HPP", currentSummary.totalHpp, maxChartVal, Color(0xFFD97706), currency)
                SimpleBarRow("Biaya Operasional", currentSummary.operatingExpense, maxChartVal, Color(0xFFDC2626), currency)
                SimpleBarRow(
                    "Laba Bersih",
                    max(0L, currentSummary.netProfit),
                    maxChartVal,
                    MaterialTheme.colorScheme.primary,
                    currency
                )
            }

            // Ringkasan Keuangan Lengkap & Perbandingan
            SectionCard {
                Text("Ringkasan Laporan", style = MaterialTheme.typography.titleMedium)
                ReportMetricRow("Pendapatan Penjualan", currentSummary.salesRevenue, previousSummary?.salesRevenue, currency)
                ReportMetricRow("Pendapatan Lain-lain", currentSummary.otherIncome, previousSummary?.otherIncome, currency)
                ReportMetricRow("Harga Pokok Penjualan (HPP)", currentSummary.totalHpp, previousSummary?.totalHpp, currency)
                ReportMetricRow("Laba Kotor", currentSummary.grossProfit, previousSummary?.grossProfit, currency, bold = true)
                ReportMetricRow("Biaya Operasional", currentSummary.operatingExpense, previousSummary?.operatingExpense, currency)
                HorizontalDivider()
                ReportMetricRow("Laba Bersih", currentSummary.netProfit, previousSummary?.netProfit, currency, bold = true)
                HorizontalDivider()
                ReportMetricRow("Arus Kas Masuk", currentSummary.totalCashIn, previousSummary?.totalCashIn, currency)
                ReportMetricRow("Arus Kas Keluar", currentSummary.totalCashOut, previousSummary?.totalCashOut, currency)
                ReportMetricRow("Saldo Kas Akhir", currentSummary.totalCashBalance, null, currency, bold = true)
                ReportMetricRow("Nilai Persediaan Stok", currentSummary.totalInventoryValue, null, currency)
                ReportMetricRow("Sisa Piutang Pelanggan", currentSummary.totalReceivablesRemaining, null, currency)
                ReportMetricRow("Sisa Utang Usaha", currentSummary.totalPayablesRemaining, null, currency)
            }

            // Produk Paling Laku & Biaya Terbesar
            SectionCard {
                Text("Produk Paling Laku", style = MaterialTheme.typography.titleMedium)
                if (topProducts.isEmpty()) {
                    Text("Belum ada penjualan produk pada periode ini.", style = MaterialTheme.typography.bodySmall)
                } else {
                    topProducts.forEach { (name, pair) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("$name (${pair.first})", style = MaterialTheme.typography.bodySmall)
                            Text(FinancialCalculator.formatRupiah(pair.second, currency), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider()
                Text("Biaya Operasional Terbesar", style = MaterialTheme.typography.titleMedium)
                if (topExpenses.isEmpty()) {
                    Text("Belum ada pengeluaran operasional pada periode ini.", style = MaterialTheme.typography.bodySmall)
                } else {
                    topExpenses.forEach { (catName, total) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(catName, style = MaterialTheme.typography.bodySmall)
                            Text(FinancialCalculator.formatRupiah(total, currency), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Performa Shift
            if (shiftsInPeriod.isNotEmpty()) {
                SectionCard {
                    Text("Performa Shift (${shiftsInPeriod.size})", style = MaterialTheme.typography.titleMedium)
                    shiftsInPeriod.forEach { shift ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${shift.shiftName} (${shift.status})", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "Selisih: ${FinancialCalculator.formatRupiah(shift.cashDifference ?: 0L, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Daftar Transaksi dalam Periode (Dapat Dibuka untuk Detail)
            SectionCard {
                Text("Daftar Transaksi Periode Ini (${filteredPeriodDetails.size})", style = MaterialTheme.typography.titleMedium)
                if (filteredPeriodDetails.isEmpty()) {
                    Text("Tidak ada transaksi pada rentang waktu ini.", style = MaterialTheme.typography.bodySmall)
                } else {
                    filteredPeriodDetails.take(30).forEach { detail ->
                        val tx = detail.transaction
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDetailTx = detail }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${TransactionType.fromName(tx.transactionType).label} • ${tx.transactionNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = DateUtil.formatDateTime(tx.transactionDate, dateFormat),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = FinancialCalculator.formatRupiah(tx.grandTotal, currency),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    // Dialog Ekspor Laporan (XLSX / PDF / CSV + Filter Kategori & Akun)
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Ekspor Laporan Keuangan") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Format File:", style = MaterialTheme.typography.labelLarge)
                    ExportFormat.entries.forEach { fmt ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { pendingExportFormat = fmt }
                        ) {
                            RadioButton(selected = pendingExportFormat == fmt, onClick = { pendingExportFormat = fmt })
                            Text(fmt.label)
                        }
                    }

                    Text("Filter Akun Kas:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedAccountId == null,
                            onClick = { selectedAccountId = null },
                            label = { Text("Semua Akun") }
                        )
                        uiState.cashAccounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text(acc.name) }
                            )
                        }
                    }

                    Text("Filter Kategori:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                            label = { Text("Semua Kategori") }
                        )
                        uiState.categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showExportDialog = false
                    val safeName = (uiState.profile?.businessName ?: "Beniago").replace(Regex("[^a-zA-Z0-9]"), "_")
                    val fileName = "Laporan_${safeName}_${System.currentTimeMillis()}.${pendingExportFormat.ext}"
                    exportLauncher.launch(fileName)
                }) { Text("Pilih Folder & Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Batal") }
            }
        )
    }

    // Dialog Detail Transaksi dari Laporan
    selectedDetailTx?.let { detail ->
        val tx = detail.transaction
        AlertDialog(
            onDismissRequest = { selectedDetailTx = null },
            title = { Text(tx.transactionNumber) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Jenis: ${TransactionType.fromName(tx.transactionType).label}")
                    Text("Tanggal: ${DateUtil.formatDateTime(tx.transactionDate, dateFormat)}")
                    Text("Total: ${FinancialCalculator.formatRupiah(tx.grandTotal, currency)}", fontWeight = FontWeight.Bold)
                    if (tx.totalHpp > 0L) Text("HPP: ${FinancialCalculator.formatRupiah(tx.totalHpp, currency)}")
                    if (tx.notes.isNotBlank()) Text("Catatan: ${tx.notes}")
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedDetailTx = null }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun SimpleBarRow(
    label: String,
    value: Long,
    maxValue: Long,
    color: Color,
    currency: String
) {
    val ratio = (value.toFloat() / maxValue.toFloat()).coerceIn(0.02f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(FinancialCalculator.formatRupiah(value, currency), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (value <= 0L) 0f else ratio)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(5.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun ReportMetricRow(
    label: String,
    currentValue: Long,
    previousValue: Long?,
    currency: String,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = FinancialCalculator.formatRupiah(currentValue, currency),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
            )
            if (previousValue != null) {
                val diff = currentValue - previousValue
                val sign = if (diff >= 0L) "+" else ""
                Text(
                    text = "vs lalu: $sign${FinancialCalculator.formatRupiah(diff, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (diff >= 0L) Color(0xFF059669) else MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun computePeriodRange(
    period: ReportPeriodType,
    customStart: Long,
    customEnd: Long,
    weekStartDay: Int
): Pair<Long, Long> {
    val cal = Calendar.getInstance()
    return when (period) {
        ReportPeriodType.DAILY -> DateUtil.startOfToday() to DateUtil.endOfToday()
        ReportPeriodType.WEEKLY -> {
            val targetFirstDay = if (weekStartDay == 7) Calendar.SUNDAY else Calendar.MONDAY
            cal.firstDayOfWeek = targetFirstDay
            cal.set(Calendar.DAY_OF_WEEK, targetFirstDay)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 6)
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            start to cal.timeInMillis
        }
        ReportPeriodType.MONTHLY -> {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            start to cal.timeInMillis
        }
        ReportPeriodType.YEARLY -> {
            cal.set(Calendar.MONTH, Calendar.JANUARY)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.set(Calendar.MONTH, Calendar.DECEMBER)
            cal.set(Calendar.DAY_OF_MONTH, 31)
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            start to cal.timeInMillis
        }
        ReportPeriodType.CUSTOM -> minOf(customStart, customEnd) to maxOf(customStart, customEnd)
    }
}
