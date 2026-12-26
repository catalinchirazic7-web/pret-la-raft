package com.example.shoppinglist.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.shoppinglist.R
import androidx.compose.material3.TextButton
import com.example.shoppinglist.data.WeeklyAlerts
import com.example.shoppinglist.ui.prices.PriceTools
import com.example.shoppinglist.data.ShoppingItem
import com.example.shoppinglist.data.TargetStore
import com.example.shoppinglist.ui.catalog.CatalogScreen
import com.example.shoppinglist.ui.catalog.CatalogViewModel
import com.example.shoppinglist.ui.common.AppBackground
import com.example.shoppinglist.ui.scanner.PriceScannerScreen
import com.example.shoppinglist.ui.scanner.PriceScannerViewModel
import com.example.shoppinglist.ui.shoppinglist.BudgetDialog
import com.example.shoppinglist.ui.shoppinglist.ShoppingListContent
import com.example.shoppinglist.ui.shoppinglist.ShoppingListViewModel
import com.example.shoppinglist.ui.shoppinglist.ShoppingTotalBar
import com.example.shoppinglist.ui.shoppinglist.StoreFilter
import com.example.shoppinglist.ui.shoppinglist.buildShareText
import com.example.shoppinglist.ui.theme.Lime
import com.example.shoppinglist.ui.theme.Pine
import kotlinx.coroutines.launch

private const val TAB_LIST = 0
private const val TAB_CATALOG = 1

/**
 * Navigare: scheletul cu tab-uri, sau ecranul de scanare (pe tot ecranul).
 * Starea este salvabilă ca să supraviețuiască rotirii ecranului.
 * [scanItemId] null înseamnă scanare generală a unui raft, nelegată de un articol.
 */
@Composable
fun AppContent() {
    var showScanner by rememberSaveable { mutableStateOf(false) }
    var scanItemId by rememberSaveable { mutableStateOf<Long?>(null) }
    var scanStoreName by rememberSaveable { mutableStateOf(TargetStore.LIDL.name) }

    if (showScanner) {
        val context = LocalContext.current
        val initialStore = TargetStore.valueOf(scanStoreName)
        val scannerViewModel: PriceScannerViewModel = viewModel(
            key = "scanner-${scanItemId ?: "shelf"}-$scanStoreName",
            factory = PriceScannerViewModel.factory(context.applicationContext, scanItemId, initialStore),
        )
        PriceScannerScreen(
            viewModel = scannerViewModel,
            onClose = {
                scannerViewModel.endSession(initialStore)
                showScanner = false
                scanItemId = null
            },
        )
    } else {
        MainScaffold(
            onScanItem = { item: ShoppingItem ->
                scanItemId = item.id
                scanStoreName = scanStoreFor(item.targetStore).name
                showScanner = true
            },
            onScanShelf = { filter: StoreFilter ->
                scanItemId = null
                scanStoreName = scanStoreFor(filter.targetStore).name
                showScanner = true
            },
        )
    }
}

