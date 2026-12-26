package com.example.shoppinglist.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.shoppinglist.data.CatalogProduct
import com.example.shoppinglist.data.PriceObservation
import com.example.shoppinglist.data.ShoppingItem
import com.example.shoppinglist.data.TargetStore
import com.example.shoppinglist.data.lineTotal
import com.example.shoppinglist.ocr.PriceTagAnalyzer
import com.example.shoppinglist.ocr.ScanFrame
import com.example.shoppinglist.ocr.ScanRequest
import com.example.shoppinglist.ocr.ScanResult
import com.example.shoppinglist.ocr.StablePrice
import com.example.shoppinglist.ocr.StoreHint
import com.example.shoppinglist.ui.common.QuantityPresetRow
import com.example.shoppinglist.ui.common.SuccessGreen
import com.example.shoppinglist.ui.common.badgeColor
import com.example.shoppinglist.ui.common.formatDate
import com.example.shoppinglist.ui.common.formatLei
import com.example.shoppinglist.ui.common.parseQuantity
import com.example.shoppinglist.ui.theme.Lime
import com.example.shoppinglist.ui.theme.Pine
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.delay

private const val TAG = "PriceScannerScreen"
private const val SAVED_FLASH_MS = 1_200L

/** Nivelurile de zoom oferite pentru citirea prețului de la distanță. */
private val ZOOM_PRESETS = listOf(1f, 2f, 5f)

/** Denumirea salvată când utilizatorul nu scrie una în card. */
private const val DEFAULT_PRODUCT_TITLE = "Produs fără denumire"

