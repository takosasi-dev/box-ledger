@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.takosasidev.boxledger.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeoSize
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.takosasidev.boxledger.core.barcode.BarcodeDecoder
import io.github.takosasidev.boxledger.core.barcode.Luma
import io.github.takosasidev.boxledger.core.barcode.BarcodeKind
import io.github.takosasidev.boxledger.core.model.Game
import io.github.takosasidev.boxledger.ui.components.EmptyState
import io.github.takosasidev.boxledger.ui.components.GameChoiceRow
import io.github.takosasidev.boxledger.ui.components.cameraPermissionBlocked
import io.github.takosasidev.boxledger.ui.components.openAppSettings
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

/** この時間だけ読めなければ「手入力で登録」を出す(汚れたバーコードで止まらないように)。 */
private const val SLOW_MS = 8_000L

/**
 * FR-02: バーコードを読む。読めた番号で登録済みのゲームを探し、
 * 1 件ならそのゲームの画面へ、無ければ番号を引き継いだ新規登録へ、複数あれば選ばせる。
 * 画像は端末の中だけで処理する(CameraX の解析の画像 → :core の BarcodeDecoder)。外へは何も送らない。
 */
@Composable
fun ScanScreen(games: List<Game>, onBack: () -> Unit, onFound: (String) -> Unit, onNew: (String) -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    /** 断られて、もう許可の画面が出ない(端末の設定から許可してもらう)。 */
    var blocked by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        blocked = !ok && cameraPermissionBlocked(context)
    }
    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }
    // 端末の設定で許可して戻ってきたら、そのまま読み取りを始める
    LifecycleResumeEffect(Unit) {
        if (!granted) granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose {}
    }

    /** 読めた番号。入っている間は次の読み取りを受けない。 */
    var code by remember { mutableStateOf<String?>(null) }
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(granted) {
        if (granted) {
            delay(SLOW_MS)
            slow = true
        }
    }

    val matches = code?.let { value -> games.filter { it.barcodeValue == value } }.orEmpty()
    val currentMatches by rememberUpdatedState(matches)
    LaunchedEffect(code) {
        val value = code ?: return@LaunchedEffect
        // 「読めた」をはっきり返す
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        when (currentMatches.size) {
            0 -> onNew(value)
            1 -> onFound(currentMatches.first().uuid)
            else -> Unit // 下の選ぶ画面に任せる
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("バーコードを読む") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る") }
                },
            )
        },
    ) { padding ->
        if (!granted) {
            // 断られた後も、ここから頼み直せるようにする。もう許可の画面が出ないときは、端末の設定へ案内する
            Column(Modifier.padding(padding).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyState(
                    icon = Icons.Filled.QrCodeScanner,
                    title = "カメラの許可が要ります",
                    body = "バーコードを読むためだけにカメラを使います。画像は端末の中で処理し、保存も送信もしません。" +
                        if (blocked) "\n\n端末の設定の「権限」で、カメラを許可してください。" else "",
                    modifier = Modifier.weight(1f),
                    actionLabel = if (blocked) "設定を開く" else "許可する",
                    onAction = { if (blocked) openAppSettings(context) else permission.launch(Manifest.permission.CAMERA) },
                )
                TextButton(onClick = { onNew("") }, modifier = Modifier.padding(bottom = 24.dp)) { Text("手入力で登録") }
            }
        } else {
            Box(Modifier.padding(padding).fillMaxSize().background(Color.Black)) {
                CameraPreview(onDecoded = { if (code == null) code = it }, modifier = Modifier.fillMaxSize())
                ScanOverlay(slow = slow, onManual = { onNew("") })
            }
        }
    }

    // 同じ番号のゲームが複数ある(同じ商品を別の名前で登録した)ときは選ばせる
    if (matches.size > 1) {
        ScanMatchDialog(matches, onPick = { onFound(it.uuid) }, onRetry = { code = null })
    }
}

/** 枠の比率(横 / 縦)と、画面の幅に対する枠の幅。箱の JAN は横に長いので横長の枠にする。 */
private const val FRAME_RATIO = 1.6f
private const val FRAME_WIDTH = 0.8f

