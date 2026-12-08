package com.beniago.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.viewmodel.compose.viewModel
import com.beniago.app.data.db.TransactionType
import com.beniago.app.ui.BeniagoViewModel
import com.beniago.app.ui.dashboard.DashboardScreen
import com.beniago.app.ui.debts.DebtsScreen
import com.beniago.app.ui.inventory.InventoryScreen
import com.beniago.app.ui.onboarding.OnboardingScreen
import com.beniago.app.ui.reports.ReportsScreen
import com.beniago.app.ui.settings.SettingsScreen
import com.beniago.app.ui.theme.BeniagoTheme
import com.beniago.app.ui.transactions.TransactionsScreen
import com.beniago.app.widget.BeniagoWidget

private enum class MainTab(val label: String, val icon: ImageVector) {
    BERANDA("Beranda", Icons.Default.Home),
    TRANSAKSI("Transaksi", Icons.Default.SwapHoriz),
    STOK("Stok", Icons.Default.Inventory2),
    LAPORAN("Laporan", Icons.Default.Assessment),
    LAINNYA("Lainnya", Icons.Default.MoreHoriz)
}

class MainActivity : ComponentActivity() {

    private var pendingWidgetTxType by mutableStateOf<TransactionType?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleWidgetIntent(intent)

        val app = application as BeniagoApp

        setContent {
            val viewModel: BeniagoViewModel = viewModel(
                factory = BeniagoViewModel.provideFactory(app.repository)
            )
            val uiState by viewModel.uiState.collectAsState()
            val context = LocalContext.current
            val snackbarHostState = remember { SnackbarHostState() }

            // Perbarui Widget Android Glance otomatis saat saldo atau transaksi berubah
            LaunchedEffect(uiState.todaySummary.totalCashBalance, uiState.transactions.size) {
                if (uiState.isOnboarded) {
                    try {
                        BeniagoWidget().updateAll(context)
                    } catch (_: Exception) {
                    }
                }
            }

            // Tampilkan notifikasi umpan balik
            LaunchedEffect(uiState.feedbackMessage) {
                val msg = uiState.feedbackMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearFeedback()
                }
            }

            BeniagoTheme(
                themeModeName = uiState.settings.themeMode,
                fontScaleName = uiState.settings.fontSize
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (uiState.isLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (!uiState.isOnboarded) {
                        OnboardingScreen(viewModel = viewModel)
                    } else {
                        var currentTab by remember { mutableStateOf(MainTab.BERANDA) }
                        var quickFormType by remember { mutableStateOf<TransactionType?>(null) }
                        var showDebtsOverlay by remember { mutableStateOf(false) }

                        // Tangkap pintasan dari Widget Layar Utama
                        LaunchedEffect(pendingWidgetTxType) {
                            val fromWidget = pendingWidgetTxType
                            if (fromWidget != null) {
                                showDebtsOverlay = false
                                quickFormType = fromWidget
                                currentTab = MainTab.TRANSAKSI
                                pendingWidgetTxType = null
                            }
                        }

                        if (showDebtsOverlay) {
                            Scaffold(
                                topBar = {
                                    @OptIn(ExperimentalMaterial3Api::class)
                                    TopAppBar(
                                        title = { Text("Kembali ke Pengaturan") },
                                        navigationIcon = {
                                            IconButton(onClick = { showDebtsOverlay = false }) {
                                                Icon(Icons.Default.ArrowBack, contentDescription = "Kembali")
                                            }
                                        }
                                    )
                                }
                            ) { innerPad ->
                                Box(modifier = Modifier.padding(innerPad)) {
                                    DebtsScreen(uiState = uiState, viewModel = viewModel)
                                }
                            }
                        } else {
                            Scaffold(
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                bottomBar = {
                                    NavigationBar {
                                        MainTab.entries.forEach { tab ->
                                            NavigationBarItem(
                                                selected = currentTab == tab,
                                                onClick = { currentTab = tab },
                                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                                label = { Text(tab.label, maxLines = 1) }
                                            )
                                        }
                                    }
                                }
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    when (currentTab) {
                                        MainTab.BERANDA -> DashboardScreen(
                                            uiState = uiState,
                                            viewModel = viewModel,
                                            onQuickTransaction = { txType ->
                                                quickFormType = txType
                                                currentTab = MainTab.TRANSAKSI
                                            },
                                            onNavigateToDebts = { showDebtsOverlay = true },
                                            onNavigateToStock = { currentTab = MainTab.STOK }
                                        )

                                        MainTab.TRANSAKSI -> TransactionsScreen(
                                            uiState = uiState,
                                            viewModel = viewModel,
                                            initialFormType = quickFormType,
                                            onConsumeInitialFormType = { quickFormType = null }
                                        )

                                        MainTab.STOK -> InventoryScreen(
                                            uiState = uiState,
                                            viewModel = viewModel
                                        )

                                        MainTab.LAPORAN -> ReportsScreen(
                                            uiState = uiState,
                                            viewModel = viewModel
                                        )

                                        MainTab.LAINNYA -> SettingsScreen(
                                            uiState = uiState,
                                            viewModel = viewModel,
                                            onOpenDebts = { showDebtsOverlay = true },
                                            onOpenReportsExport = { currentTab = MainTab.LAPORAN }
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        val rawType = intent?.getStringExtra(EXTRA_QUICK_TX_TYPE) ?: return
        pendingWidgetTxType = TransactionType.fromName(rawType)
        intent.removeExtra(EXTRA_QUICK_TX_TYPE)
    }

    companion object {
        const val EXTRA_QUICK_TX_TYPE = "extra_quick_tx_type"
    }
}
