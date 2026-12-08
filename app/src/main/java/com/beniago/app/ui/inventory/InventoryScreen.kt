package com.beniago.app.ui.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.beniago.app.data.db.*
import com.beniago.app.data.repository.RecipeIngredientDraft
import com.beniago.app.domain.calculator.FinancialCalculator
import com.beniago.app.ui.BeniagoUiState
import com.beniago.app.ui.BeniagoViewModel
import com.beniago.app.ui.components.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(
    uiState: BeniagoUiState,
    viewModel: BeniagoViewModel
) {
    val currency = uiState.profile?.currency ?: "IDR"
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showLowStockOnly by remember { mutableStateOf(false) }

    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showProductForm by remember { mutableStateOf(false) }
    var recipeTargetProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val filteredProducts = remember(uiState.products, searchQuery, showLowStockOnly) {
        uiState.products.filter { prod ->
            val matchQuery = searchQuery.isBlank() ||
                prod.name.contains(searchQuery, ignoreCase = true) ||
                prod.sku.contains(searchQuery, ignoreCase = true)
            val matchLow = !showLowStockOnly || (prod.trackStock && prod.currentStock <= prod.minimumStock)
            matchQuery && matchLow
        }
    }

    val productNameMap = remember(uiState.products) {
        uiState.products.associate { it.id to it.name }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stok, Produk & HPP", fontWeight = FontWeight.Bold) }
            )
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showProductForm = true
                    },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Produk / Jasa") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Daftar Produk (${uiState.products.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Riwayat Mutasi (${uiState.stockMovements.size})") })
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari nama produk, bahan, atau SKU...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showLowStockOnly,
                            onClick = { showLowStockOnly = false },
                            label = { Text("Semua Item") }
                        )
                        FilterChip(
                            selected = showLowStockOnly,
                            onClick = { showLowStockOnly = true },
                            label = { Text("Stok Minimum (${uiState.lowStockProducts.size})") }
                        )
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        items(filteredProducts, key = { it.id }) { prod ->
                            val isLow = prod.trackStock && prod.currentStock <= prod.minimumStock
                            val activeHpp = if (prod.hppMethod == HppMethod.MANUAL.name) prod.manualHpp else prod.averageCost
                            val prodType = ProductType.fromName(prod.productType)
                            val hppMethod = HppMethod.fromName(prod.hppMethod)

                            SectionCard(
                                modifier = Modifier.clickable {
                                    editingProduct = prod
                                    showProductForm = true
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${prodType.label} • ${hppMethod.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "HPP: ${FinancialCalculator.formatRupiah(activeHpp, currency)} | Jual: ${FinancialCalculator.formatRupiah(prod.sellingPrice, currency)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }

                                    if (prod.trackStock) {
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "${prod.currentStock} ${prod.unit}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isLow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                            )
                                            if (isLow) {
                                                Text(
                                                    text = "Stok Tipis",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    } else {
                                        AssistChip(onClick = {}, label = { Text("Non-Stok") })
                                    }
                                }

                                if (prod.productType == ProductType.FINISHED_GOOD.name || prod.hppMethod == HppMethod.AUTO_RECIPE.name) {
                                    OutlinedButton(
                                        onClick = { recipeTargetProduct = prod },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.RestaurantMenu, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Atur Resep & Hitung HPP Bahan")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Tab Riwayat Pergerakan Stok
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.stockMovements, key = { it.id }) { mov ->
                        val movType = StockMovementType.entries.firstOrNull { it.name == mov.movementType }
                        val isIn = mov.quantityIn > 0.0
                        SectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = productNameMap[mov.productId] ?: "Produk",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${movType?.label ?: mov.movementType} • ${DateUtil.formatDateTime(mov.movementDate, uiState.settings.dateFormat)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (mov.notes.isNotBlank()) {
                                        Text(mov.notes, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                Text(
                                    text = if (isIn) "+${mov.quantityIn}" else "-${mov.quantityOut}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog Tambah / Edit Produk & Jasa
    if (showProductForm) {
        val existing = editingProduct
        var name by remember { mutableStateOf(existing?.name ?: "") }
        var sku by remember { mutableStateOf(existing?.sku ?: "") }
        var productType by remember { mutableStateOf(ProductType.fromName(existing?.productType ?: ProductType.GOODS.name)) }
        var unit by remember { mutableStateOf(existing?.unit ?: "pcs") }
        var trackStock by remember { mutableStateOf(existing?.trackStock ?: true) }
        var hppMethod by remember { mutableStateOf(HppMethod.fromName(existing?.hppMethod ?: uiState.settings.defaultHppMethod)) }
        var manualHpp by remember { mutableLongStateOf(existing?.manualHpp ?: 0L) }
        var sellingPrice by remember { mutableLongStateOf(existing?.sellingPrice ?: 0L) }
        var minStock by remember { mutableDoubleStateOf(existing?.minimumStock ?: 0.0) }
        var initialStock by remember { mutableDoubleStateOf(existing?.currentStock ?: 0.0) }

        AlertDialog(
            onDismissRequest = { showProductForm = false },
            title = { Text(if (existing == null) "Tambah Produk / Jasa" else "Edit Produk / Jasa") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Produk / Bahan / Jasa *") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("Kode SKU / Barcode (Opsional)") },
                        singleLine = true
                    )
                    Text("Jenis Item", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProductType.entries.forEach { t ->
                            FilterChip(
                                selected = productType == t,
                                onClick = {
                                    productType = t
                                    if (t == ProductType.SERVICE) trackStock = false
                                    if (t == ProductType.FINISHED_GOOD) hppMethod = HppMethod.AUTO_RECIPE
                                },
                                label = { Text(t.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Satuan (pcs, porsi, kg, gram, liter)") },
                        singleLine = true
                    )

                    if (productType != ProductType.SERVICE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Lacak Jumlah Stok", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = trackStock, onCheckedChange = { trackStock = it })
                        }
                    }

                    if (trackStock) {
                        if (existing == null) {
                            DoubleInputField(
                                value = initialStock,
                                onValueChange = { initialStock = it },
                                label = "Stok Awal Saat Ini",
                                suffix = unit
                            )
                        }
                        DoubleInputField(
                            value = minStock,
                            onValueChange = { minStock = it },
                            label = "Peringatan Stok Minimum",
                            suffix = unit
                        )
                    }

                    Text("Metode Perhitungan HPP", style = MaterialTheme.typography.labelMedium)
                    Column {
                        HppMethod.entries.forEach { method ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { hppMethod = method }
                            ) {
                                RadioButton(selected = hppMethod == method, onClick = { hppMethod = method })
                                Text(method.label, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    if (hppMethod == HppMethod.MANUAL || (existing == null && initialStock > 0.0)) {
                        RupiahInputField(
                            value = manualHpp,
                            onValueChange = { manualHpp = it },
                            label = if (hppMethod == HppMethod.MANUAL) "Nilai HPP Manual per $unit" else "Harga Modal Awal per $unit"
                        )
                    }

                    RupiahInputField(
                        value = sellingPrice,
                        onValueChange = { sellingPrice = it },
                        label = "Harga Jual per $unit"
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val businessId = uiState.profile?.id ?: return@Button
                    if (name.isBlank()) return@Button

                    val productEntity = if (existing != null) {
                        existing.copy(
                            name = name.trim(),
                            sku = sku.trim(),
                            productType = productType.name,
                            unit = unit.ifBlank { "pcs" },
                            trackStock = trackStock,
                            hppMethod = hppMethod.name,
                            manualHpp = manualHpp,
                            sellingPrice = sellingPrice,
                            minimumStock = minStock
                        )
                    } else {
                        ProductEntity(
                            businessId = businessId,
                            name = name.trim(),
                            sku = sku.trim(),
                            productType = productType.name,
                            unit = unit.ifBlank { "pcs" },
                            trackStock = trackStock,
                            hppMethod = hppMethod.name,
                            manualHpp = manualHpp,
                            averageCost = manualHpp,
                            sellingPrice = sellingPrice,
                            minimumStock = minStock,
                            currentStock = if (trackStock) initialStock else 0.0
                        )
                    }
                    viewModel.saveProduct(productEntity) { showProductForm = false }
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showProductForm = false }) { Text("Batal") }
            }
        )
    }

    // Dialog Resep & HPP Otomatis dengan Susut (Waste %)
    recipeTargetProduct?.let { targetProd ->
        val existingRecipe = uiState.recipes.firstOrNull { it.recipe.productId == targetProd.id }
        var recipeName by remember { mutableStateOf(existingRecipe?.recipe?.recipeName ?: "Resep ${targetProd.name}") }
        var outputQty by remember { mutableDoubleStateOf(existingRecipe?.recipe?.outputQuantity ?: 1.0) }
        var outputUnit by remember { mutableStateOf(existingRecipe?.recipe?.outputUnit ?: targetProd.unit) }
        var ingredients by remember {
            mutableStateOf(
                existingRecipe?.items?.map {
                    RecipeIngredientDraft(
                        componentProductId = it.componentProductId,
                        quantity = it.quantity,
                        unit = it.unit,
                        wastePercentage = it.wastePercentage,
                        notes = it.notes
                    )
                } ?: emptyList()
            )
        }

        val availableMaterials = uiState.products.filter { it.id != targetProd.id }
        var selectedMaterialId by remember(availableMaterials) {
            mutableStateOf(availableMaterials.firstOrNull()?.id)
        }
        var ingQty by remember { mutableDoubleStateOf(0.0) }
        var ingWaste by remember { mutableDoubleStateOf(0.0) }

        val productMap = remember(uiState.products) { uiState.products.associateBy { it.id } }
        val previewHpp = remember(outputQty, ingredients, productMap) {
            FinancialCalculator.calculateRecipeUnitHpp(
                recipe = RecipeEntity(productId = targetProd.id, recipeName = recipeName, outputQuantity = outputQty, outputUnit = outputUnit),
                recipeItems = ingredients.map {
                    RecipeItemEntity(
                        recipeId = "",
                        componentProductId = it.componentProductId,
                        quantity = it.quantity,
                        unit = it.unit,
                        wastePercentage = it.wastePercentage
                    )
                },
                productMap = productMap
            )
        }

        AlertDialog(
            onDismissRequest = { recipeTargetProduct = null },
            title = { Text("Resep & HPP: ${targetProd.name}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Estimasi HPP per $outputUnit: ${FinancialCalculator.formatRupiah(previewHpp, currency)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DoubleInputField(
                            value = outputQty,
                            onValueChange = { outputQty = it },
                            label = "Hasil Produksi",
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = outputUnit,
                            onValueChange = { outputUnit = it },
                            label = { Text("Satuan Hasil") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider()
                    Text("Tambah Bahan Baku:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableMaterials.forEach { mat ->
                            FilterChip(
                                selected = selectedMaterialId == mat.id,
                                onClick = { selectedMaterialId = mat.id },
                                label = { Text("${mat.name} (${mat.unit})") }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DoubleInputField(
                            value = ingQty,
                            onValueChange = { ingQty = it },
                            label = "Takaran",
                            modifier = Modifier.weight(1f)
                        )
                        DoubleInputField(
                            value = ingWaste,
                            onValueChange = { ingWaste = it },
                            label = "Susut (%)",
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val mat = availableMaterials.firstOrNull { it.id == selectedMaterialId }
                            if (mat != null && ingQty > 0.0) {
                                ingredients = ingredients + RecipeIngredientDraft(
                                    componentProductId = mat.id,
                                    quantity = ingQty,
                                    unit = mat.unit,
                                    wastePercentage = ingWaste
                                )
                                ingQty = 0.0
                                ingWaste = 0.0
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("+ Tambah ke Komposisi") }

                    ingredients.forEachIndexed { idx, ing ->
                        val matName = productMap[ing.componentProductId]?.name ?: "Bahan"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "• $matName: ${ing.quantity} ${ing.unit} (Susut ${ing.wastePercentage}%)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    ingredients = ingredients.toMutableList().apply { removeAt(idx) }
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus bahan", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (ingredients.isNotEmpty() && outputQty > 0.0) {
                        viewModel.saveRecipe(
                            productId = targetProd.id,
                            recipeName = recipeName,
                            outputQuantity = outputQty,
                            outputUnit = outputUnit,
                            ingredients = ingredients,
                            notes = ""
                        ) { recipeTargetProduct = null }
                    }
                }) { Text("Simpan Resep") }
            },
            dismissButton = {
                TextButton(onClick = { recipeTargetProduct = null }) { Text("Batal") }
            }
        )
    }
}