/**
 * カメラの上に重ねる物(枠の外を暗くする幕・枠・動く線・案内・手入力のボタン)。
 * カメラと切り離してあるので、PC の上でも画像にできる(ScreenshotTest)。
 */
@Composable
internal fun ScanOverlay(slow: Boolean, onManual: () -> Unit, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "scan")
    val position by transition.animateFloat(
        initialValue = 0.1f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "scanLine",
    )
    val line = MaterialTheme.colorScheme.primaryContainer
    Box(modifier.fillMaxSize()) {
        // 枠の外を暗くして、どこに合わせればよいかを目立たせる(枠の中だけ穴を開ける)
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    val w = size.width * FRAME_WIDTH
                    val h = w / FRAME_RATIO
                    val topLeft = Offset((size.width - w) / 2f, (size.height - h) / 2f)
                    val corner = CornerRadius(20.dp.toPx())
                    drawRect(Color.Black.copy(alpha = 0.5f))
                    drawRoundRect(Color.Transparent, topLeft, GeoSize(w, h), corner, blendMode = BlendMode.Clear)
                    drawRoundRect(Color.White, topLeft, GeoSize(w, h), corner, style = Stroke(3.dp.toPx()))
                    val y = topLeft.y + h * position
                    drawLine(line, Offset(topLeft.x + 20.dp.toPx(), y), Offset(topLeft.x + w - 20.dp.toPx(), y), strokeWidth = 3.dp.toPx())
                },
        )
        // 案内は明るい映像の上でも読めるように、暗い札の上に置く
        Text(
            "バーコードを枠に合わせてください",
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (slow) {
            Button(onClick = onManual, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp).height(56.dp)) {
                Icon(Icons.Filled.Keyboard, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("手入力で登録", Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** 同じ番号のゲームが複数あるときに選ばせる。 */
@Composable
internal fun ScanMatchDialog(matches: List<Game>, onPick: (Game) -> Unit, onRetry: () -> Unit) {
    AlertDialog(
        onDismissRequest = onRetry,
        icon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null) },
        title = { Text("どのゲームですか") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                matches.forEachIndexed { index, item ->
                    GameChoiceRow(item, index, matches.size, onClick = { onPick(item) }, supporting = item.storageLocation)
                }
            }
        },
        confirmButton = { TextButton(onClick = onRetry) { Text("読み直す") } },
    )
}

/**
 * カメラのプレビューと解析。書き方は DeskSlate の probe と同じ(1280x720 に近い解像度、YUV、最新の 1 枚だけ)。
 * 解析は Y 面(planes[0])だけを使う。
 */
@Composable
private fun CameraPreview(onDecoded: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnDecoded by rememberUpdatedState(onDecoded)
    val previewView = remember { PreviewView(context) }

    DisposableEffect(lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        // 箱の JAN(EAN-13 / EAN-8)と UPC-E だけを読む。QR は番号ではないので読まない
        val decoder = BarcodeDecoder(listOf(BarcodeKind.EAN_13, BarcodeKind.EAN_8, BarcodeKind.UPC_E))
        var provider: ProcessCameraProvider? = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            // カメラを開けない端末でも落とさない(手入力の道が残る)
            runCatching {
                val p = future.get()
                provider = p
                p.unbindAll()
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.surfaceProvider)
                val resolution = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    )
                    .build()
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolution)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { image ->
                    // 解析のスレッドで呼ばれる。必ず close する(閉じないと次の画像が来ない)
                    try {
                        val plane = image.planes[0]
                        val y = Luma.packY(plane.buffer, image.width, image.height, plane.rowStride)
                        val text = decoder.decode(y, image.width, image.height)
                        if (text != null) previewView.post { currentOnDecoded(text) }
                    } catch (e: Exception) {
                        // 1 枚読めなくても次の画像で試す
                    } finally {
                        image.close()
                    }
                }
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            provider?.unbindAll()
            executor.shutdown()
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}
