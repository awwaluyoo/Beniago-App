package com.beniago.app.ui.transactions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.beniago.app.data.db.*
import com.beniago.app.data.repository.DebtCreationDraft
import com.beniago.app.data.repository.PaymentSplitDraft
import com.beniago.app.data.repository.TransactionItemDraft
import com.beniago.app.domain.calculator.FinancialCalculator
import com.beniago.app.ui.BeniagoUiState
import com.beniago.app.ui.BeniagoViewModel
import com.beniago.app.ui.components.*
import kotlin.math.max
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel,
    initialFormType: TransactionType? = null,
    onConsumeInitialFormType: () -> Unit = {}
) {
    val currency = uiState.profile?.currency ?: "IDR"
    var selectedFilter by remember { mutableStateOf<TransactionType?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var showCreateForm by remember { mutableStateOf(initialFormType != null) }
    var formInitialType by remember { mutableStateOf(initialFormType ?: TransactionType.SALE) }

    var selectedTxDetail by remember { mutableStateOf<TransactionWithDetails?>(null) }
    var showShiftHistoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialFormType) {
        if (initialFormType != null) {
            formInitialType = initialFormType
            showCreateForm = true
            onConsumeInitialFormType()
        }
    }

    val filteredTransactions = remember(uiState.transactions, selectedFilter, searchQuery) {
        uiState.transactions.filter { item ->
            val matchesType = selectedFilter == null || item.transaction.transactionType == selectedFilter!!.name
            val matchesQuery = searchQuery.isBlank() ||
                item.transaction.transactionNumber.contains(searchQuery, ignoreCase = true) ||
                item.transaction.notes.contains(searchQuery, ignoreCase = true) ||
                (item.category?.name?.contains(searchQuery, ignoreCase = true) == true) ||
                item.items.any { it.itemNameSnapshot.contains(searchQuery, ignoreCase = true) }
            matchesType && matchesQuery
        }
    }

    if (showCreateForm) {
        TransactionFormScreen(
            initialType = formInitialType,
            uiState = uiState,
            viewModel = viewModel,
            onClose = { showCreateForm = false }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transaksi & Shift", fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = { showShiftHistoryDialog = true }) {
                        Icon(Icons.Default.AccessTime, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Riwayat Shift")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    formInitialType = TransactionType.SALE
                    showCreateForm = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Catat Transaksi") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari nomor transaksi, item, atau catatan...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("Semua") }
                    )
                }
                items(TransactionType.entries) { type ->
                    FilterChip(
                        selected = selectedFilter == type,
                        onClick = { selectedFilter = if (selectedFilter == type) null else type },
                        label = { Text(type.label) }
                    )
                }
            }

            if (filteredTransactions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Belum ada transaksi tercatat.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filteredTransactions, key = { it.transaction.id }) { detail ->
                        val tx = detail.transaction
                        val txType = TransactionType.fromName(tx.transactionType)
                        val isVoided = tx.status == TransactionStatus.VOIDED.name
                        val isPositive = txType in listOf(
                            TransactionType.SALE,
                            TransactionType.OTHER_INCOME,
                            TransactionType.OWNER_IN
                        )

                        SectionCard(
                            modifier = Modifier.clickable { selectedTxDetail = detail }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${txType.label} • ${tx.transactionNumber}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isVoided) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = detail.category?.name
                                            ?: detail.items.firstOrNull()?.itemNameSnapshot
                                            ?: tx.notes.ifBlank { txType.label },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = DateUtil.formatDateTime(tx.transactionDate, uiState.settings.dateFormat),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = FinancialCalculator.formatRupiah(tx.grandTotal, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isVoided -> MaterialTheme.colorScheme.outline
                                            isPositive -> Color(0xFF059669)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (isVoided) {
                                        Text(
                                            text = "DIBATALKAN",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else if (detail.payments.size > 1) {
                                        Text(
                                            text = "${detail.payments.size} Metode Bayar",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog Detail & Pembatalan Transaksi
    selectedTxDetail?.let { detail ->
        val tx = detail.transaction
        val txType = TransactionType.fromName(tx.transactionType)
        var showVoidConfirm by remember { mutableStateOf(false) }
        var voidReason by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { selectedTxDetail = null },
            title = { Text("${txType.label} (${tx.transactionNumber})") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Waktu: ${DateUtil.formatDateTime(tx.transactionDate, uiState.settings.dateFormat)}")
                    if (detail.category != null) Text("Kategori: ${detail.category.name}")
                    if (detail.party != null) Text("Pihak Terkait: ${detail.party.name}")
                    if (tx.shiftId != null) Text("Terkait Shift: Ya")

                    if (detail.items.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Rincian Item:", fontWeight = FontWeight.Bold)
                        detail.items.forEach { item ->
                            Text("• ${item.itemNameSnapshot} (${item.quantity} ${item.unit}) = ${FinancialCalculator.formatRupiah(item.lineTotal, currency)}")
                            if (item.hppTotal > 0L) {
                                Text(
                                    text = "  HPP Tercatat: ${FinancialCalculator.formatRupiah(item.hppTotal, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (detail.payments.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Rincian Pembayaran:", fontWeight = FontWeight.Bold)
                        val accountMap = uiState.cashAccounts.associateBy { it.id }
                        val methodMap = uiState.paymentMethods.associateBy { it.id }
                        detail.payments.forEach { pay ->
                            val accName = accountMap[pay.cashAccountId]?.name ?: "Akun Kas"
                            val mName = methodMap[pay.paymentMethodId]?.name ?: ""
                            Text("• $accName ($mName): ${FinancialCalculator.formatRupiah(pay.amount, currency)} ${pay.notes}")
                        }
                    }

                    HorizontalDivider()
                    Text(
                        text = "Total Transaksi: ${FinancialCalculator.formatRupiah(tx.grandTotal, currency)}",
                        fontWeight = FontWeight.Bold
                    )
                    if (tx.notes.isNotBlank()) Text("Catatan: ${tx.notes}")

                    if (showVoidConfirm) {
                        OutlinedTextField(
                            value = voidReason,
                            onValueChange = { voidReason = it },
                            label = { Text("Alasan Pembatalan") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                if (tx.status == TransactionStatus.COMPLETED.name) {
                    if (!showVoidConfirm) {
                        TextButton(onClick = { showVoidConfirm = true }) {
                            Text("Batalkan Transaksi", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            onClick = {
                                viewModel.voidTransaction(tx.id, voidReason)
                                selectedTxDetail = null
                            }
                        ) { Text("Konfirmasi Batal") }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedTxDetail = null }) { Text("Tutup") }
            }
        )
    }

    // Dialog Riwayat Shift
    if (showShiftHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showShiftHistoryDialog = false },
            title = { Text("Riwayat Shift Kasir") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.allShifts.isEmpty()) {
                        Text("Belum ada riwayat shift.")
                    } else {
                        uiState.allShifts.forEach { shift ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${shift.shiftName} (${shift.status})", fontWeight = FontWeight.Bold)
                                    Text("Mulai: ${DateUtil.formatDateTime(shift.startTime, uiState.settings.dateFormat)}", style = MaterialTheme.typography.bodySmall)
                                    if (shift.endTime != null) {
                                        Text("Selesai: ${DateUtil.formatDateTime(shift.endTime, uiState.settings.dateFormat)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("Modal Awal: ${FinancialCalculator.formatRupiah(shift.openingCash, currency)}", style = MaterialTheme.typography.bodySmall)
                                    Text("Kas Seharusnya: ${FinancialCalculator.formatRupiah(shift.expectedCash, currency)}", style = MaterialTheme.typography.bodySmall)
                                    if (shift.actualCash != null) {
                                        Text("Kas Aktual: ${FinancialCalculator.formatRupiah(shift.actualCash, currency)}", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = "Selisih Kas: ${FinancialCalculator.formatRupiah(shift.cashDifference ?: 0L, currency)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if ((shift.cashDifference ?: 0L) == 0L) Color(0xFF059669) else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShiftHistoryDialog = false }) { Text("Tutup") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormScreen(
    initialType: TransactionType,
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val currency = uiState.profile?.currency ?: "IDR"

    var selectedType by remember { mutableStateOf(initialType) }
    var isDetailedMode by remember {
        mutableStateOf(initialType in listOf(TransactionType.SALE, TransactionType.PURCHASE, TransactionType.STOCK_ADJUSTMENT, TransactionType.WASTE))
    }
    var transactionDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var notes by remember { mutableStateOf("") }
    var attachToShift by remember { mutableStateOf(uiState.activeShift != null) }

    // Kategori & Pihak
    val matchingCategories = remember(uiState.categories, selectedType) {
        uiState.categories.filter { it.categoryType == selectedType.name }.ifEmpty { uiState.categories }
    }
    var selectedCategoryId by remember(matchingCategories) {
        mutableStateOf(matchingCategories.firstOrNull()?.id)
    }
    var selectedPartyId by remember { mutableStateOf<String?>(null) }

    // Mode Ringkas
    var simpleAmount by remember { mutableLongStateOf(0L) }

    // Mode Terperinci (Daftar Item)
    var itemDrafts by remember { mutableStateOf(listOf<TransactionItemDraft>()) }
    var discountTotal by remember { mutableLongStateOf(0L) }
    var taxTotal by remember { mutableLongStateOf(0L) }

    // Multi-Metode Pembayaran
    val defaultAccount = uiState.cashAccounts.firstOrNull()
    val defaultMethod = uiState.paymentMethods.firstOrNull()
    var paymentRows by remember(defaultAccount, defaultMethod) {
        mutableStateOf(
            if (defaultAccount != null) {
                listOf(PaymentSplitDraft(defaultAccount.id, defaultMethod?.id, 0L))
            } else emptyList()
        )
    }
    var destinationAccountId by remember(uiState.cashAccounts) {
        mutableStateOf(uiState.cashAccounts.getOrNull(1)?.id ?: uiState.cashAccounts.firstOrNull()?.id)
    }

    // Utang / Piutang Tempo
    var isCreditTempo by remember { mutableStateOf(false) }
    var dueType by remember { mutableStateOf(DueType.MONTHLY) }
    var dueDate by remember { mutableLongStateOf(System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000) }
    var dueTime by remember { mutableStateOf("17:00") }

    // Dialog Tambah Item & Tambah Kontak Cepat
    var showAddItemDialog by remember { mutableStateOf(false) }
    var showQuickPartyDialog by remember { mutableStateOf(false) }

    val calculatedSubtotal = if (isDetailedMode) {
        itemDrafts.sumOf { max(0L, (it.quantity * it.unitPrice.toDouble()).roundToLong() - it.discount) }
    } else simpleAmount

    val grandTotal = max(0L, calculatedSubtotal - discountTotal + taxTotal)

    // Sinkronkan pembayaran pertama otomatis jika hanya ada 1 metode bayar dan bukan kredit tempo
    LaunchedEffect(grandTotal, paymentRows.size, isCreditTempo) {
        if (paymentRows.size == 1 && !isCreditTempo) {
            paymentRows = listOf(paymentRows.first().copy(amount = grandTotal))
        }
    }

    val totalPaid = paymentRows.sumOf { it.amount }
    val remainingUnpaid = grandTotal - totalPaid

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Catat ${selectedType.label}", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Kembali")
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
            // Pilih Jenis Transaksi
            SectionCard {
                Text("Jenis Transaksi", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TransactionType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                isDetailedMode = type in listOf(
                                    TransactionType.SALE,
                                    TransactionType.PURCHASE,
                                    TransactionType.STOCK_ADJUSTMENT,
                                    TransactionType.WASTE
                                )
                            },
                            label = { Text(type.label) }
                        )
                    }
                }

                // Pilihan Cara Pencatatan: Ringkas vs Terperinci
                if (selectedType !in listOf(TransactionType.TRANSFER, TransactionType.STOCK_ADJUSTMENT, TransactionType.WASTE)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isDetailedMode,
                            onClick = { isDetailedMode = false },
                            label = { Text("Mode Ringkas (Nominal)") }
                        )
                        FilterChip(
                            selected = isDetailedMode,
                            onClick = { isDetailedMode = true },
                            label = { Text("Mode Terperinci (Item)") }
                        )
                    }
                }

                // Tanggal & Jam Transaksi
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { DateUtil.showDatePicker(context, transactionDate) { transactionDate = it } },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(DateUtil.formatDate(transactionDate, uiState.settings.dateFormat))
                    }
                    OutlinedButton(
                        onClick = {
                            DateUtil.showTimePicker(context, transactionDate) { updatedMillis, _ ->
                                transactionDate = updatedMillis
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(DateUtil.formatDateTime(transactionDate).takeLast(5))
                    }
                }

                // Kaitan ke Shift Aktif
                if (uiState.activeShift != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Masukkan ke Shift Aktif (${uiState.activeShift.shiftName})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Switch(checked = attachToShift, onCheckedChange = { attachToShift = it })
                    }
                } else {
                    Text(
                        text = "Catatan: Tidak ada shift aktif. Transaksi tetap tercatat di buku kas utama.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Input Nominal (Mode Ringkas) atau Rincian Item (Mode Terperinci)
            SectionCard {
                if (!isDetailedMode) {
                    Text("Nominal & Kategori", style = MaterialTheme.typography.titleSmall)
                    RupiahInputField(
                        value = simpleAmount,
                        onValueChange = { simpleAmount = it },
                        label = "Nominal ${selectedType.label}"
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rincian Produk / Jasa", style = MaterialTheme.typography.titleSmall)
                        FilledTonalButton(onClick = { showAddItemDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Tambah Item")
                        }
                    }

                    if (itemDrafts.isEmpty()) {
                        Text(
                            text = "Belum ada barang/jasa ditambahkan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        itemDrafts.forEachIndexed { idx, draft ->
                            val rowTotal = max(0L, (draft.quantity * draft.unitPrice.toDouble()).roundToLong() - draft.discount)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(draft.itemName, fontWeight = FontWeight.SemiBold)
                                    val qtyLabel = if (selectedType == TransactionType.STOCK_ADJUSTMENT) {
                                        "Stok Fisik Baru: ${draft.quantity} ${draft.unit}"
                                    } else {
                                        "${draft.quantity} ${draft.unit} × ${FinancialCalculator.formatRupiah(draft.unitPrice, currency)}"
                                    }
                                    Text(qtyLabel, style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = FinancialCalculator.formatRupiah(rowTotal, currency),
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(onClick = {
                                    itemDrafts = itemDrafts.toMutableList().apply { removeAt(idx) }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    if (selectedType in listOf(TransactionType.SALE, TransactionType.PURCHASE)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RupiahInputField(
                                value = discountTotal,
                                onValueChange = { discountTotal = it },
                                label = "Diskon Total",
                                modifier = Modifier.weight(1f)
                            )
                            RupiahInputField(
                                value = taxTotal,
                                onValueChange = { taxTotal = it },
                                label = "Pajak / Biaya Tambahan",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Pilih Kategori
                if (matchingCategories.isNotEmpty() && selectedType != TransactionType.TRANSFER) {
                    Text("Kategori", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        matchingCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }

                if (selectedType !in listOf(TransactionType.STOCK_ADJUSTMENT, TransactionType.WASTE)) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Tagihan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = FinancialCalculator.formatRupiah(grandTotal, currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Bagian Pembayaran (Mendukung Multi-Metode Pembayaran & Transfer Antar Akun)
            if (selectedType == TransactionType.TRANSFER) {
                SectionCard {
                    Text("Akun Asal & Tujuan Pemindahan Kas", style = MaterialTheme.typography.titleSmall)
                    val sourceId = paymentRows.firstOrNull()?.cashAccountId
                    Text("Dari Akun:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        uiState.cashAccounts.forEach { acc ->
                            FilterChip(
                                selected = sourceId == acc.id,
                                onClick = {
                                    paymentRows = listOf(PaymentSplitDraft(acc.id, defaultMethod?.id, grandTotal))
                                },
                                label = { Text(acc.name) }
                            )
                        }
                    }
                    Text("Ke Akun Tujuan:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        uiState.cashAccounts.forEach { acc ->
                            FilterChip(
                                selected = destinationAccountId == acc.id,
                                onClick = { destinationAccountId = acc.id },
                                label = { Text(acc.name) }
                            )
                        }
                    }
                }
            } else if (selectedType !in listOf(TransactionType.STOCK_ADJUSTMENT, TransactionType.WASTE)) {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pembayaran (Bisa Multi-Metode)", style = MaterialTheme.typography.titleSmall)
                        TextButton(
                            onClick = {
                                val fallbackAcc = uiState.cashAccounts.firstOrNull() ?: return@TextButton
                                val fallbackMethod = uiState.paymentMethods.firstOrNull()
                                paymentRows = paymentRows + PaymentSplitDraft(
                                    cashAccountId = fallbackAcc.id,
                                    paymentMethodId = fallbackMethod?.id,
                                    amount = max(0L, remainingUnpaid)
                                )
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Text("Tambah Metode")
                        }
                    }

                    paymentRows.forEachIndexed { idx, row ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Pembayaran #${idx + 1}", style = MaterialTheme.typography.labelMedium)
                                    if (paymentRows.size > 1) {
                                        IconButton(
                                            onClick = {
                                                paymentRows = paymentRows.toMutableList().apply { removeAt(idx) }
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Hapus metode")
                                        }
                                    }
                                }

                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    uiState.cashAccounts.forEach { acc ->
                                        FilterChip(
                                            selected = row.cashAccountId == acc.id,
                                            onClick = {
                                                paymentRows = paymentRows.toMutableList().apply {
                                                    set(idx, row.copy(cashAccountId = acc.id))
                                                }
                                            },
                                            label = { Text(acc.name) }
                                        )
                                    }
                                }

                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    uiState.paymentMethods.forEach { method ->
                                        FilterChip(
                                            selected = row.paymentMethodId == method.id,
                                            onClick = {
                                                paymentRows = paymentRows.toMutableList().apply {
                                                    set(idx, row.copy(paymentMethodId = method.id))
                                                }
                                            },
                                            label = { Text(method.name) }
                                        )
                                    }
                                }

                                RupiahInputField(
                                    value = row.amount,
                                    onValueChange = { newAmount ->
                                        paymentRows = paymentRows.toMutableList().apply {
                                            set(idx, row.copy(amount = newAmount))
                                        }
                                    },
                                    label = "Nominal Dibayar"
                                )
                            }
                        }
                    }

                    // Opsi Catat Sisa Sebagai Utang / Piutang Tempo
                    if (selectedType in listOf(TransactionType.SALE, TransactionType.PURCHASE, TransactionType.EXPENSE)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Catat Sisa sebagai Utang / Piutang", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Sisa belum dibayar: ${FinancialCalculator.formatRupiah(max(0L, remainingUnpaid), currency)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Switch(checked = isCreditTempo, onCheckedChange = { isCreditTempo = it })
                        }

                        if (isCreditTempo) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Pelanggan / Pemasok *", style = MaterialTheme.typography.labelLarge)
                                TextButton(onClick = { showQuickPartyDialog = true }) {
                                    Text("+ Kontak Baru")
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                uiState.parties.forEach { party ->
                                    FilterChip(
                                        selected = selectedPartyId == party.id,
                                        onClick = { selectedPartyId = party.id },
                                        label = { Text(party.name) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = dueType == DueType.DAILY,
                                    onClick = { dueType = DueType.DAILY },
                                    label = { Text("Tempo Harian") }
                                )
                                FilterChip(
                                    selected = dueType == DueType.MONTHLY,
                                    onClick = { dueType = DueType.MONTHLY },
                                    label = { Text("Tempo Bulanan") }
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { DateUtil.showDatePicker(context, dueDate) { dueDate = it } },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Jatuh Tempo: ${DateUtil.formatDate(dueDate, uiState.settings.dateFormat)}")
                                }
                                if (dueType == DueType.DAILY) {
                                    OutlinedButton(
                                        onClick = {
                                            DateUtil.showTimePicker(context, dueDate) { updated, formatted ->
                                                dueDate = updated
                                                dueTime = formatted
                                            }
                                        }
                                    ) {
                                        Text("Jam $dueTime")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Keterangan / Catatan Transaksi") },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val activePayments = paymentRows.filter { it.amount > 0L }
                    val debtDraft = if (isCreditTempo) {
                        val pId = selectedPartyId
                        if (pId == null) {
                            viewModel.showFeedback("Pilih pelanggan/pemasok untuk transaksi utang/piutang.")
                            return@Button
                        }
                        DebtCreationDraft(
                            partyId = pId,
                            dueType = dueType,
                            dueDate = dueDate,
                            dueTime = if (dueType == DueType.DAILY) dueTime else null,
                            notes = notes
                        )
                    } else null

                    viewModel.recordTransaction(
                        type = selectedType,
                        transactionDate = transactionDate,
                        categoryId = selectedCategoryId,
                        partyId = selectedPartyId,
                        simpleAmount = if (!isDetailedMode) simpleAmount else null,
                        items = if (isDetailedMode) itemDrafts else emptyList(),
                        discountTotal = discountTotal,
                        taxTotal = taxTotal,
                        payments = activePayments,
                        destinationAccountIdForTransfer = destinationAccountId,
                        debtDraft = debtDraft,
                        notes = notes,
                        attachToActiveShift = attachToShift,
                        onSuccess = onClose
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Simpan Transaksi", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    // Dialog Tambah Item Terperinci
    if (showAddItemDialog) {
        var selectedProduct by remember { mutableStateOf<ProductEntity?>(null) }
        var customItemName by remember { mutableStateOf("") }
        var qty by remember { mutableDoubleStateOf(1.0) }
        var unit by remember { mutableStateOf("pcs") }
        var unitPrice by remember { mutableLongStateOf(0L) }
        var itemDiscount by remember { mutableLongStateOf(0L) }
        var itemNotes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddItemDialog = false },
            title = { Text("Pilih Produk / Item") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.products.isNotEmpty()) {
                        Text("Pilih dari Daftar Produk:", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.products.forEach { prod ->
                                FilterChip(
                                    selected = selectedProduct?.id == prod.id,
                                    onClick = {
                                        selectedProduct = prod
                                        customItemName = prod.name
                                        unit = prod.unit
                                        unitPrice = if (selectedType == TransactionType.PURCHASE) prod.averageCost else prod.sellingPrice
                                        if (selectedType == TransactionType.STOCK_ADJUSTMENT) qty = prod.currentStock
                                    },
                                    label = { Text("${prod.name} (${prod.currentStock})") }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customItemName,
                        onValueChange = {
                            customItemName = it
                            if (selectedProduct?.name != it) selectedProduct = null
                        },
                        label = { Text("Nama Barang / Jasa") },
                        singleLine = true
                    )

                    DoubleInputField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = if (selectedType == TransactionType.STOCK_ADJUSTMENT) "Stok Fisik Baru" else "Jumlah",
                        suffix = unit
                    )

                    if (selectedType !in listOf(TransactionType.STOCK_ADJUSTMENT, TransactionType.WASTE)) {
                        RupiahInputField(
                            value = unitPrice,
                            onValueChange = { unitPrice = it },
                            label = if (selectedType == TransactionType.PURCHASE) "Harga Beli Satuan" else "Harga Jual Satuan"
                        )
                        RupiahInputField(
                            value = itemDiscount,
                            onValueChange = { itemDiscount = it },
                            label = "Diskon Item (Opsional)"
                        )
                    }

                    OutlinedTextField(
                        value = itemNotes,
                        onValueChange = { itemNotes = it },
                        label = { Text("Catatan Item (Opsional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (customItemName.isNotBlank() && qty > 0.0) {
                        itemDrafts = itemDrafts + TransactionItemDraft(
                            productId = selectedProduct?.id,
                            itemName = customItemName.trim(),
                            quantity = qty,
                            unit = unit,
                            unitPrice = unitPrice,
                            discount = itemDiscount,
                            notes = itemNotes
                        )
                        showAddItemDialog = false
                    }
                }) { Text("Tambahkan") }
            },
            dismissButton = {
                TextButton(onClick = { showAddItemDialog = false }) { Text("Batal") }
            }
        )
    }

    // Dialog Tambah Kontak Cepat
    if (showQuickPartyDialog) {
        var partyName by remember { mutableStateOf("") }
        var partyPhone by remember { mutableStateOf("") }
        val defaultPartyType = if (selectedType == TransactionType.SALE) PartyType.CUSTOMER else PartyType.SUPPLIER

        AlertDialog(
            onDismissRequest = { showQuickPartyDialog = false },
            title = { Text("Tambah ${defaultPartyType.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = partyName,
                        onValueChange = { partyName = it },
                        label = { Text("Nama ${defaultPartyType.label}") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = partyPhone,
                        onValueChange = { partyPhone = it },
                        label = { Text("Nomor HP (Opsional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (partyName.isNotBlank()) {
                        viewModel.saveParty(partyName, defaultPartyType, partyPhone, "") { created ->
                            selectedPartyId = created.id
                        }
                        showQuickPartyDialog = false
                    }
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickPartyDialog = false }) { Text("Batal") }
            }
        )
    }
}
