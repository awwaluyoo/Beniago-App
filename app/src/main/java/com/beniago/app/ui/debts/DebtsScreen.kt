package com.beniago.app.ui.debts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.beniago.app.data.db.*
import com.beniago.app.domain.calculator.FinancialCalculator
import com.beniago.app.ui.BeniagoUiState
import com.beniago.app.ui.BeniagoViewModel
import com.beniago.app.ui.components.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DebtsScreen(
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel
) {
    val context = LocalContext.current
    val currency = uiState.profile?.currency ?: "IDR"

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Piutang, 1 = Utang
    val activeType = if (selectedTab == 0) DebtType.RECEIVABLE else DebtType.PAYABLE

    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedDebtDetail by remember { mutableStateOf<DebtWithDetails?>(null) }

    val filteredDebts = remember(uiState.debts, activeType) {
        uiState.debts.filter { it.debt.debtType == activeType.name }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Utang & Piutang", fontWeight = FontWeight.Bold) })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Catat ${activeType.label}") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Piutang Pelanggan") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Utang Usaha") })
            }

            if (filteredDebts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Belum ada catatan ${activeType.label.lowercase()}.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filteredDebts, key = { it.debt.id }) { item ->
                        val debt = item.debt
                        val isPaid = debt.status == DebtStatus.PAID.name
                        val isOverdue = !isPaid && debt.dueDate < System.currentTimeMillis()
                        val dueLabel = if (debt.dueType == DueType.DAILY.name && !debt.dueTime.isNullOrBlank()) {
                            "${DateUtil.formatDate(debt.dueDate, uiState.settings.dateFormat)} pukul ${debt.dueTime}"
                        } else {
                            DateUtil.formatDate(debt.dueDate, uiState.settings.dateFormat)
                        }

                        SectionCard(
                            modifier = Modifier.clickable { selectedDebtDetail = item }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.party.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Jatuh Tempo: $dueLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Total: ${FinancialCalculator.formatRupiah(debt.totalAmount, currency)} | Terbayar: ${FinancialCalculator.formatRupiah(debt.paidAmount, currency)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = FinancialCalculator.formatRupiah(debt.remainingAmount, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPaid) Color(0xFF059669) else MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = when (debt.status) {
                                            DebtStatus.PAID.name -> "LUNAS"
                                            DebtStatus.PARTIAL.name -> "CICILAN"
                                            else -> "BELUM LUNAS"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPaid) Color(0xFF059669) else MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog Tambah Utang / Piutang Baru
    if (showCreateDialog) {
        var selectedPartyId by remember { mutableStateOf(uiState.parties.firstOrNull()?.id) }
        var newPartyName by remember { mutableStateOf("") }
        var totalAmount by remember { mutableLongStateOf(0L) }
        var dueType by remember { mutableStateOf(DueType.MONTHLY) }
        var dueDate by remember { mutableLongStateOf(System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000) }
        var dueTime by remember { mutableStateOf("17:00") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Catat ${activeType.label}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Pilih Pihak Terkait:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        uiState.parties.forEach { party ->
                            FilterChip(
                                selected = selectedPartyId == party.id,
                                onClick = {
                                    selectedPartyId = party.id
                                    newPartyName = ""
                                },
                                label = { Text(party.name) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newPartyName,
                        onValueChange = {
                            newPartyName = it
                            if (it.isNotBlank()) selectedPartyId = null
                        },
                        label = { Text("Atau Tulis Nama Baru") },
                        singleLine = true
                    )

                    RupiahInputField(
                        value = totalAmount,
                        onValueChange = { totalAmount = it },
                        label = "Nominal ${activeType.label}"
                    )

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
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(DateUtil.formatDate(dueDate, uiState.settings.dateFormat))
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
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(dueTime)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Keterangan") }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (totalAmount <= 0L) return@Button
                    if (newPartyName.isNotBlank()) {
                        val pType = if (activeType == DebtType.RECEIVABLE) PartyType.CUSTOMER else PartyType.SUPPLIER
                        viewModel.saveParty(newPartyName, pType, "", "") { created ->
                            viewModel.createStandaloneDebt(
                                partyId = created.id,
                                debtType = activeType,
                                totalAmount = totalAmount,
                                dueType = dueType,
                                dueDate = dueDate,
                                dueTime = if (dueType == DueType.DAILY) dueTime else null,
                                notes = notes
                            ) { showCreateDialog = false }
                        }
                    } else if (selectedPartyId != null) {
                        viewModel.createStandaloneDebt(
                            partyId = selectedPartyId!!,
                            debtType = activeType,
                            totalAmount = totalAmount,
                            dueType = dueType,
                            dueDate = dueDate,
                            dueTime = if (dueType == DueType.DAILY) dueTime else null,
                            notes = notes
                        ) { showCreateDialog = false }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Batal") }
            }
        )
    }

    // Dialog Riwayat Cicilan & Pembayaran Tagihan
    selectedDebtDetail?.let { detail ->
        val debt = detail.debt
        var payAmount by remember { mutableLongStateOf(debt.remainingAmount) }
        var selectedAccountId by remember { mutableStateOf(uiState.cashAccounts.firstOrNull()?.id ?: "") }
        var payNotes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { selectedDebtDetail = null },
            title = { Text("${detail.party.name} • Sisa ${FinancialCalculator.formatRupiah(debt.remainingAmount, currency)}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Nilai Awal: ${FinancialCalculator.formatRupiah(debt.totalAmount, currency)}")
                    Text("Sudah Dibayar: ${FinancialCalculator.formatRupiah(debt.paidAmount, currency)}")

                    if (detail.payments.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Riwayat Cicilan:", fontWeight = FontWeight.Bold)
                        detail.payments.forEach { p ->
                            Text("• ${DateUtil.formatDate(p.paymentDate, uiState.settings.dateFormat)}: ${FinancialCalculator.formatRupiah(p.amount, currency)}")
                        }
                    }

                    if (debt.remainingAmount > 0L) {
                        HorizontalDivider()
                        Text("Catat Pembayaran / Cicilan:", fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.cashAccounts.forEach { acc ->
                                FilterChip(
                                    selected = selectedAccountId == acc.id,
                                    onClick = { selectedAccountId = acc.id },
                                    label = { Text(acc.name) }
                                )
                            }
                        }
                        RupiahInputField(
                            value = payAmount,
                            onValueChange = { payAmount = it },
                            label = "Nominal Cicilan"
                        )
                        OutlinedTextField(
                            value = payNotes,
                            onValueChange = { payNotes = it },
                            label = { Text("Catatan Pembayaran") },
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                if (debt.remainingAmount > 0L) {
                    Button(onClick = {
                        if (payAmount > 0L && selectedAccountId.isNotBlank()) {
                            viewModel.recordDebtInstallment(
                                debtId = debt.id,
                                cashAccountId = selectedAccountId,
                                amount = payAmount,
                                paymentDate = System.currentTimeMillis(),
                                notes = payNotes
                            ) { selectedDebtDetail = null }
                        }
                    }) { Text("Simpan Pembayaran") }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedDebtDetail = null }) { Text("Tutup") }
            }
        )
    }
}
