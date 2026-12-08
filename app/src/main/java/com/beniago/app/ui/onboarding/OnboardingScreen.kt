package com.beniago.app.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.beniago.app.data.db.HppMethod
import com.beniago.app.data.db.ProductType
import com.beniago.app.data.repository.InitialProductDraft
import com.beniago.app.ui.BeniagoViewModel
import com.beniago.app.ui.components.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(viewModel: BeniagoViewModel) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var ownerName by remember { mutableStateOf("") }
    var businessName by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("Makanan & Minuman") }
    var customType by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var logoPath by remember { mutableStateOf<String?>(null) }

    var accountName by remember { mutableStateOf("Kas Utama") }
    var accountType by remember { mutableStateOf("CASH") }
    var openingCash by remember { mutableLongStateOf(0L) }
    var openingDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var defaultHpp by remember { mutableStateOf(HppMethod.AUTO_AVERAGE) }

    var useInitialStock by remember { mutableStateOf(false) }
    var initialProducts by remember { mutableStateOf(listOf<InitialProductDraft>()) }

    var showAddProductDialog by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            logoPath = LocalLogoStorage.saveUriToInternalLogos(context, uri)
        }
    }

    val businessTypes = listOf(
        "Makanan & Minuman",
        "Toko & Retail",
        "Usaha Jasa",
        "Produksi",
        "Perdagangan",
        "Lainnya"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Pengaturan Awal Beniago", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Siapkan identitas usaha, saldo kas pembuka, dan persediaan awal. Semua data tersimpan 100% offline di HP Anda.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 1. Identitas Usaha
            SectionCard {
                Text("1. Identitas Usaha", style = MaterialTheme.typography.titleMedium)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BusinessLogoAvatar(
                        logoPath = logoPath,
                        businessName = businessName.ifBlank { "Beniago" },
                        size = 56.dp
                    )
                    OutlinedButton(onClick = { logoPicker.launch("image/*") }) {
                        Text(if (logoPath == null) "Pilih Logo Usaha (Opsional)" else "Ganti Logo")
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    businessTypes.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type) }
                        )
                    }
                }

                if (selectedType == "Lainnya") {
                    OutlinedTextField(
                        value = customType,
                        onValueChange = { customType = it },
                        label = { Text("Tulis Jenis Usaha Anda") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Nomor Telepon (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Alamat Usaha (Opsional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 2. Saldo Awal Kas & Metode HPP
            SectionCard {
                Text("2. Saldo Pembuka Kas & Metode HPP", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Saldo awal dicatat sebagai saldo pembuka akun kas, bukan pendapatan penjualan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = accountName,
                    onValueChange = { accountName = it },
                    label = { Text("Nama Akun Kas / Rekening Awal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CASH" to "Tunai", "BANK" to "Rekening Bank", "EWALLET" to "E-Wallet").forEach { (code, label) ->
                        FilterChip(
                            selected = accountType == code,
                            onClick = { accountType = code },
                            label = { Text(label) }
                        )
                    }
                }

                RupiahInputField(
                    value = openingCash,
                    onValueChange = { openingCash = it },
                    label = "Saldo Awal Kas"
                )

                OutlinedTextField(
                    value = DateUtil.formatDate(openingDate),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Tanggal Saldo Awal") },
                    trailingIcon = {
                        IconButton(onClick = {
                            DateUtil.showDatePicker(context, openingDate) { openingDate = it }
                        }) {
                            Icon(Icons.Default.CalendarToday, contentDescription = "Pilih tanggal")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            DateUtil.showDatePicker(context, openingDate) { openingDate = it }
                        }
                )

                Text("Metode HPP Bawaan", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(HppMethod.AUTO_AVERAGE, HppMethod.MANUAL).forEach { method ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { defaultHpp = method }
                        ) {
                            RadioButton(
                                selected = defaultHpp == method,
                                onClick = { defaultHpp = method }
                            )
                            Text(method.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // 3. Stok Awal (Opsional)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("3. Data Stok Awal (Opsional)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Lewati jika usaha jasa atau ingin mengisi stok nanti.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = useInitialStock,
                        onCheckedChange = { useInitialStock = it }
                    )
                }

                if (useInitialStock) {
                    OutlinedButton(
                        onClick = { showAddProductDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Barang / Bahan Awal")
                    }

                    initialProducts.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Stok: ${item.initialStock} ${item.unit} | Modal: Rp${item.unitCost} | Jual: Rp${item.sellingPrice}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(onClick = {
                                initialProducts = initialProducts.toMutableList().apply { removeAt(index) }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = {
                    if (businessName.isBlank()) {
                        errorText = "Nama usaha wajib diisi terlebih dahulu."
                        return@Button
                    }
                    errorText = null
                    val finalBusinessType = if (selectedType == "Lainnya") {
                        customType.ifBlank { "Usaha Umum" }
                    } else selectedType

                    viewModel.completeOnboarding(
                        ownerName = ownerName,
                        businessName = businessName,
                        businessType = finalBusinessType,
                        phone = phone,
                        address = address,
                        logoPath = logoPath,
                        accountName = accountName,
                        accountType = accountType,
                        openingCash = openingCash,
                        openingDate = openingDate,
                        defaultHppMethod = defaultHpp,
                        initialProducts = if (useInitialStock) initialProducts else emptyList()
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Mulai Gunakan Beniago", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAddProductDialog) {
        var prodName by remember { mutableStateOf("") }
        var prodType by remember { mutableStateOf(ProductType.GOODS) }
        var unit by remember { mutableStateOf("pcs") }
        var stock by remember { mutableDoubleStateOf(0.0) }
        var cost by remember { mutableLongStateOf(0L) }
        var price by remember { mutableLongStateOf(0L) }
        var minStock by remember { mutableDoubleStateOf(0.0) }

        AlertDialog(
            onDismissRequest = { showAddProductDialog = false },
            title = { Text("Tambah Stok Awal") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = prodName,
                        onValueChange = { prodName = it },
                        label = { Text("Nama Barang / Bahan") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(ProductType.GOODS to "Barang", ProductType.RAW_MATERIAL to "Bahan Baku").forEach { (t, lbl) ->
                            FilterChip(
                                selected = prodType == t,
                                onClick = { prodType = t },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Satuan (pcs, kg, liter, porsi)") },
                        singleLine = true
                    )
                    DoubleInputField(value = stock, onValueChange = { stock = it }, label = "Jumlah Stok Awal")
                    RupiahInputField(value = cost, onValueChange = { cost = it }, label = "Harga Modal / HPP Satuan")
                    RupiahInputField(value = price, onValueChange = { price = it }, label = "Harga Jual Satuan")
                    DoubleInputField(value = minStock, onValueChange = { minStock = it }, label = "Batas Stok Minimum")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (prodName.isNotBlank()) {
                            initialProducts = initialProducts + InitialProductDraft(
                                name = prodName.trim(),
                                productType = prodType,
                                unit = unit.ifBlank { "pcs" },
                                initialStock = stock,
                                unitCost = cost,
                                sellingPrice = price,
                                minimumStock = minStock
                            )
                            showAddProductDialog = false
                        }
                    }
                ) { Text("Tambahkan") }
            },
            dismissButton = {
                TextButton(onClick = { showAddProductDialog = false }) { Text("Batal") }
            }
        )
    }
}
