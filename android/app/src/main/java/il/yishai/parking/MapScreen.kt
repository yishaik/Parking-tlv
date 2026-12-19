package il.yishai.parking

import android.content.Context
import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.FolderOverlay
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import kotlin.math.cos
import kotlin.math.hypot

/** The city's own Hebrew base map (ArcGIS cached tiles, Web Mercator). */
private class CityTiles : OnlineTileSourceBase(
    "TLV-Heb", 0, 21, 256, "",
    arrayOf("https://gisn.tel-aviv.gov.il/arcgis/rest/services/WM/IView2MapHebWM/MapServer"), "© עיריית תל אביב-יפו",
) {
    override fun getTileURLString(index: Long): String =
        "${baseUrl}/tile/${MapTileIndex.getZoom(index)}/${MapTileIndex.getY(index)}/${MapTileIndex.getX(index)}"
}

private fun dot(color: Int, sizePx: Int, stroke: Int = AColor.WHITE) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL; setColor(color); setStroke(3, stroke); setSize(sizePx, sizePx)
}

/** Short colored stroke along the nearest street centreline, so a mark reads like painted curb. */
private fun curbSegment(repo: ParkingRepository, lat: Double, lon: Double, halfMeters: Double = 12.0): List<GeoPoint> {
    val kx = 111320.0 * cos(Math.toRadians(lat)); val ky = 110540.0
    var best: Triple<Double, DoubleArray, DoubleArray>? = null
    for (s in repo.streets) for (p in s.paths) for (i in 1 until p.size) {
        val ax = (p[i - 1][0] - lon) * kx; val ay = (p[i - 1][1] - lat) * ky
        val bx = (p[i][0] - lon) * kx; val by = (p[i][1] - lat) * ky
        val dx = bx - ax; val dy = by - ay; val len2 = dx * dx + dy * dy
        if (len2 == 0.0) continue
        val t = (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
        val d = hypot(ax + t * dx, ay + t * dy)
        if (best == null || d < best.first) best = Triple(d, doubleArrayOf(ax + t * dx, ay + t * dy), doubleArrayOf(dx, dy))
    }
    val b = best ?: return listOf(GeoPoint(lat, lon), GeoPoint(lat + 0.00005, lon))
    if (b.first > 30) return listOf(GeoPoint(lat, lon), GeoPoint(lat + 0.00005, lon))
    val len = hypot(b.third[0], b.third[1])
    // Offset toward the tapped side of the street so each side can carry its own color.
    val side = if (b.first > 1) doubleArrayOf(-b.second[0] / b.first * 4, -b.second[1] / b.first * 4) else doubleArrayOf(0.0, 0.0)
    val ux = b.third[0] / len; val uy = b.third[1] / len
    fun pt(s: Double) = GeoPoint(lat + (b.second[1] + side[1] + uy * s) / ky, lon + (b.second[0] + side[0] + ux * s) / kx)
    return listOf(pt(-halfMeters), pt(halfMeters))
}

/** Point layers on the map. Dense ones only show once zoomed in close enough to read them. */
enum class MapLayer(val label: String, val color: Long, val minZoom: Double) {
    GARAGES("אחוזות החוף", 0xFF22C55E, 13.0),
    NEAR_HOME("קרוב לבית", 0xFF3B82F6, 13.0),
    OTHER_LOTS("חניון נוסף", 0xFF8B5CF6, 15.5),
    LOADING("פריקה וטעינה", 0xFFF59E0B, 16.5),
    AUTOTEL("אוטותל", 0xFF6B7280, 16.5);

    companion object {
        private fun prefs(ctx: Context) = ctx.getSharedPreferences("map", Context.MODE_PRIVATE)
        fun load(ctx: Context): Set<MapLayer> =
            prefs(ctx).getString("layers", null)?.split(",")?.mapNotNull { n -> entries.firstOrNull { it.name == n } }?.toSet() ?: entries.toSet()
        fun save(ctx: Context, on: Set<MapLayer>) = prefs(ctx).edit().putString("layers", on.joinToString(",") { it.name }).apply()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MapScreen(
    repo: ParkingRepository,
    garages: List<Garage>,
    spot: Spot?,
    center: Pair<Double, Double>?,
    events: List<ParkingEvent>,
    onBack: () -> Unit,
    onCurbsChanged: () -> Unit,
    onCarMoved: () -> Unit = {},
    pickCar: Boolean = false,
) {
    val ctx = LocalContext.current
    val curbs = remember { CurbStore(ctx) }
    var marks by remember { mutableStateOf(curbs.all()) }
    var pending by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var mapRef by remember { mutableStateOf<MapView?>(null) }

    val odds = remember(events) { Planner.odds(events) }
    var layers by remember { mutableStateOf(MapLayer.load(ctx)) }
    // Layers switched on but hidden because the map is zoomed out; changes only when crossing a threshold.
    var tooFar by remember { mutableStateOf(emptySet<MapLayer>()) }
    val folders = remember { mutableMapOf<MapLayer, FolderOverlay>() }
    fun applyLayers(map: MapView) {
        val z = map.zoomLevelDouble
        folders.forEach { (l, f) -> f.isEnabled = l in layers && z >= l.minZoom }
        val far = layers.filter { z < it.minZoom }.toSet()
        if (far != tooFar) tooFar = far
        map.invalidate()
    }
    fun redraw(map: MapView) {
        drawOverlays(ctx, map, repo, garages, spot, marks, odds, folders) { lat, lon -> pending = lat to lon }
        applyLayers(map)
    }

    val panelBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                Configuration.getInstance().apply { userAgentValue = c.packageName; load(c, c.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)) }
                MapView(c).apply {
                    setTileSource(CityTiles())
                    setMultiTouchControls(true)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    controller.setZoom(17.5)
                    val (la, lo) = center ?: (32.0917 to 34.7816)
                    controller.setCenter(GeoPoint(la, lo))
                    mapRef = this
                    addMapListener(object : MapListener {
                        override fun onScroll(event: ScrollEvent?) = false
                        override fun onZoom(event: ZoomEvent?): Boolean { applyLayers(this@apply); return false }
                    })
                }
            },
        )
        // Rebuild overlays only when their data changes, not on every recomposition.
        LaunchedEffect(mapRef, marks, garages, spot, odds) { mapRef?.let { redraw(it) } }
        LaunchedEffect(layers) { mapRef?.let { applyLayers(it) } }
        DisposableEffect(Unit) { onDispose { mapRef?.onDetach() } }

        // Header
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = panelBorder,
                shadowElevation = 4.dp,
            ) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "חזרה") }
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = panelBorder,
                    shadowElevation = 4.dp,
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(
                            "מפת חניה · אזור ${repo.rules.permitZone ?: ""}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "לחיצה ארוכה על מדרכה = סימון",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (center != null || spot != null) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = {
                        val target = center ?: spot?.let { it.lat to it.lon }
                        if (target != null) mapRef?.controller?.animateTo(GeoPoint(target.first, target.second))
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    border = panelBorder,
                    shadowElevation = 4.dp,
                ) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.GpsFixed, "מרכז מפה", Modifier.size(20.dp))
                    }
                }
            }
        }

        // Center target reticle
        if (pickCar) {
            Box(
                Modifier.align(Alignment.Center).size(42.dp).clip(CircleShape)
                    .background(Color(0xFFEF4444)).border(3.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.DirectionsCar, null, Modifier.size(22.dp), tint = Color.White)
            }
        } else {
            Box(
                Modifier.align(Alignment.Center).size(20.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.18f)).border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF111827)))
            }
        }

        // Legend + mark-here dock
        Surface(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp).fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = panelBorder,
            shadowElevation = 6.dp,
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MapLayer.entries.forEach { l ->
                        LayerChip(Color(l.color), l.label, on = l in layers, far = l in tooFar) {
                            layers = if (l in layers) layers - l else layers + l
                            MapLayer.save(ctx, layers)
                        }
                    }
                    Legend(Color(0xFFEF4444), "הרכב שלי")
                }
                if (tooFar.isNotEmpty()) Text(
                    "קרב את המפה כדי לראות: ${tooFar.joinToString { it.label }}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (odds.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Legend(Color(0xFF22C55E), "קל למצוא (${BUCKET_LABELS[bucketOf(System.currentTimeMillis())]})")
                    Legend(Color(0xFFF59E0B), "בינוני")
                    Legend(Color(0xFFEF4444), "קשה")
                }
                if (pickCar) {
                    Text(
                        "הזז את המפה כך שהמרכז על הרכב ולחץ \"הרכב כאן\", או לחיצה ארוכה על המקום.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary).clickable {
                                val c = mapRef?.mapCenter ?: return@clickable
                                Parking.relocate(ctx, c.latitude, c.longitude); onCarMoved()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Outlined.DirectionsCar, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("הרכב כאן (מרכז המפה)", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${marks.size} סימונים", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Surface(
                        onClick = {
                            mapRef?.mapCenter?.let { c -> pending = c.latitude to c.longitude }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.MyLocation, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("סמן במרכז המפה", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    pending?.let { (lat, lon) ->
        val street = remember(lat, lon) { repo.streetNear(lat, lon) }
        val existing = marks.firstOrNull { Geo.distance(it.lat, it.lon, lat, lon) < 8 }
        ModalBottomSheet(onDismissRequest = { pending = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(street?.let { "רחוב $it" } ?: "לא זוהה רחוב קרוב", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Forgot to save, or the saved spot is off: put the car exactly here.
                Row(
                    Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary).clickable {
                            Parking.relocate(ctx, lat, lon); pending = null; onCarMoved()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Outlined.DirectionsCar, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("הרכב שלי חונה כאן", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                Text("מה הסימון כאן?", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurbType.entries.forEach { t ->
                        val chipShape = RoundedCornerShape(14.dp)
                        Row(
                            Modifier.clip(chipShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), chipShape)
                                .clickable {
                                    curbs.add(lat, lon, t, street, "map"); marks = curbs.all(); pending = null; onCurbsChanged()
                                }.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CurbSwatch(t)
                            Spacer(Modifier.width(8.dp))
                            Text(t.label, fontSize = 14.sp)
                        }
                    }
                }
                if (existing != null) TextButton(
                    onClick = { curbs.delete(existing.id); marks = curbs.all(); pending = null; onCurbsChanged() },
                ) {
                    Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp), tint = Color(0xFFEF4444))
                    Spacer(Modifier.width(6.dp))
                    Text("מחק את הסימון הקיים (${CurbType.of(existing.type)?.label ?: existing.type})", color = Color(0xFFEF4444))
                }
            }
        }
    }
}

/** Legend entry that also switches its layer on and off. Faded when off or hidden by zoom. */
@Composable
private fun LayerChip(color: Color, label: String, on: Boolean, far: Boolean, onClick: () -> Unit) {
    val alpha = if (!on) 0.35f else if (far) 0.6f else 1f
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.clip(shape)
            .background(if (on) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f) else Color.Transparent)
            .border(1.dp, if (on) color.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), shape)
            .clickable(onClick = onClick).padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color.copy(alpha = alpha)))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 11.sp, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(Modifier.padding(vertical = 5.dp, horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Curb swatch: striped for blue-white / red-white, solid otherwise. */
@Composable
fun CurbSwatch(t: CurbType) {
    Row(Modifier.width(28.dp).height(12.dp).clip(RoundedCornerShape(3.dp))) {
        val striped = t == CurbType.BLUE_WHITE || t == CurbType.RED_WHITE || t == CurbType.PREFERRED
        repeat(4) { i ->
            Box(Modifier.weight(1f).fillMaxSize().background(if (striped && i % 2 == 1) Color.White else Color(t.color)))
        }
    }
}

private fun drawOverlays(
    ctx: Context, map: MapView, repo: ParkingRepository, garages: List<Garage>, spot: Spot?, marks: List<CurbMark>,
    odds: Map<String, StreetOdds>, folders: MutableMap<MapLayer, FolderOverlay>, onLongPress: (Double, Double) -> Unit,
) {
    map.overlays.filterIsInstance<MyLocationNewOverlay>().forEach { it.disableMyLocation() }
    map.overlays.clear()
    map.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
        override fun singleTapConfirmedHelper(p: GeoPoint?) = false
        override fun longPressHelper(p: GeoPoint?): Boolean { p?.let { onLongPress(it.latitude, it.longitude) }; return true }
    }))

    // Permit zone outline
    repo.permitZoneRings.forEach { ring ->
        map.overlays.add(Polygon(map).apply {
            points = ring.map { GeoPoint(it[1], it[0]) }
            fillPaint.color = AColor.argb(28, 37, 99, 235)
            outlinePaint.color = AColor.argb(230, 37, 99, 235); outlinePaint.strokeWidth = 9f
            outlinePaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(28f, 14f), 0f)
            setOnClickListener { _, _, _ -> false }
        })
    }

    // Parking odds per street (from the user's history), wide translucent strokes under everything else
    if (odds.isNotEmpty()) repo.streets.forEach { st ->
        val o = odds[st.name] ?: return@forEach
        val color = when (o.level) { 2 -> AColor.argb(110, 34, 197, 94); 1 -> AColor.argb(110, 245, 158, 11); else -> AColor.argb(110, 239, 68, 68) }
        st.paths.forEach { p ->
            map.overlays.add(Polyline(map).apply {
                setPoints(p.map { GeoPoint(it[1], it[0]) }); outlinePaint.color = color; outlinePaint.strokeWidth = 22f
                title = "${st.name}: ${o.parkings} חניות, חיפוש ממוצע ${o.avgSearchMinutes.toInt()} ד׳" + if (o.sameTimeOfDay) "" else " (כל שעות היום)"
            })
        }
    }

    // Curb marks as painted strokes
    marks.forEach { m ->
        val t = CurbType.of(m.type) ?: return@forEach
        val seg = curbSegment(repo, m.lat, m.lon)
        val striped = t == CurbType.BLUE_WHITE || t == CurbType.RED_WHITE || t == CurbType.PREFERRED
        map.overlays.add(Polyline(map).apply {
            setPoints(seg); outlinePaint.color = t.color.toInt(); outlinePaint.strokeWidth = 14f; outlinePaint.strokeCap = Paint.Cap.BUTT
            title = "${t.label}${m.street?.let { " · $it" } ?: ""}"
        })
        if (striped) map.overlays.add(Polyline(map).apply {
            setPoints(seg); outlinePaint.color = AColor.WHITE; outlinePaint.strokeWidth = 14f; outlinePaint.strokeCap = Paint.Cap.BUTT
            outlinePaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(14f, 14f), 0f)
        })
    }

    fun marker(lat: Double, lon: Double, color: Int, size: Int, title: String, snippet: String = "") = Marker(map).apply {
        position = GeoPoint(lat, lon); icon = dot(color, size); setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        this.title = title; this.snippet = snippet
    }
    // Smallest first so the important lots draw on top; each layer in its own folder for toggling.
    folders.clear()
    MapLayer.entries.reversed().forEach { l -> folders[l] = FolderOverlay().also { map.overlays.add(it) } }
    fun add(l: MapLayer, m: Marker) = folders.getValue(l).add(m)
    repo.autotel.forEach { add(MapLayer.AUTOTEL, marker(it.lat, it.lon, AColor.rgb(107, 114, 128), 22, "אוטותל: חניה שמורה", it.label)) }
    repo.loadingSigns.forEach { add(MapLayer.LOADING, marker(it.lat, it.lon, AColor.rgb(245, 158, 11), 24, "פריקה וטעינה", it.text)) }
    repo.otherLots.forEach { l ->
        add(MapLayer.OTHER_LOTS, marker(l.lat, l.lon, AColor.rgb(139, 92, 246), 34, l.name,
            listOfNotNull(l.kind, l.spots?.let { "$it מקומות" }, when (l.free) { true -> "חינם"; false -> "בתשלום"; null -> null }, "מקור: ${l.source}").joinToString(" · ")))
    }
    repo.nightLots.forEach { add(MapLayer.NEAR_HOME, marker(it.lat, it.lon, AColor.rgb(59, 130, 246), 38, "קרוב לבית: ${it.name}", it.notes)) }
    garages.forEach { g ->
        add(MapLayer.GARAGES, marker(g.lat, g.lon, AColor.rgb(34, 197, 94), 40, g.name, "${statusLabel(g.status)} · ${g.dayTariff.take(120)}"))
    }
    spot?.let { map.overlays.add(marker(it.lat, it.lon, AColor.rgb(239, 68, 68), 48, "הרכב שלי", it.timeText())) }

    if (Perms.hasLocation(ctx)) map.overlays.add(MyLocationNewOverlay(GpsMyLocationProvider(ctx), map).apply { enableMyLocation() })
    map.invalidate()
}