/** Scanerul lucrează doar cu Lidl sau Penny; articolele „General” și filtrul „Toate” cad pe Lidl. */
private fun scanStoreFor(store: TargetStore?): TargetStore =
    if (store == TargetStore.PENNY) TargetStore.PENNY else TargetStore.LIDL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(
    onScanItem: (ShoppingItem) -> Unit,
    onScanShelf: (StoreFilter) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val shoppingViewModel: ShoppingListViewModel = viewModel(
        factory = ShoppingListViewModel.factory(context),
    )
    val main: MainViewModel = viewModel(factory = MainViewModel.factory(context))
    val syncStatus by main.syncStatus.collectAsState()
    val catalogViewModel: CatalogViewModel = viewModel(
        factory = CatalogViewModel.factory(context),
    )
    val uiState by shoppingViewModel.uiState.collectAsState()
    val intent = androidx.activity.compose.LocalActivity.current?.intent
    val fromAlert = intent?.action == WeeklyAlerts.OPEN
    var tab by rememberSaveable { mutableIntStateOf(if (fromAlert) TAB_CATALOG else TAB_LIST) }
    LaunchedEffect(Unit) {
        if (fromAlert) {
            val store = intent?.getStringExtra("store")
            StoreFilter.entries.find { it.name == store }?.let(shoppingViewModel::onStoreFilterSelected)
            intent?.action = null
        }
    }
    var tools by rememberSaveable { mutableStateOf(false) }
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val activityContext = LocalContext.current

    // Ștergerile din listă se anunță cu „Anulează”; anularea reinserează articolul.
    LaunchedEffect(shoppingViewModel) {
        shoppingViewModel.removedItems.collect { item ->
            val result = snackbarHostState.showSnackbar(
                message = "Șters: ${item.title}",
                actionLabel = "Anulează",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                shoppingViewModel.undoDelete(item)
            }
        }
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.logo_pliant),
                            contentDescription = null,
                            modifier = Modifier.size(40.dp).clip(CircleShape),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "PrețLaRaft",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { tools = true }) { Text("Istoric") }
                    if (tab == TAB_LIST && uiState.items.isNotEmpty()) {
                        IconButton(onClick = { shareList(activityContext, uiState.items) }) {
                            Icon(painterResource(R.drawable.ic_share), "Trimite lista")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppBackground),
            )
        },
        bottomBar = {
            Column {
                if (tab == TAB_LIST) {
                    ShoppingTotalBar(
                        total = uiState.estimatedTotal,
                        boughtTotal = uiState.boughtTotal,
                        budget = uiState.budget,
                        budgetExceeded = uiState.budgetExceeded,
                        allBought = uiState.allBought,
                        onEditBudget = { showBudgetDialog = true },
                    )
                }
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    NavigationBarItem(
                        selected = tab == TAB_LIST,
                        onClick = { tab = TAB_LIST },
                        icon = { Icon(painterResource(R.drawable.ic_bag), null) },
                        label = { Text("Lista mea") },
                    )
                    Button(
                        onClick = { onScanShelf(uiState.storeFilter) },
                        modifier = Modifier.height(54.dp),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Pine, contentColor = Lime),
                    ) {
                        Icon(painterResource(R.drawable.ic_scan), "Scanează la raft")
                        Spacer(Modifier.width(8.dp))
                        Text("Scaner")
                    }
                    NavigationBarItem(
                        selected = tab == TAB_CATALOG,
                        onClick = { tab = TAB_CATALOG },
                        icon = { Icon(painterResource(R.drawable.ic_tag), null) },
                        label = { Text("Oferte") },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (tab) {
            TAB_LIST -> ShoppingListContent(
                uiState = uiState,
                viewModel = shoppingViewModel,
                onScanItem = onScanItem,
                modifier = Modifier.padding(padding),
            )
            else -> CatalogScreen(
                viewModel = catalogViewModel,
                storeFilter = uiState.storeFilter,
                onStore = shoppingViewModel::onStoreFilterSelected,
                syncStatus = syncStatus,
                refresh = main::refresh,
                onAddToList = { product, quantity ->
                    shoppingViewModel.addProductToList(product, quantity)
                    val quantityLabel = if (quantity > 1) " ×$quantity" else ""
                    scope.launch {
                        snackbarHostState.showSnackbar("Adăugat în listă: ${product.title}$quantityLabel")
                    }
                },
                modifier = Modifier.padding(padding),
            )
        }
    }

    if (tools) PriceTools(uiState.storeFilter, close = { tools = false })

    if (showBudgetDialog) {
        BudgetDialog(
            current = uiState.budget,
            onSave = { value ->
                shoppingViewModel.setBudget(value)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false },
        )
    }
}

/** Trimite textul listei prin aplicațiile de pe telefon (WhatsApp, SMS, e-mail etc.). */
private fun shareList(context: Context, items: List<ShoppingItem>) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, buildShareText(items))
    }
    context.startActivity(Intent.createChooser(intent, "Trimite lista"))
}
