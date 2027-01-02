package org.alignertracker.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.acos
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.alignertracker.app.R
import org.alignertracker.app.domain.PhotoMetadata
import org.alignertracker.app.domain.TrackerSnapshot

/** Computes the interior angle ABC (in degrees, 0..180) with vertex at B. */
internal fun computeThreePointAngleDegrees(
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float,
    cx: Float,
    cy: Float,
): Float {
    val ux = (ax - bx).toDouble()
    val uy = (ay - by).toDouble()
    val vx = (cx - bx).toDouble()
    val vy = (cy - by).toDouble()
    val magU = hypot(ux, uy)
    val magV = hypot(vx, vy)
    if (magU < 1e-6 || magV < 1e-6) return 0f
    val cosTheta = ((ux * vx + uy * vy) / (magU * magV)).coerceIn(-1.0, 1.0)
    return Math.toDegrees(acos(cosTheta)).toFloat()
}

private enum class PhotoCompareMode {
    SIDE_BY_SIDE,
    CURTAIN,
    OVERLAY,
}

@Composable
fun PhotosScreen(snapshot: TrackerSnapshot, model: TrackerViewModel, busy: Boolean) {
    val zone = ZoneId.of(snapshot.plan?.zoneId ?: "UTC")
    val yinji = YinjiTheme.colors
    var date by rememberSaveable { mutableStateOf(LocalDate.now(zone).toString()) }
    var caption by rememberSaveable { mutableStateOf("") }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var comparing by rememberSaveable { mutableStateOf(false) }
    var compareModeName by rememberSaveable { mutableStateOf(PhotoCompareMode.CURTAIN.name) }
    val compareMode = PhotoCompareMode.valueOf(compareModeName)
    var anglePhotoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    val picked =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let {
                model.importPhoto(
                    it,
                    LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli(),
                    caption,
                )
            }
        }
    val context = androidx.compose.ui.platform.LocalContext.current
    var captureUri by rememberSaveable { mutableStateOf<String?>(null) }
    val capture =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val uri = captureUri?.let(android.net.Uri::parse)
            captureUri = null
            if (uri != null) {
                if (success)
                    model.importCapture(
                        context.contentResolver,
                        uri,
                        LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli(),
                        caption,
                    )
                else model.discardCapture(uri)
            }
        }
    val activeLocale =
        androidx.core.os.ConfigurationCompat.getLocales(
                androidx.compose.ui.platform.LocalConfiguration.current
            )[0] ?: java.util.Locale.getDefault()
    val exporter =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri
            ->
            uri?.let { model.exportTimeLapse(context.contentResolver, it, selected, activeLocale) }
        }
    var exportPreview by remember { mutableStateOf(false) }
    val parsed = runCatching { LocalDate.parse(date) }.getOrNull()
    val validDate = parsed != null && parsed.year in 1970..2100 && parsed <= LocalDate.now(zone)

    val selectedPair =
        remember(snapshot.photos, selected) {
            snapshot.photos.filter { it.id in selected }.sortedBy { it.capturedAt }
        }
    if (comparing && selectedPair.size != 2) {
        comparing = false
    }

    LazyColumn(
        Modifier.widthIn(max = 680.dp).fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
    ) {
        item { Heading(R.string.photos_title) }
        item { Text(stringResource(R.string.photos_private)) }
        if (!comparing) {
            item {
                DateField(
                    value = date,
                    onChange = { date = it },
                    label = R.string.photo_date,
                    latest = LocalDate.now(zone),
                    enabled = !busy,
                )
            }
            if (!validDate) item { FormFeedback(R.string.photo_date_invalid) }
            item {
                TrackerTextField(
                    caption,
                    { caption = it.take(1000) },
                    label = { Text(stringResource(R.string.photo_caption)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Button(
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        runCatching {
                                picked.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            }
                            .onFailure {
                                model.reportError(context.getString(R.string.open_settings_failed))
                            }
                    },
                    enabled = !busy && validDate,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.photo_import))
                }
            }
            item {
                OutlinedButton(
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        runCatching {
                                val uri = model.createCapture()
                                captureUri = uri.toString()
                                capture.launch(uri)
                            }
                            .onFailure {
                                captureUri?.let { uri ->
                                    model.discardCapture(android.net.Uri.parse(uri))
                                }
                                captureUri = null
                                model.reportError(context.getString(R.string.capture_failed))
                            }
                    },
                    enabled = !busy && validDate,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.photo_capture))
                }
            }
        }
        item { Text(stringResource(R.string.photo_selection, selected.size)) }
        item {
            Button(
                shape = RoundedCornerShape(14.dp),
                onClick = { comparing = !comparing },
                enabled = comparing || selected.size == 2,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (comparing) R.string.photo_show_all else R.string.photo_compare
                    )
                )
            }
        }
        if (!comparing) {
            item {
                OutlinedButton(
                    shape = RoundedCornerShape(14.dp),
                    onClick = { exportPreview = true },
                    enabled = !busy && selected.size in 2..100,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.photo_timelapse))
                }
            }
        }
        if (comparing && selectedPair.size == 2) {
            item {
                YinjiCard(shape = RoundedCornerShape(22.dp)) {
                    Text(
                        stringResource(R.string.photo_compare_mode_label),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                                PhotoCompareMode.CURTAIN to R.string.photo_compare_curtain,
                                PhotoCompareMode.OVERLAY to R.string.photo_compare_overlay,
                                PhotoCompareMode.SIDE_BY_SIDE to R.string.photo_compare_side_by_side,
                            )
                            .forEach { (mode, labelRes) ->
                                val isSel = compareMode == mode
                                FilterChip(
                                    selected = isSel,
                                    onClick = { compareModeName = mode.name },
                                    shape = RoundedCornerShape(12.dp),
                                    colors =
                                        FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = yinji.wearingContainer,
                                            selectedLabelColor = yinji.onWearingContainer,
                                        ),
                                    label = { Text(stringResource(labelRes)) },
                                )
                            }
                    }
                    when (compareMode) {
                        PhotoCompareMode.CURTAIN ->
                            PhotoCurtainCompare(
                                before = selectedPair[0],
                                after = selectedPair[1],
                                zone = zone,
                                model = model,
                            )
                        PhotoCompareMode.OVERLAY ->
                            PhotoOverlayCompare(
                                before = selectedPair[0],
                                after = selectedPair[1],
                                zone = zone,
                                model = model,
                            )
                        PhotoCompareMode.SIDE_BY_SIDE -> {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(
                                    Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        stringResource(R.string.photo_label_before),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = yinji.wearing,
                                    )
                                    PhotoPreview(selectedPair[0], model, maxHeight = 240.dp)
                                    Text(
                                        readableTime(selectedPair[0].capturedAt, zone),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Column(
                                    Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        stringResource(R.string.photo_label_after),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = yinji.goalMet,
                                    )
                                    PhotoPreview(selectedPair[1], model, maxHeight = 240.dp)
                                    Text(
                                        readableTime(selectedPair[1].capturedAt, zone),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (snapshot.photos.isEmpty()) item { Text(stringResource(R.string.photos_empty)) }
        if (!comparing) {
            items(snapshot.photos.sortedByDescending { it.capturedAt }, key = { it.id }) { photo ->
                val description = photoDescription(photo, zone)
                val selectDescription =
                    stringResource(R.string.select_photo_accessibility, description)
                val deleteDescription =
                    stringResource(R.string.delete_photo_accessibility, description)
                YinjiCard(
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Column(Modifier.semantics(mergeDescendants = true) {}) {
                        PhotoPreview(photo, model)
                        Spacer(Modifier.height(6.dp))
                        Text(description)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = photo.id in selected,
                            onClick = {
                                selected =
                                    if (photo.id in selected) selected - photo.id
                                    else selected + photo.id
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = yinji.wearingContainer,
                                    selectedLabelColor = yinji.onWearingContainer,
                                ),
                            label = { Text(stringResource(R.string.photo_select)) },
                            modifier = Modifier.recordAction(selectDescription),
                        )
                        OutlinedButton(
                            onClick = { anglePhotoId = photo.id },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                stringResource(R.string.photo_angle_tool),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        IconButton(
                            onClick = { deleteId = photo.id },
                            enabled = !busy,
                            modifier = Modifier.recordAction(deleteDescription),
                        ) {
                            TrackerUtilityIcon(UtilityIcon.DELETE)
                        }
                    }
                }
            }
        }
    }

    anglePhotoId?.let { id ->
        val photo = snapshot.photos.firstOrNull { it.id == id }
        if (photo != null) {
            ProfileAngleDialog(photo = photo, model = model, onDismiss = { anglePhotoId = null })
        }
    }

    if (exportPreview)
        TrackerDialog(
            onDismissRequest = { exportPreview = false },
            title = { Text(stringResource(R.string.photo_timelapse)) },
            text = { Text(stringResource(R.string.photo_export_notice, selected.size)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        exportPreview = false
                        exporter.launch("aligner-photo-timelapse.html")
                    }
                ) {
                    Text(stringResource(R.string.choose_location))
                }
            },
            dismissButton = {
                TextButton(onClick = { exportPreview = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    deleteId?.let { id ->
        TrackerDialog(
            onDismissRequest = { deleteId = null },
            title = { Text(stringResource(R.string.photo_delete)) },
            text = { Text(stringResource(R.string.photo_delete_notice)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        model.deletePhoto(id)
                        selected = selected - id
                        deleteId = null
                    },
                    enabled = !busy,
                ) {
                    Text(stringResource(R.string.confirm_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteId = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun rememberPhotoBitmap(photo: PhotoMetadata, model: TrackerViewModel): Bitmap? {
    val bitmap by
        produceState<Bitmap?>(null, photo.id, photo.ownedFileName) {
            value =
                withContext(Dispatchers.IO) {
                    photo.ownedFileName
                        ?.let { model.photoFile(it) }
                        ?.let {
                            BitmapFactory.decodeFile(
                                it.path,
                                BitmapFactory.Options().apply { inSampleSize = 2 },
                            )
                        }
                }
        }
    return bitmap
}

@Composable
private fun PhotoCurtainCompare(
    before: PhotoMetadata,
    after: PhotoMetadata,
    zone: ZoneId,
    model: TrackerViewModel,
) {
    val beforeBmp = rememberPhotoBitmap(before, model)
    val afterBmp = rememberPhotoBitmap(after, model)
    var split by rememberSaveable(before.id, after.id) { mutableFloatStateOf(0.5f) }
    val yinji = YinjiTheme.colors

    if (beforeBmp == null || afterBmp == null) {
        Text(stringResource(R.string.photo_loading))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(16.dp))) {
            Image(
                bitmap = afterBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Image(
                bitmap = beforeBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier.fillMaxSize().drawWithContent {
                        clipRect(right = size.width * split) { this@drawWithContent.drawContent() }
                    },
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x = size.width * split
                drawLine(
                    Color.White,
                    Offset(x, 0f),
                    Offset(x, size.height),
                    strokeWidth = 2.5.dp.toPx(),
                )
                drawCircle(Color.White, radius = 12.dp.toPx(), center = Offset(x, size.height / 2f))
                drawCircle(
                    yinji.wearing,
                    radius = 8.dp.toPx(),
                    center = Offset(x, size.height / 2f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                    Text(
                        "${stringResource(R.string.photo_label_before)} · ${readableTime(before.capturedAt, zone)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                    Text(
                        "${stringResource(R.string.photo_label_after)} · ${readableTime(after.capturedAt, zone)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        Slider(value = split, onValueChange = { split = it }, valueRange = 0.05f..0.95f)
        Text(
            stringResource(R.string.photo_curtain_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PhotoOverlayCompare(
    before: PhotoMetadata,
    after: PhotoMetadata,
    zone: ZoneId,
    model: TrackerViewModel,
) {
    val beforeBmp = rememberPhotoBitmap(before, model)
    val afterBmp = rememberPhotoBitmap(after, model)
    var blend by rememberSaveable(before.id, after.id) { mutableFloatStateOf(0.5f) }

    if (beforeBmp == null || afterBmp == null) {
        Text(stringResource(R.string.photo_loading))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(16.dp))) {
            Image(
                bitmap = beforeBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Image(
                bitmap = afterBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(blend),
            )
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
            ) {
                Text(
                    "${readableTime(before.capturedAt, zone)} → ${readableTime(after.capturedAt, zone)} (${(blend * 100).toInt()}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Slider(value = blend, onValueChange = { blend = it }, valueRange = 0f..1f)
        Text(
            stringResource(R.string.photo_overlay_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Pure-local 3-point profile angle measuring tool (reference only, zero cloud upload). */
@Composable
private fun ProfileAngleDialog(
    photo: PhotoMetadata,
    model: TrackerViewModel,
    onDismiss: () -> Unit,
) {
    val bmp = rememberPhotoBitmap(photo, model)
    var pA by remember(photo.id) { mutableStateOf(Offset(0.45f, 0.25f)) }
    var pB by remember(photo.id) { mutableStateOf(Offset(0.58f, 0.52f)) }
    var pC by remember(photo.id) { mutableStateOf(Offset(0.44f, 0.78f)) }
    var activeHandle by remember { mutableIntStateOf(-1) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val yinji = YinjiTheme.colors

    val angle =
        if (boxSize.width > 0 && boxSize.height > 0) {
            computeThreePointAngleDegrees(
                pA.x * boxSize.width,
                pA.y * boxSize.height,
                pB.x * boxSize.width,
                pB.y * boxSize.height,
                pC.x * boxSize.width,
                pC.y * boxSize.height,
            )
        } else {
            computeThreePointAngleDegrees(pA.x, pA.y, pB.x, pB.y, pC.x, pC.y)
        }

    TrackerDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.photo_angle_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = CircleShape, color = yinji.wearingContainer) {
                    Text(
                        text = stringResource(R.string.photo_angle_result, angle),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = yinji.onWearingContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                if (bmp == null) {
                    Text(stringResource(R.string.photo_loading))
                } else {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .height(300.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .onSizeChanged { boxSize = it }
                                .pointerInput(photo.id) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val w = size.width.toFloat().coerceAtLeast(1f)
                                            val h = size.height.toFloat().coerceAtLeast(1f)
                                            val pts =
                                                listOf(
                                                    Offset(pA.x * w, pA.y * h),
                                                    Offset(pB.x * w, pB.y * h),
                                                    Offset(pC.x * w, pC.y * h),
                                                )
                                            activeHandle =
                                                pts.indices.minByOrNull { idx ->
                                                    hypot(
                                                        (pts[idx].x - start.x).toDouble(),
                                                        (pts[idx].y - start.y).toDouble(),
                                                    )
                                                } ?: -1
                                        },
                                        onDragEnd = { activeHandle = -1 },
                                        onDragCancel = { activeHandle = -1 },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val w = size.width.toFloat().coerceAtLeast(1f)
                                            val h = size.height.toFloat().coerceAtLeast(1f)
                                            val dx = dragAmount.x / w
                                            val dy = dragAmount.y / h
                                            when (activeHandle) {
                                                0 ->
                                                    pA =
                                                        Offset(
                                                            (pA.x + dx).coerceIn(0.05f, 0.95f),
                                                            (pA.y + dy).coerceIn(0.05f, 0.95f),
                                                        )
                                                1 ->
                                                    pB =
                                                        Offset(
                                                            (pB.x + dx).coerceIn(0.05f, 0.95f),
                                                            (pB.y + dy).coerceIn(0.05f, 0.95f),
                                                        )
                                                2 ->
                                                    pC =
                                                        Offset(
                                                            (pC.x + dx).coerceIn(0.05f, 0.95f),
                                                            (pC.y + dy).coerceIn(0.05f, 0.95f),
                                                        )
                                            }
                                        },
                                    )
                                }
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val a = Offset(pA.x * size.width, pA.y * size.height)
                            val b = Offset(pB.x * size.width, pB.y * size.height)
                            val c = Offset(pC.x * size.width, pC.y * size.height)
                            drawLine(
                                Color(0xFF38BDF8),
                                a,
                                b,
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                Color(0xFF38BDF8),
                                b,
                                c,
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            listOf(
                                    a to Color(0xFF0284C7),
                                    b to Color(0xFFEA580C),
                                    c to Color(0xFF0D9488),
                                )
                                .forEach { (pt, color) ->
                                    drawCircle(Color.White, radius = 12.dp.toPx(), center = pt)
                                    drawCircle(color, radius = 8.5.dp.toPx(), center = pt)
                                }
                        }
                    }
                }
                Text(
                    stringResource(R.string.photo_angle_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    pA = Offset(0.45f, 0.25f)
                    pB = Offset(0.58f, 0.52f)
                    pC = Offset(0.44f, 0.78f)
                }
            ) {
                Text(stringResource(R.string.chewie_reset))
            }
        },
    )
}

@Composable
private fun PhotoPreview(
    photo: PhotoMetadata,
    model: TrackerViewModel,
    maxHeight: androidx.compose.ui.unit.Dp = 360.dp,
) {
    val image = rememberPhotoBitmap(photo, model)
    if (image != null)
        Image(
            image.asImageBitmap(),
            contentDescription = null,
            modifier =
                Modifier.fillMaxWidth().heightIn(max = maxHeight).clip(RoundedCornerShape(12.dp)),
        )
    else Text(stringResource(R.string.photo_loading))
}

@Composable
internal fun photoDescription(photo: PhotoMetadata, zone: ZoneId): String =
    stringResource(
        R.string.dated_photo_accessibility,
        readableTime(photo.capturedAt, zone),
        photo.caption.ifBlank { stringResource(R.string.photo_no_caption) },
    )
