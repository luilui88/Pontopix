package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.PosRepository
import com.example.data.SettingsStore
import com.example.data.local.AppDatabase
import com.example.data.security.PinManager
import com.example.ui.PosViewModel
import com.example.ui.components.CardChargeSheet
import com.example.ui.components.CashChargeSheet
import com.example.ui.components.PinModalSheet
import com.example.ui.components.PixChargeSheet
import com.example.ui.components.ReceiptDetailSheet
import com.example.ui.screens.BankScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.MyApplicationTheme

enum class AppDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    TERMINAL("Cobrar", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale, "nav_terminal"),
    BANK("Banco", Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance, "nav_bank"),
    LEDGER("Extrato", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_ledger"),
    SETTINGS("Ajustes", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        val settingsStore = SettingsStore(applicationContext)
        val pinManager = PinManager(applicationContext)
        val repository = PosRepository(
            transactionDao = db.transactionDao(),
            settingsStore = settingsStore,
            pinManager = pinManager
        )

        setContent {
            MyApplicationTheme {
                val posViewModel: PosViewModel = viewModel(
                    factory = PosViewModel.Factory(repository)
                )
                PontoPixApp(viewModel = posViewModel)
            }
        }
    }
}

@Composable
private fun PontoPixApp(viewModel: PosViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pinSecurityState by viewModel.pinSecurityState.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val balance by viewModel.balanceSummary.collectAsStateWithLifecycle()

    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.TERMINAL) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back from secondary tabs returns to Cobrar terminal
    BackHandler(enabled = currentDestination != AppDestination.TERMINAL) {
        currentDestination = AppDestination.TERMINAL
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (currentDestination) {
                        AppDestination.TERMINAL -> TerminalScreen(
                            uiState = uiState,
                            settings = settings,
                            onDigit = viewModel::appendDigit,
                            onBackspace = viewModel::backspace,
                            onClear = viewModel::clearAmount,
                            onDescriptionChange = viewModel::setDescription,
                            onSelectMethod = viewModel::selectMethod,
                            onSelectInstallments = viewModel::selectInstallments,
                            onStartCharge = {
                                viewModel.startCharge(
                                    onNeedPixSetup = { currentDestination = AppDestination.SETTINGS }
                                )
                            },
                            onOpenSettings = { currentDestination = AppDestination.SETTINGS }
                        )

                        AppDestination.BANK -> BankScreen(
                            balance = balance,
                            settings = settings,
                            pinSecurityState = pinSecurityState,
                            transactions = transactions,
                            onToggleHideBalance = viewModel::toggleHideBalance,
                            onInitiateTransfer = { amount, note ->
                                viewModel.initiateBankTransfer(
                                    amountCents = amount,
                                    note = note,
                                    onNeedBankConfig = { currentDestination = AppDestination.SETTINGS }
                                )
                            },
                            onSetupPin = {
                                if (pinSecurityState.isPinConfigured) viewModel.requestPinChange()
                                else viewModel.requestPinSetup()
                            },
                            onOpenBankSettings = { currentDestination = AppDestination.SETTINGS },
                            onOpenReceipt = viewModel::openReceipt
                        )

                        AppDestination.LEDGER -> LedgerScreen(
                            transactions = transactions,
                            onSelectTransaction = viewModel::openReceipt
                        )

                        AppDestination.SETTINGS -> SettingsScreen(
                            settings = settings,
                            pinSecurityState = pinSecurityState,
                            onSaveSettings = viewModel::updateSettings,
                            onSetupPin = { viewModel.requestPinSetup() },
                            onChangePin = { viewModel.requestPinChange() },
                            onMessage = viewModel::emitMessage
                        )
                    }
                }
            }
        }

        // --- Active Modals & Bottom Sheets ---

        uiState.activePixCharge?.let { pixCharge ->
            PixChargeSheet(
                charge = pixCharge,
                settings = settings,
                onConfirmReceived = viewModel::confirmActivePix,
                onCancel = viewModel::cancelActivePix,
                onDismiss = viewModel::dismissActivePix,
                onCopied = viewModel::emitMessage
            )
        }

        uiState.activeCardCharge?.let { cardCharge ->
            CardChargeSheet(
                charge = cardCharge,
                settings = settings,
                onConfirm = viewModel::confirmCardCharge,
                onDismiss = viewModel::dismissCardCharge
            )
        }

        uiState.activeCashCharge?.let { cashCharge ->
            CashChargeSheet(
                charge = cashCharge,
                settings = settings,
                onReceivedChange = viewModel::updateCashReceived,
                onConfirm = viewModel::confirmCashCharge,
                onDismiss = viewModel::dismissCashCharge
            )
        }

        uiState.lastCompletedTransfer?.let { transferTx ->
            ReceiptDetailSheet(
                tx = transferTx,
                settings = settings,
                isFreshTransfer = true,
                onDismiss = viewModel::dismissTransferReceipt,
                onCopied = viewModel::emitMessage,
                onMarkTransferSettled = { viewModel.markBankTransferSettled(transferTx) }
            )
        }

        uiState.selectedReceipt?.let { receiptTx ->
            ReceiptDetailSheet(
                tx = receiptTx,
                settings = settings,
                onDismiss = viewModel::dismissReceipt,
                onCopied = viewModel::emitMessage,
                onReopenPix = { viewModel.reopenPendingPix(receiptTx) },
                onConfirmPending = { viewModel.confirmPendingTransaction(receiptTx) },
                onCancelPending = { viewModel.cancelTransaction(receiptTx) },
                onMarkTransferSettled = { viewModel.markBankTransferSettled(receiptTx) },
                onRefund = { viewModel.requestRefund(receiptTx) }
            )
        }

        uiState.pinModalRequest?.let { pinRequest ->
            PinModalSheet(
                request = pinRequest,
                securityState = pinSecurityState,
                onDismiss = viewModel::dismissPinModal,
                onVerify = viewModel::verifyPin,
                onSavePin = viewModel::saveNewPin,
                onIsWeakPin = viewModel::isWeakPin
            )
        }
    }
}
