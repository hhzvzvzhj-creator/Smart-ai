package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationManager
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AppLanguage
import com.example.data.remote.WeatherService
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.theme.SmartAiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private const val TILE_SIZE = 256.0
private const val MIN_ZOOM = 5
private const val MAX_ZOOM = 17
private const val DEFAULT_PAKISTAN_LAT = 33.95
private const val DEFAULT_PAKISTAN_LON = 73.00

private object OsmTileMemoryCache {
    private val cache = LruCache<String, ImageBitmap>(120)
    fun get(key: String): ImageBitmap? = synchronized(cache) { cache.get(key) }
    fun put(key: String, bitmap: ImageBitmap) = synchronized(cache) { cache.put(key, bitmap) }
}

private val tileHttpClient by lazy {
    OkHttpClient.Builder().build()
}

@Composable
fun VillagePinPickerScreen(
    initialPlaceName: String,
    language: AppLanguage,
    onSavePin: (villageName: String, lat: Double, lon: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler { onDismiss() }
    val ext = SmartAiTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val isUrdu = language == AppLanguage.URDU || language == AppLanguage.PAKISTANI_URDU
    val isRoman = language == AppLanguage.ROMAN_URDU

    var villageName by remember(initialPlaceName) { mutableStateOf(initialPlaceName.trim()) }
    var centerLat by remember { mutableDoubleStateOf(DEFAULT_PAKISTAN_LAT) }
    var centerLon by remember { mutableDoubleStateOf(DEFAULT_PAKISTAN_LON) }
    var zoom by remember { mutableIntStateOf(7) }

    var pinnedLat by remember { mutableStateOf<Double?>(null) }
    var pinnedLon by remember { mutableStateOf<Double?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val loadedTiles = remember { mutableStateMapOf<String, ImageBitmap>() }

    fun applyDeviceLocation() {
        val loc = getBestLastKnownLocation(context)
        if (loc != null) {
            centerLat = loc.latitude
            centerLon = loc.longitude
            pinnedLat = loc.latitude
            pinnedLon = loc.longitude
            zoom = 14
            statusMessage = when {
                isUrdu -> "آپ کی موجودہ لوکیشن پر پن لگا دیا گیا ہے۔"
                isRoman -> "Aap ki mojooda location par pin lag gaya hai."
                else -> "Pinned to your current GPS location."
            }
        } else {
            statusMessage = when {
                isUrdu -> "فون کی لوکیشن دستیاب نہیں — نقشے پر اپنا گاؤں خود ٹیپ کریں۔"
                isRoman -> "GPS location nahi mili — map par apna gaon khud tap karein."
                else -> "No cached GPS location found — please tap your village directly on the map."
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            applyDeviceLocation()
        } else {
            statusMessage = when {
                isUrdu -> "لوکیشن کی اجازت نہیں ملی — نقشے پر اپنا گاؤں ٹیپ کریں۔"
                isRoman -> "Location permission nahi mili — map par apna gaon tap karein."
                else -> "Location permission denied — tap your village directly on the map."
            }
        }
    }

    fun requestMyLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            applyDeviceLocation()
        } else {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.backgroundDeep)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isUrdu -> "نقشے پر اپنا گاؤں پن کریں"
                        isRoman -> "Map par apna gaon pin karein"
                        else -> "Pin Your Village on Map"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = when {
                        isUrdu -> "اپنے گاؤں پر ایک بار ٹیپ کریں یا Use My Location دبائیں۔ یہ جگہ ہمیشہ محفوظ رہے گی۔"
                        isRoman -> "Apne gaon par aik baar tap karein ya Use My Location dabayein. Ye jagah hamesha save rahegi."
                        else -> "Tap your exact village once or press Use My Location. It will be saved permanently."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("map_pin_close_button"),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close map picker")
            }
        }

        // Village name field
        OutlinedTextField(
            value = villageName,
            onValueChange = { villageName = it },
            label = {
                Text(
                    when {
                        isUrdu -> "گاؤں یا شہر کا نام"
                        isRoman -> "Gaon ya shehar ka naam"
                        else -> "Village or city name"
                    }
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("map_pin_name_input"),
        )

        // Interactive OpenStreetMap Tile Canvas
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0E172A)),
        ) {
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val tileSizePx = TILE_SIZE.toFloat()

            val centerWorld = latLonToWorldPixel(centerLat, centerLon, zoom)
            val topLeftWorldX = centerWorld.x - widthPx / 2.0
            val topLeftWorldY = centerWorld.y - heightPx / 2.0

            val maxTileIndex = (1 shl zoom) - 1
            val minTileX = floor(topLeftWorldX / TILE_SIZE).toInt().coerceIn(0, maxTileIndex)
            val maxTileX = floor((topLeftWorldX + widthPx) / TILE_SIZE).toInt().coerceIn(0, maxTileIndex)
            val minTileY = floor(topLeftWorldY / TILE_SIZE).toInt().coerceIn(0, maxTileIndex)
            val maxTileY = floor((topLeftWorldY + heightPx) / TILE_SIZE).toInt().coerceIn(0, maxTileIndex)

            // Fetch visible OSM tiles smoothly in background
            LaunchedEffect(zoom, minTileX, maxTileX, minTileY, maxTileY) {
                for (tx in minTileX..maxTileX) {
                    for (ty in minTileY..maxTileY) {
                        val key = "$zoom/$tx/$ty"
                        if (loadedTiles.containsKey(key)) continue
                        val cached = OsmTileMemoryCache.get(key)
                        if (cached != null) {
                            loadedTiles[key] = cached
                            continue
                        }
                        launch(Dispatchers.IO) {
                            val bmp = fetchOsmTile(zoom, tx, ty)
                            if (bmp != null) {
                                OsmTileMemoryCache.put(key, bmp)
                                withContext(Dispatchers.Main) {
                                    loadedTiles[key] = bmp
                                }
                            }
                        }
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("map_pin_canvas")
                    .pointerInput(zoom, widthPx, heightPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val currentWorld = latLonToWorldPixel(centerLat, centerLon, zoom)
                            val maxWorld = TILE_SIZE * (1 shl zoom)
                            val nextX = (currentWorld.x - dragAmount.x).coerceIn(0.0, maxWorld)
                            val nextY = (currentWorld.y - dragAmount.y).coerceIn(0.0, maxWorld)
                            val (nextLat, nextLon) = worldPixelToLatLon(nextX, nextY, zoom)
                            centerLat = nextLat.coerceIn(-85.0, 85.0)
                            centerLon = nextLon.coerceIn(-180.0, 180.0)
                        }
                    }
                    .pointerInput(zoom, widthPx, heightPx) {
                        detectTapGestures { offset ->
                            val currentWorld = latLonToWorldPixel(centerLat, centerLon, zoom)
                            val worldX = currentWorld.x - widthPx / 2.0 + offset.x
                            val worldY = currentWorld.y - heightPx / 2.0 + offset.y
                            val (lat, lon) = worldPixelToLatLon(worldX, worldY, zoom)
                            pinnedLat = lat.coerceIn(-85.0, 85.0)
                            pinnedLon = lon.coerceIn(-180.0, 180.0)
                            statusMessage = null
                        }
                    },
            ) {
                // Draw loaded OpenStreetMap tiles
                for (tx in minTileX..maxTileX) {
                    for (ty in minTileY..maxTileY) {
                        val key = "$zoom/$tx/$ty"
                        val screenX = (tx * TILE_SIZE - topLeftWorldX).roundToInt()
                        val screenY = (ty * TILE_SIZE - topLeftWorldY).roundToInt()
                        val tile = loadedTiles[key]
                        if (tile != null) {
                            drawImage(
                                image = tile,
                                dstOffset = IntOffset(screenX, screenY),
                                dstSize = IntSize(tileSizePx.roundToInt() + 1, tileSizePx.roundToInt() + 1),
                            )
                        } else {
                            drawRect(
                                color = Color(0xFF17223B),
                                topLeft = Offset(screenX.toFloat(), screenY.toFloat()),
                                size = androidx.compose.ui.geometry.Size(tileSizePx, tileSizePx),
                            )
                            drawLine(
                                color = Color(0xFF263659),
                                start = Offset(screenX.toFloat(), screenY.toFloat()),
                                end = Offset(screenX + tileSizePx, screenY.toFloat()),
                                strokeWidth = 1f,
                            )
                            drawLine(
                                color = Color(0xFF263659),
                                start = Offset(screenX.toFloat(), screenY.toFloat()),
                                end = Offset(screenX.toFloat(), screenY + tileSizePx),
                                strokeWidth = 1f,
                            )
                        }
                    }
                }

                // Draw dropped pin marker
                val pLat = pinnedLat
                val pLon = pinnedLon
                if (pLat != null && pLon != null) {
                    val pWorld = latLonToWorldPixel(pLat, pLon, zoom)
                    val px = (pWorld.x - topLeftWorldX).toFloat()
                    val py = (pWorld.y - topLeftWorldY).toFloat()
                    drawCircle(color = Color(0x55EF4444), radius = 34f, center = Offset(px, py))
                    drawCircle(color = Color(0xFFEF4444), radius = 14f, center = Offset(px, py))
                    drawCircle(color = Color.White, radius = 6f, center = Offset(px, py))
                }
            }

            // Zoom Controls (+ / -)
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = ext.backgroundDeep.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ext.glassBorderSubtle),
                ) {
                    IconButton(
                        onClick = { zoom = (zoom + 1).coerceAtMost(MAX_ZOOM) },
                        modifier = Modifier.testTag("map_zoom_in"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Zoom in", tint = Color.White)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = ext.backgroundDeep.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ext.glassBorderSubtle),
                ) {
                    IconButton(
                        onClick = { zoom = (zoom - 1).coerceAtLeast(MIN_ZOOM) },
                        modifier = Modifier.testTag("map_zoom_out"),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", tint = Color.White)
                    }
                }
            }

            // OSM Attribution badge
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
                shape = RoundedCornerShape(8.dp),
                color = ext.backgroundDeep.copy(alpha = 0.78f),
            ) {
                Text(
                    text = "© OpenStreetMap contributors • Zoom $zoom",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            // Helper hint when pin not dropped yet
            if (pinnedLat == null) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = ext.backgroundDeep.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ext.glowCyan.copy(alpha = 0.6f)),
                ) {
                    Text(
                        text = when {
                            isUrdu -> "گاؤں پر ٹیپ کریں"
                            isRoman -> "Map par tap karein"
                            else -> "Tap your village on map"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.glowCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Pin Coordinates Status Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = if (pinnedLat != null) ext.glowCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(modifier = Modifier.weight(1f)) {
                    val lat = pinnedLat
                    val lon = pinnedLon
                    Text(
                        text = if (lat != null && lon != null) {
                            "${"%.5f".format(Locale.US, lat)}, ${"%.5f".format(Locale.US, lon)}"
                        } else {
                            when {
                                isUrdu -> "ابھی کوئی پن منتخب نہیں ہوا"
                                isRoman -> "Abhi koi pin select nahi hua"
                                else -> "No pin selected yet"
                            }
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.glowCyan,
                        )
                    }
                }
            }
        }

        // Bottom Buttons: Use My Location + Save Pin & Show Weather
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { requestMyLocation() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp).testTag("map_pin_use_location"),
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isUrdu -> "Use My Location"
                        isRoman -> "Use My Location"
                        else -> "Use My Location"
                    },
                    maxLines = 1,
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                val canSave = pinnedLat != null && pinnedLon != null && villageName.isNotBlank()
                NeonPrimaryButton(
                    label = when {
                        isUrdu -> "محفوظ کریں اور موسم دیکھیں"
                        isRoman -> "Save & Mausam Dekhein"
                        else -> "Save Pin & Weather"
                    },
                    enabled = canSave,
                    onClick = {
                        val lat = pinnedLat ?: return@NeonPrimaryButton
                        val lon = pinnedLon ?: return@NeonPrimaryButton
                        val name = villageName.trim()
                        if (name.isNotEmpty()) {
                            onSavePin(name, lat, lon)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("map_pin_save_button"),
                )
            }
        }
    }
}