@Composable
fun PriceScannerScreen(
    viewModel: PriceScannerViewModel,
    onClose: () -> Unit,
) {
    val window = LocalActivity.current?.window
    val view = LocalView.current
    DisposableEffect(window, view) {
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        val previous = bars?.isAppearanceLightStatusBars
        bars?.isAppearanceLightStatusBars = false
        onDispose { if (previous != null) bars.isAppearanceLightStatusBars = previous }
    }
    val context = LocalContext.current
    val item by viewModel.item.collectAsState()
    val catalogPrice by viewModel.catalogPrice.collectAsState()
    val detected by viewModel.detected.collectAsState()
    val cardOpen by viewModel.cardOpen.collectAsState()
    val cardId by viewModel.cardId.collectAsState()
    val sessionCount by viewModel.sessionCount.collectAsState()
    val store by viewModel.store.collectAsState()
    val cartTotal by viewModel.cartTotal.collectAsState()
    val recentCart by viewModel.recentCart.collectAsState()
    val saveError by viewModel.saveError.collectAsState()
    val catalogMatch by viewModel.catalogMatch.collectAsState()
    val lastScan by viewModel.lastScan.collectAsState()
    val haptic = LocalHapticFeedback.current
    var showSavedFlash by remember { mutableStateOf(false) }
    /** Înălțimea panourilor de jos (în pixeli); cadrul de scanare se așază deasupra lor. */
    var bottomPanelPx by remember { mutableIntStateOf(0) }

    // Confirmarea unui produs: vibrație scurtă și mesajul „Adăugat în coș” pentru câteva clipe.
    LaunchedEffect(sessionCount) {
        if (sessionCount > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            showSavedFlash = true
            delay(SAVED_FLASH_MS)
            showSavedFlash = false
        }
    }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasPermission = granted }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var zoomRatio by rememberSaveable { mutableFloatStateOf(1f) }

    // Zoomul cerut se încadrează în intervalul pe care îl suportă camera (de obicei 1x – maxim).
    LaunchedEffect(camera, zoomRatio) {
        val bound = camera ?: return@LaunchedEffect
        val range = bound.cameraInfo.zoomState.value
        val minRatio = range?.minZoomRatio ?: 1f
        val maxRatio = range?.maxZoomRatio ?: zoomRatio
        bound.cameraControl.setZoomRatio(zoomRatio.coerceIn(minRatio, maxRatio))
    }

    var shot by remember { mutableStateOf<ScanRequest?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var frame by remember { mutableStateOf(ScanFrame(0, 0, 0)) }
    LaunchedEffect(shot) {
        val pending = shot ?: return@LaunchedEffect
        delay(4000)
        if (shot === pending) {
            shot = null
            failure = "Citirea a expirat. Încearcă din nou."
        }
    }

    BackHandler(onBack = if (cardOpen) viewModel::rescan else onClose)

    Box(modifier = Modifier.fillMaxSize().onSizeChanged { frame = ScanFrame(it.width, it.height, 0) }.background(Color.Black)) {
        if (hasPermission) {
            CameraPreview(
                modifier = Modifier.fillMaxSize(),
                request = shot,
                onFrameResult = { pending, result ->
                    if (shot === pending) {
                        shot = null
                        if (result.price == null) {
                            failure = "Preț necitit. Apropie eticheta și încearcă din nou."
                        } else {
                            viewModel.onFrameResult(result)
                        }
                    }
                },
                onCameraBound = { bound ->
                    camera = bound
                    cameraError = null
                },
                onCameraError = { message ->
                    camera = null
                    cameraError = message
                },
            )
            ScannerOverlay(modifier = Modifier.fillMaxSize(), bottomInsetPx = bottomPanelPx.toFloat())
        } else {
            PermissionRequest(
                modifier = Modifier.align(Alignment.Center),
                onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            )
        }

        TextButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(8.dp),
        ) {
            Text("Înapoi", color = Color.White)
        }

        if (camera != null) {
            ZoomChips(
                selected = zoomRatio,
                onSelect = { zoomRatio = it },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(8.dp),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { bottomPanelPx = it.height },
        ) {
            ScannerPanel(
                item = item,
                catalogPrice = catalogPrice,
                detected = detected,
                cameraError = cameraError ?: failure,
                saveError = saveError,
                onOpenCard = viewModel::openCard,
                scanning = shot != null,
                ready = camera != null && frame.height > 0 && !cardOpen,
                onScan = {
                    if (shot == null) {
                        failure = null
                        shot = ScanRequest(
                            if (store == TargetStore.PENNY) StoreHint.PENNY else StoreHint.LIDL,
                            frame.copy(panel = bottomPanelPx),
                        )
                    }
                },
            )
            LiveCartBar(
                sessionCount = sessionCount,
                store = store,
                total = cartTotal,
                recent = recentCart,
                onSelectStore = { if (shot == null) viewModel.selectStore(it) },
                onGoToList = onClose,
            )
        }

        AnimatedVisibility(
            visible = showSavedFlash,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut(),
        ) {
            Text(
                text = "✓ Adăugat în coș",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .background(SuccessGreen, RoundedCornerShape(24.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }

        if (cardOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(onClick = {}),
                contentAlignment = Alignment.Center,
            ) {
                key(cardId) {
                    ConfirmationCard(
                        initialTitle = item?.title ?: detected?.title.orEmpty(),
                        initialPrice = detected?.price?.let { String.format(Locale.US, "%.2f", it) }.orEmpty(),
                        reference = catalogMatch,
                        lastScan = lastScan,
                        onRescan = viewModel::rescan,
                        onConfirm = { title, price, quantity ->
                            viewModel.confirm(title, price, quantity, onDone = onClose)
                        },
                    )
                }
            }
        }
    }
}

/** Butoanele de zoom pentru camera: 1x, 2x, 5x. Apar doar după ce camera a pornit. */
@Composable
private fun ZoomChips(
    selected: Float,
    onSelect: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(Pine.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
            .padding(4.dp),
    ) {
        ZOOM_PRESETS.forEach { preset ->
            val isSelected = selected == preset
            Text(
                text = "${preset.toInt()}x",
                color = if (isSelected) Color.Black else Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) Lime else Color.Transparent)
                    .clickable { onSelect(preset) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun CameraPreview(
    modifier: Modifier,
    request: ScanRequest?,
    onFrameResult: (ScanRequest, ScanResult) -> Unit,
    onCameraBound: (Camera) -> Unit,
    onCameraError: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentRequest by rememberUpdatedState(request)
    val currentOnFrameResult by rememberUpdatedState(onFrameResult)
    val currentOnCameraBound by rememberUpdatedState(onCameraBound)
    val currentOnCameraError by rememberUpdatedState(onCameraError)
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }

    DisposableEffect(lifecycleOwner) {
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val analyzer = PriceTagAnalyzer({ currentRequest }) { shot, result -> currentOnFrameResult(shot, result) }
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false

        providerFuture.addListener({
            if (disposed) return@addListener
            try {
                val cameraProvider = providerFuture.get()
                provider = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(analysisExecutor, analyzer) }
                cameraProvider.unbindAll()
                val bound = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
                currentOnCameraBound(bound)
            } catch (e: Exception) {
                Log.e(TAG, "Camera nu a putut fi pornită", e)
                currentOnCameraError("Camera nu a putut fi pornită.")
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            provider?.unbindAll()
            analyzer.close()
            analysisExecutor.shutdown()
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

@Composable
private fun ScannerOverlay(modifier: Modifier, bottomInsetPx: Float) {
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        drawRect(Pine.copy(alpha = 0.65f))
        val frameWidth = size.width * 0.8f
        val frame = ScanFrame(size.width.toInt(), size.height.toInt(), bottomInsetPx.toInt())
        val frameHeight = (frame.bottom - frame.top).coerceAtLeast(0f)
        val topLeft = Offset((size.width - frameWidth) / 2f, frame.top)
        val frameSize = Size(frameWidth, frameHeight)
        val corner = CornerRadius(24.dp.toPx())
        drawRoundRect(
            color = Color.Transparent,
            topLeft = topLeft,
            size = frameSize,
            cornerRadius = corner,
            blendMode = BlendMode.Clear,
        )
        drawRoundRect(
            color = Color.White,
            topLeft = topLeft,
            size = frameSize,
            cornerRadius = corner,
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}

@Composable
private fun PermissionRequest(
    modifier: Modifier,
    onRequest: () -> Unit,
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Aplicația are nevoie de acces la cameră ca să citească prețul de pe etichetă.",
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
        )
        Button(onClick = onRequest) {
            Text("Permite camera")
        }
    }
}

@Composable
private fun ScannerPanel(
    item: ShoppingItem?,
    catalogPrice: Double?,
    detected: StablePrice?,
    cameraError: String?,
    saveError: String?,
    onOpenCard: () -> Unit,
    scanning: Boolean,
    ready: Boolean,
    onScan: () -> Unit,
) {
    val detectedPrice = detected?.price
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
        tonalElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnimatedContent(targetState = detectedPrice, label = "detectedPrice") { price ->
                Text(
                    text = if (price != null) {
                        "Preț raft: ${price.formatLei()}"
                    } else {
                        "Încadrează prețul și denumirea"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(enabled = price != null, onClick = onOpenCard),
                )
            }

            detected?.title?.let { title ->
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            cameraError?.let { message ->
                Text(text = message, color = MaterialTheme.colorScheme.error)
            }

            item?.let { current ->
                val reference = catalogPrice ?: current.estimatedPrice.takeIf { it > 0.0 }
                Text(
                    text = "${current.title} · Estimat: ${reference?.formatLei() ?: "fără preț"}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (detectedPrice != null && reference != null) {
                    val difference = detectedPrice - reference
                    val sign = if (difference > 0) "+" else ""
                    Text(
                        text = "Diferență: $sign${difference.formatLei()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            saveError?.let { message ->
                Text(text = message, color = MaterialTheme.colorScheme.error)
            }

            // Butoanele împart lățimea disponibilă, ca să nu împingă panoul peste camera.
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onOpenCard,
                    enabled = !scanning,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Introducere manuală preț" },
                ) {
                    Text("Manual", maxLines = 1)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onScan,
                    enabled = ready && !scanning,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Scanează eticheta" },
                ) {
                    Text(if (scanning) "Citesc…" else "Scanează", maxLines = 1)
                }
            }
        }
    }
}

/**
 * Cardul de confirmare: denumirea, prețul unitar și cantitatea pot fi corectate
 * înainte de salvarea în coș. Totalul liniei (preț × cantitate) se afișează live.
 */
@Composable
private fun ConfirmationCard(
    initialTitle: String,
    initialPrice: String,
    reference: CatalogProduct?,
    lastScan: PriceObservation?,
    onRescan: () -> Unit,
    onConfirm: (String, Double, Int) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var priceText by rememberSaveable { mutableStateOf(initialPrice) }
    var quantityText by rememberSaveable { mutableStateOf("1") }
    val price = parseManualPrice(priceText)
    val quantity = parseQuantity(quantityText)
    val keyboard = LocalSoftwareKeyboardController.current

    Surface(
        modifier = Modifier.fillMaxWidth().imePadding().padding(20.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Confirmă produsul",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Denumire (opțional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it },
                label = { Text("Preț în lei") },
                singleLine = true,
                isError = priceText.isNotBlank() && price == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = quantityText,
                onValueChange = { quantityText = it },
                label = { Text("Cantitate (buc.)") },
                singleLine = true,
                isError = quantity == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
                modifier = Modifier.fillMaxWidth(),
            )
            QuantityPresetRow(
                selected = quantity ?: 0,
                onSelect = { quantityText = it.toString() },
            )
            if (price != null && quantity != null && quantity > 1) {
                Text(
                    text = "Total: ${(price * quantity).formatLei()} ($quantity × ${price.formatLei()})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            lastScan?.let { previous ->
                val change = price?.let { it - previous.price }
                Text(
                    text = "Ultima scanare: ${previous.price.formatLei()} (${previous.scannedAt.formatDate()})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                change?.takeIf { it != 0.0 }?.let { difference ->
                    val sign = if (difference > 0) "+" else ""
                    Text(
                        text = "Față de ultima scanare: $sign${difference.formatLei()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            reference?.let { product ->
                Text(
                    text = "În revistă (${product.storeName.displayName}): ${product.price.formatLei()}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                price?.let { value ->
                    val difference = value - product.price
                    val sign = if (difference > 0) "+" else ""
                    Text(
                        text = "Diferență față de revistă: $sign${difference.formatLei()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRescan,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("Rescanează", maxLines = 1)
                }
                Button(
                    onClick = {
                        if (price != null && quantity != null) {
                            onConfirm(title.trim().ifEmpty { DEFAULT_PRODUCT_TITLE }, price, quantity)
                        }
                    },
                    enabled = price != null && quantity != null,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Adaugă", maxLines = 1)
                }
            }
        }
    }
}

/** Bara de jos cu totalul coșului pentru magazinul activ și ultimele produse adăugate. */
@Composable
private fun LiveCartBar(
    sessionCount: Int,
    store: TargetStore,
    total: Double,
    recent: List<ShoppingItem>,
    onSelectStore: (TargetStore) -> Unit,
    onGoToList: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Pine.copy(alpha = 0.97f),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$sessionCount articole în coș",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                listOf(TargetStore.LIDL, TargetStore.PENNY).forEach { option ->
                    FilterChip(
                        selected = option == store,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Pine, labelColor = Color.White,
                            selectedContainerColor = option.badgeColor(), selectedLabelColor = Color.White,
                        ),
                        onClick = { onSelectStore(option) },
                        label = { Text(option.displayName) },
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }

            Text(
                text = "Total  ${total.formatLei()}",
                color = Lime,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
            )

            if (recent.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    recent.forEach { product ->
                        val quantityLabel = if (product.quantity > 1) " ×${product.quantity}" else ""
                        Text(
                            text = "${product.title}$quantityLabel · ${product.lineTotal.formatLei()}",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Button(onClick = onGoToList, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Pine)) {
                Text("Mergi la listă")
            }
        }
    }
}
