package com.example.shoppinglist.ui.prices

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.shoppinglist.data.*
import com.example.shoppinglist.ui.common.*
import com.example.shoppinglist.ui.scanner.parseManualPrice
import com.example.shoppinglist.ui.shoppinglist.StoreFilter
import kotlin.math.abs

@Composable
fun AlertSetting() {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(WeeklyAlerts.allowed(context)) }
    var enabled by remember { mutableStateOf(WeeklyAlerts.enabled(context)) }
    var message by rememberSaveable { mutableStateOf("") }
    LifecycleResumeEffect(context) {
        granted = WeeklyAlerts.allowed(context)
        onPauseOrDispose { }
    }
    fun toggle(value: Boolean) {
        if (WeeklyAlerts.set(context, value)) {
            enabled = value
            message = ""
        } else message = "Nu am putut programa alertele."
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        granted = allowed && WeeklyAlerts.allowed(context)
        if (granted) toggle(true) else message = "Permite notificările în setările telefonului."
    }
    ListItem(
        headlineContent = { Text("Reviste săptămânale") },
        supportingContent = {
            Text("Primești o alertă pentru fiecare magazin când apar oferte active.")
            if (message.isNotEmpty()) Text(message)
            if (!granted && (enabled || message.isNotEmpty())) {
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }) { Text("Setări notificări") }
            }
        },
        trailingContent = {
            Switch(checked = enabled && granted, onCheckedChange = {
                if (it && !granted) request.launch(Manifest.permission.POST_NOTIFICATIONS) else toggle(it)
            })
        },
    )
}

@Composable
fun PriceTools(initial: StoreFilter, close: () -> Unit) {
    BackHandler(onBack = close)
    val context = LocalContext.current
    val history by remember { AppDatabase.getInstance(context).priceObservationDao().history() }
        .collectAsState(initial = emptyList())
    var filter by rememberSaveable { mutableStateOf(initial) }
    var query by rememberSaveable { mutableStateOf("") }
    var compare by rememberSaveable { mutableStateOf(false) }
    var a by rememberSaveable { mutableStateOf("") }
    var b by rememberSaveable { mutableStateOf("") }
    var sizeA by rememberSaveable { mutableStateOf("") }
    var sizeB by rememberSaveable { mutableStateOf("") }
    var nameA by rememberSaveable { mutableStateOf("") }
    var nameB by rememberSaveable { mutableStateOf("") }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(compare, filter, query) { list.scrollToItem(0) }
    val rows = remember(history, query, filter) {
        val key = priceTitleKey(query)
        history.filter { (filter.targetStore == null || it.store == filter.targetStore) &&
            priceTitleKey(it.title).contains(key) }
    }
    val changes = remember(rows) { priceChanges(rows) }
    Surface(Modifier.fillMaxSize(), color = AppBackground) {
        Column(Modifier.safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = close) { Text("Înapoi") }
                TextButton(onClick = { compare = !compare }) { Text(if (compare) "Istoric" else "Compară prețuri") }
            }
            LazyColumn(state = list, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (compare) {
                    item {
                        Text("Compară ambalaje", style = MaterialTheme.typography.titleLarge)
                        Text("Scrie greutatea sau volumul, de exemplu 500 g, 4 × 125 g sau 1,5 l.")
                    }
                    item { OfferInput("A", nameA, a, sizeA, { a = it }, { sizeA = it }) }
                    item { OfferInput("B", nameB, b, sizeB, { b = it }, { sizeB = it }) }
                    item {
                        val pa = parseManualPrice(a)
                        val pb = parseManualPrice(b)
                        val x = inputPack(sizeA)
                        val y = inputPack(sizeB)
                        val result = if (x == null || y == null || pa == null || pb == null) {
                            "Completează prețurile și cantitățile pentru ambele produse."
                        } else {
                            val diff = compareRates(x, pa, y, pb)
                            when {
                                diff == null -> "Compară două greutăți sau două volume."
                                abs(diff) < 0.005 -> "Același preț pe ${x.measure.base} la precizia de un ban."
                                else -> "${if (diff < 0) "A" else "B"} este mai ieftin cu ${abs(diff).formatLei()}/${x.measure.base}."
                            }
                        }
                        Text(result, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    item { AlertSetting() }
                }
                item { Text("Istoric prețuri", style = MaterialTheme.typography.titleLarge) }
                item { StoreFilterRow(filter, { filter = it }) }
                item {
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Caută în scanări și reviste") })
                }
                if (rows.isEmpty()) item { Text("Niciun preț salvat pentru acest filtru.") }
                items(rows.size) { index ->
                    val row = rows[index]
                    val source = if (row.untilMillis == null) "Raft" else "Revistă"
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text("${row.store.displayName} · $source · ${row.observedAt.formatDate()}",
                                style = MaterialTheme.typography.labelMedium)
                            Text(row.title, style = MaterialTheme.typography.titleMedium)
                            Text(row.price.formatLei(), style = MaterialTheme.typography.titleLarge)
                            changes[index]?.let { delta ->
                                Text(if (abs(delta) < 0.005) "Preț neschimbat" else
                                    "${if (delta > 0) "+" else "−"}${abs(delta).formatLei()} față de prețul anterior")
                            }
                            Row {
                                listOf("A", "B").forEach { slot ->
                                    TextButton(onClick = {
                                        val name = "${row.store.displayName} · ${row.title}"
                                        val pack = packFrom(row.title)
                                        val size = pack?.let { "${it.amount} ${it.measure.label}" }.orEmpty()
                                        if (slot == "A") {
                                            nameA = name
                                            a = row.price.toString()
                                            sizeA = size
                                        } else {
                                            nameB = name
                                            b = row.price.toString()
                                            sizeB = size
                                        }
                                        compare = true
                                        scope.launch { list.scrollToItem(0) }
                                    }) { Text("Alege $slot") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun priceChanges(rows: List<HistoryLine>): Map<Int, Double> {
    val older = mutableMapOf<Triple<TargetStore, String, Boolean>, Double>()
    val result = mutableMapOf<Int, Double>()
    for (index in rows.indices.reversed()) {
        val row = rows[index]
        val key = Triple(row.store, priceTitleKey(row.title), row.untilMillis != null)
        older.put(key, row.price)?.let { result[index] = row.price - it }
    }
    return result
}

@Composable
private fun OfferInput(slot: String, name: String, price: String, amount: String,
    setPrice: (String) -> Unit, setAmount: (String) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$slot  ${name.ifBlank { "Produs" }}", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(price, setPrice, Modifier.weight(1f), singleLine = true,
                    label = { Text("Preț (lei)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(amount, setAmount, Modifier.weight(1f), singleLine = true,
                    label = { Text("Cantitate") })
            }
            val pack = inputPack(amount)
            val value = parseManualPrice(price)
            if (pack != null && value != null) {
                Text("${pack.rate(value).formatLei()}/${pack.measure.base}", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