private data class WorldPoint(val x: Double, val y: Double)

private fun latLonToWorldPixel(lat: Double, lon: Double, zoom: Int): WorldPoint {
    val safeLat = lat.coerceIn(-85.0511, 85.0511)
    val n = 2.0.pow(zoom)
    val x = ((lon + 180.0) / 360.0) * n * TILE_SIZE
    val latRad = Math.toRadians(safeLat)
    val y = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0) * n * TILE_SIZE
    return WorldPoint(x, y)
}

private fun worldPixelToLatLon(x: Double, y: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val lon = (x / (n * TILE_SIZE)) * 360.0 - 180.0
    val mercY = PI * (1.0 - 2.0 * y / (n * TILE_SIZE))
    val lat = Math.toDegrees(atan(sinh(mercY)))
    return lat to lon
}

private fun fetchOsmTile(zoom: Int, x: Int, y: Int): ImageBitmap? {
    return runCatching {
        val url = "https://tile.openstreetmap.org/$zoom/$x/$y.png"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", WeatherService.NOMINATIM_USER_AGENT)
            .build()
        tileHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val bytes = response.body?.bytes() ?: return@use null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }.getOrNull()
}

@SuppressLint("MissingPermission")
private fun getBestLastKnownLocation(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    return providers.firstNotNullOfOrNull { provider ->
        runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
    }
}
