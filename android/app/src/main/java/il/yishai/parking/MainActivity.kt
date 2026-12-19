package il.yishai.parking

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalParking
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val AppLightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    background = Color(0xFFF4F5F8),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFF4F5F8),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE7EAF0),
    onSurfaceVariant = Color(0xFF4B5563),
    outlineVariant = Color(0xFFD5D9E2),
)

private val AppDarkColors = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0B1F44),
    primaryContainer = Color(0xFF172554),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF0E1116),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF232834),
    onSurfaceVariant = Color(0xFF9CA3AF),
    outlineVariant = Color(0xFF2D3340),
)

class MainActivity : ComponentActivity() {
    private val classifyRequest = mutableStateOf<String?>(null)
    private val parkRequest = mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Notifications.EXTRA_CLASSIFY)?.let { classifyRequest.value = it }
        if (intent.action == ACTION_PARK_HERE) parkRequest.value = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        classifyRequest.value = intent?.getStringExtra(Notifications.EXTRA_CLASSIFY)
        parkRequest.value = intent?.action == ACTION_PARK_HERE
        WeeklyReport.schedule(this)
        GarageWatch.schedule(this)
        Reminders.permitRenewal(this, ParkingRepository.get(this).rules.permit)
        val prefs = getSharedPreferences("ui", MODE_PRIVATE)
        setContent {
            // "system" | "dark" | "light"
            var themeMode by remember { mutableStateOf(prefs.getString("theme", "system") ?: "system") }
            val systemDark = isSystemInDarkTheme()
            val dark = when (themeMode) { "dark" -> true; "light" -> false; else -> systemDark }
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            MaterialTheme(colorScheme = if (dark) AppDarkColors else AppLightColors) {
                ParkingScreen(
                    dark = dark,
                    themeMode = themeMode,
                    onThemeToggle = {
                        themeMode = when (themeMode) { "system" -> "dark"; "dark" -> "light"; else -> "system" }
                        prefs.edit().putString("theme", themeMode).apply()
                    },
                    parkRequested = parkRequest.value,
                    consumePark = { parkRequest.value = false },
                    classifyFromNotification = classifyRequest.value,
                ) { classifyRequest.value = null }
            }
        }
    }
}

/** Semantic colors for the status hero and occupancy dots. */
private data class Tone(val container: Color, val strong: Color, val onStrong: Color, val text: Color)

private fun tone(free: Boolean?, dark: Boolean): Tone = when (free) {
    true -> if (dark) Tone(Color(0xFF12321F), Color(0xFF3DD68C), Color(0xFF06210F), Color(0xFFB8F2D2)) else Tone(Color(0xFFDDF5E7), Color(0xFF1E8E53), Color.White, Color(0xFF0E5130))
    false -> if (dark) Tone(Color(0xFF3A2710), Color(0xFFF5A524), Color(0xFF2B1A04), Color(0xFFFBDDB0)) else Tone(Color(0xFFFDEBD3), Color(0xFFC9730A), Color.White, Color(0xFF6B3D04))
    null -> if (dark) Tone(Color(0xFF1C1F26), Color(0xFF5B6270), Color.White, Color(0xFFC9CED8)) else Tone(Color(0xFFE6E8EC), Color(0xFF6B7280), Color.White, Color(0xFF374151))
}

private fun occupancyColor(s: String) = when (s) {
    "פנוי" -> Color(0xFF22C55E)
    "מעט" -> Color(0xFFF59E0B)
    "מלא", "סגור" -> Color(0xFFEF4444)
    else -> Color(0xFF9CA3AF)
}

private const val HERE = -1

data class UiState(
    val loading: Boolean = true,
    val myLat: Double? = null,
    val myLon: Double? = null,
    val myZone: Int? = null,
    val garages: List<Garage> = emptyList(),
    val live: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParkingScreen(
    dark: Boolean, themeMode: String, onThemeToggle: () -> Unit, parkRequested: Boolean, consumePark: () -> Unit,
    classifyFromNotification: String?, consumeClassify: () -> Unit,
) {
    val ctx = LocalContext.current.applicationContext
    val repo = remember { ParkingRepository.get(ctx) }
    val store = remember { LastSpotStore(ctx) }
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(UiState()) }
    var focus by remember { mutableStateOf<Int?>(null) }
    var locatedAt by remember { mutableStateOf<LocalDateTime?>(null) }
    var spot by remember { mutableStateOf(store.load()) }
    var carName by remember { mutableStateOf(store.carDeviceName) }
    var hasBackground by remember { mutableStateOf(Perms.hasBackground(ctx)) }
    var setupOpen by remember { mutableStateOf(false) }
    var pickCar by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var pangoEnd by remember { mutableStateOf(PangoSession.endTime(ctx)) }
    var showMap by remember { mutableStateOf(false) }
    var heroExpanded by remember { mutableStateOf(false) }
    var notices by remember { mutableStateOf<List<Notice>>(emptyList()) }
    var overrideUntil by remember { mutableStateOf(FreeOverride.until(ctx)) }
    var watchTick by remember { mutableIntStateOf(0) }
    var pickCarOnMap by remember { mutableStateOf(false) }
    var crashReport by remember { mutableStateOf(CrashLog.report(ctx)) }
    val curbStore = remember { CurbStore(ctx) }
    var curbMarks by remember { mutableStateOf(curbStore.all()) }
    val assignedPrefs = remember { ctx.getSharedPreferences("assigned", Context.MODE_PRIVATE) }
    var assigned by remember { mutableStateOf(assignedPrefs.getStringSet("lots", emptySet())!!.toSet()) }
    var askPango by remember { mutableStateOf(false) }
    val history = remember { HistoryStore(ctx) }
    var events by remember { mutableStateOf(history.all()) }
    var classifying by remember { mutableStateOf<ParkingEvent?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(classifyFromNotification) {
        classifyFromNotification?.let { id -> history.get(id)?.let { classifying = it }; consumeClassify() }
    }
    // Pop the curb picker on open if the last parking (within 3 hours) has no type yet and wasn't dismissed.
    LaunchedEffect(Unit) {
        val last = history.all().firstOrNull()
        val dismissed = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("dismissedClassify", null)
        if (classifying == null && last != null && last.type == null && last.id != dismissed &&
            System.currentTimeMillis() - last.time < 3 * 3600_000L
        ) classifying = last
    }
    BackHandler(enabled = showHistory || showMap) { showHistory = false; showMap = false }

    fun refresh() {
        scope.launch {
            state = state.copy(loading = true)
            val loc = LocationHelper.current(ctx)
            val (garages, live) = repo.garages()
            val zone = loc?.let { repo.zoneAt(it.latitude, it.longitude) }
            state = UiState(false, loc?.latitude, loc?.longitude, zone, garages, live)
            if (loc != null) locatedAt = LocalDateTime.now()
            focus = HERE
            spot = store.load()
        }
    }

    val locationPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    val backgroundPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasBackground = Perms.hasBackground(ctx) }
    val btPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) pickCar = true }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !Perms.has(ctx, Manifest.permission.POST_NOTIFICATIONS)) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        scope.launch { Sync.push(ctx) }
    }
    LaunchedEffect(Unit) { notices = Notices.fetch() }
    // Widget / Quick Settings tile: save the spot as soon as we have a location.
    LaunchedEffect(parkRequested) {
        if (!parkRequested) return@LaunchedEffect
        consumePark()
        val loc = LocationHelper.current(ctx)
        if (loc != null) {
            val e = Parking.record(ctx, loc.latitude, loc.longitude, "manual")
            spot = store.load(); events = history.all(); classifying = e
        }
    }
    LaunchedEffect(Unit) {
        if (Perms.hasLocation(ctx)) refresh()
        else locationPerm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    if (pickCar) CarPicker(
        ctx = ctx,
        onPick = { addr, name ->
            store.carDeviceAddress = addr; store.carDeviceName = name; carName = name; pickCar = false
        },
        onDismiss = { pickCar = false },
    )

    if (setupOpen) AlertDialog(
        onDismissRequest = { setupOpen = false },
        title = { Text("שמירת חניה אוטומטית", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("כשה-Bluetooth של הרכב מתנתק, האפליקציה שומרת איפה חנית.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SetupStep(1, "בחר את הרכב", carName ?: "לא נבחר", carName != null) {
                    if (Perms.hasBtConnect(ctx)) pickCar = true
                    else if (Build.VERSION.SDK_INT >= 31) btPerm.launch(Manifest.permission.BLUETOOTH_CONNECT)
                }
                SetupStep(2, "אשר מיקום 'תמיד'", if (hasBackground) "מאושר" else "נדרש לשמירה ברקע", hasBackground) {
                    if (Build.VERSION.SDK_INT >= 29) backgroundPerm.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
            }
        },
        confirmButton = { TextButton(onClick = { setupOpen = false }) { Text("סגור") } },
    )

    if (askPango) AlertDialog(
        onDismissRequest = { askPango = false },
        title = { Text("לכמה זמן הפעלת בפנגו?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("אזכיר לך 10 דקות לפני הסוף, כדי לחדש.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(30 to "חצי שעה", 60 to "שעה", 120 to "שעתיים", 180 to "3 שעות", 240 to "4 שעות").forEach { (m, label) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .clickable {
                                PangoSession.start(ctx, m); pangoEnd = PangoSession.endTime(ctx); askPango = false
                            }.padding(vertical = 12.dp, horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Schedule, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { askPango = false }) { Text("לא הפעלתי") } },
    )

    classifying?.let { ev ->
        ClassifySheet(
            event = ev,
            lotsFor = { t -> Lots.near(repo, ev.lat, ev.lon, state.garages, closeToHome = t == SpotType.CLOSE_TO_HOME) },
            onSave = { c ->
                Parking.classify(ctx, ev.id, c.type, c.search, c.lot, c.address, lotChosen = true)
                spot = store.load()
                Notifications.cancel(ctx, Notifications.ID_CLASSIFY)
                events = history.all(); curbMarks = curbStore.all(); classifying = null
            },
            onDismiss = {
                ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("dismissedClassify", ev.id).apply()
                classifying = null
            },
        )
    }

    val cardColor = if (dark) Color(0xFF171B22) else Color.White
    val cardBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (dark) 0.55f else 0.7f)

    if (showHistory) {
        HistoryScreen(
            cardColor = cardColor,
            onBack = { showHistory = false },
            onEdit = { classifying = it },
            onDelete = { e ->
                history.delete(e.id); events = history.all(); scope.launch { Sync.delete(ctx, e.id) }
            },
            events = events,
        )
        return
    }

    if (showMap) {
        val c = repo.places.getOrNull(focus ?: HERE)?.let { it.lat to it.lon } ?: state.myLat?.let { it to state.myLon!! }
        val carPick = pickCarOnMap
        MapScreen(
            repo = repo,
            garages = state.garages,
            spot = spot,
            center = if (carPick) spot?.let { it.lat to it.lon } ?: c else c,
            events = events,
            onBack = { showMap = false; pickCarOnMap = false; curbMarks = curbStore.all() },
            onCurbsChanged = { curbMarks = curbStore.all(); scope.launch { Sync.push(ctx) } },
            onCarMoved = {
                spot = store.load(); events = history.all(); showMap = false; pickCarOnMap = false
                android.widget.Toast.makeText(ctx, "מיקום הרכב עודכן", android.widget.Toast.LENGTH_SHORT).show()
            },
            pickCar = carPick,
        )
        return
    }

    val f = focus ?: HERE
    val place = repo.places.getOrNull(f)
    val pLat = place?.lat ?: state.myLat
    val pLon = place?.lon ?: state.myLon
    val pZone = if (place != null) repo.zoneAt(place.lat, place.lon) else state.myZone
    val onBoundary = pLat != null && pLon != null && repo.onPermitBoundary(pLat, pLon)
    val summary = if (pLat == null) null else repo.rules.summary(pZone, LocalDateTime.now(), onBoundary)
    val loadingSigns = if (pLat != null && pLon != null) repo.loadingSignsNear(pLat, pLon, 40.0) else emptyList()
    val explanation = if (pLat == null) null else repo.rules.explain(pZone, LocalDateTime.now(), onBoundary)
    val spotStreet = if (pLat != null && pLon != null) remember(pLat, pLon) { repo.streetNear(pLat, pLon, 40.0) } else null
    val curbHere = if (pLat != null && pLon != null) curbMarks.filter { Geo.distance(it.lat, it.lon, pLat, pLon) < 15 }.maxByOrNull { it.time } else null
    val autotelHere = if (pLat != null && pLon != null) repo.autotel.any { Geo.distance(it.lat, it.lon, pLat, pLon) < 25 } else false
    // (text, warning?): a warning needs attention; the rest just confirms what is here.
    val restricted = setOf(CurbType.RED_WHITE.key, CurbType.LOADING.key, CurbType.DRIVEWAY.key, CurbType.BUS_TAXI.key, CurbType.DISABLED.key, CurbType.SHORT_TERM.key)
    val localNotes = buildList {
        curbHere?.let { add("סימנת כאן: ${CurbType.of(it.type)?.label ?: it.type}" to (it.type in restricted)) }
        loadingSigns.firstOrNull()?.let { (d, sign) -> add("תמרור פריקה וטעינה ב-$d מ׳: ${sign.text}" to true) }
        if (autotelHere) add("יש כאן חניות שמורות לאוטותל, אסור לחנות בהן" to true)
        repo.rules.permit.daysLeft()?.let { d ->
            if (d < 0) add("תו החניה פג. בלי תו חידוש, החניה באזור 9 בתשלום" to true)
            else if (d <= 30) add("תו החניה פג בעוד $d ימים. חידוש באתר העירייה או ב-*3013" to true)
        }
    }
    val heroActionable = (explanation?.actionable ?: false) || localNotes.any { it.second }
    // Whether a parking app is needed here now (own zone or free hours: no).
    val pangoNeeded = pLat == null || repo.rules.evaluate(pZone, LocalDateTime.now(), 120, 0, onBoundary).appRequired
    val otherLots = if (pLat == null || pLon == null) emptyList() else
        repo.otherLots.map { it.copy(distance = Geo.distance(pLat, pLon, it.lat, it.lon)) }.filter { it.distance < 700 }.sortedBy { it.distance }.take(5)
    val now = LocalDateTime.now()
    val garages = if (pLat == null || pLon == null) emptyList() else
        state.garages.map { it.copy(distance = Geo.distance(pLat, pLon, it.lat, it.lon)) }.sortedBy { it.distance }.take(8)
    // "חניון אסותא" (close-to-home layer) and "אסותא" (garages layer) are one lot.
    val nightByName = remember { repo.nightLots.associateBy { it.name.replace("חניון", "").trim() } }
    val autoReady = carName != null && hasBackground

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(cardColor).navigationBarsPadding()) {
                HorizontalDivider(color = cardBorder)
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    // Full-strength only when the spot needs a parking app now; otherwise a quiet outline.
                    val fg = if (pangoNeeded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    Row(
                        Modifier.fillMaxWidth().height(if (pangoNeeded) 52.dp else 46.dp).clip(RoundedCornerShape(16.dp))
                            .then(
                                if (pangoNeeded) Modifier.background(MaterialTheme.colorScheme.primary)
                                else Modifier.border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            )
                            .clickable { askPango = true; Launch.pango(ctx) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.LocalParking, null, Modifier.size(20.dp), tint = fg)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (pangoNeeded) "הפעל חניה בפנגו" else "פנגו · לא צריך כאן עכשיו",
                            color = fg,
                            fontWeight = if (pangoNeeded) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = if (pangoNeeded) 16.sp else 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().testTag("main-list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = inner.calculateBottomPadding() + 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE · HH:mm", Locale("he"))),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "חניה בת״א",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 30.sp,
                        )
                    }
                    CircleIcon(
                        icon = when (themeMode) { "dark" -> Icons.Outlined.DarkMode; "light" -> Icons.Outlined.LightMode; else -> Icons.Outlined.BrightnessAuto },
                        description = when (themeMode) { "dark" -> "מצב כהה"; "light" -> "מצב בהיר"; else -> "לפי המערכת" },
                        bg = cardColor,
                        fg = MaterialTheme.colorScheme.onSurface,
                        border = cardBorder,
                    ) { onThemeToggle() }
                    Spacer(Modifier.width(8.dp))
                    CircleIcon(Icons.Outlined.Map, "מפה", cardColor, MaterialTheme.colorScheme.onSurface, border = cardBorder) { showMap = true }
                    Spacer(Modifier.width(8.dp))
                    CircleIcon(Icons.Outlined.History, "היסטוריה", cardColor, MaterialTheme.colorScheme.onSurface, border = cardBorder) { events = history.all(); showHistory = true }
                }
            }

            item {
                // Everything on the screen is for where you are now; this takes a fresh GPS fix.
                Pill(
                    label = if (state.loading) "מאתר מיקום…" else "רענן מיקום" + (locatedAt?.let { " · עודכן ${it.format(DateTimeFormatter.ofPattern("HH:mm"))}" } ?: ""),
                    icon = Icons.Outlined.MyLocation,
                    loading = state.loading,
                    bg = cardColor,
                    border = cardBorder,
                ) { if (!state.loading) refresh() }
            }

            item {
                val ex = explanation
                val t = tone(ex?.freeNow, dark)
                val locationLine = listOfNotNull(spotStreet ?: place?.label, summary?.zone?.let { "אזור $it" }).joinToString(" · ").ifBlank { null }
                val heroOpen = heroActionable || heroExpanded
                val heroShape = RoundedCornerShape(24.dp)
                Column(
                    Modifier.fillMaxWidth().clip(heroShape).background(t.container)
                        .border(1.dp, t.strong.copy(alpha = if (dark) 0.28f else 0.18f), heroShape)
                        .clickable(enabled = !heroActionable) { heroExpanded = !heroExpanded }
                        .animateContentSize().padding(if (heroOpen) 18.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier.size(if (heroOpen) 62.dp else 46.dp)
                                .clip(RoundedCornerShape(if (heroOpen) 16.dp else 13.dp))
                                .background(t.strong),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (heroOpen) Text("אזור", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = t.onStrong.copy(alpha = 0.9f))
                            Text(
                                summary?.zone?.toString() ?: "–",
                                fontSize = if (heroOpen) 27.sp else 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.onStrong,
                                lineHeight = 29.sp,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                when { state.loading && ex == null -> "מאתר מיקום…"; ex == null -> "אין מיקום"; else -> ex.headline },
                                fontSize = if (heroOpen) 20.sp else 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                listOfNotNull(locationLine, ex?.tag).joinToString(" · "),
                                fontSize = 13.sp,
                                color = t.text.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!heroActionable) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                if (heroExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                if (heroExpanded) "פחות" else "פרטים",
                                tint = t.text,
                            )
                        }
                    }
                    if (heroOpen && ex != null) {
                        HorizontalDivider(color = t.strong.copy(alpha = 0.16f))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ex.lines.forEach { line ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Box(
                                        Modifier.padding(top = 8.dp).size(5.dp).clip(CircleShape)
                                            .background(t.strong.copy(alpha = 0.75f))
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(line, fontSize = 14.sp, lineHeight = 20.sp, color = t.text)
                                }
                            }
                        }
                        ex.nowLine?.takeIf { it.isNotBlank() }?.let { nowText ->
                            Text(
                                nowText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = t.text,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .background(t.strong.copy(alpha = if (dark) 0.16f else 0.12f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                        localNotes.forEach { (note, warn) ->
                            val noteBg = if (warn) Color(0xFFF59E0B).copy(alpha = if (dark) 0.22f else 0.18f) else t.strong.copy(alpha = 0.12f)
                            val noteTint = if (warn) (if (dark) Color(0xFFFBBF24) else Color(0xFFB45309)) else t.strong
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(noteBg).padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (warn) Icons.Outlined.WarningAmber else Icons.Outlined.CheckCircle,
                                    null,
                                    Modifier.size(16.dp),
                                    tint = noteTint,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    note,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = t.text,
                                    fontWeight = if (warn) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (overrideUntil != null || notices.isNotEmpty()) {
                item {
                    val amber = Color(0xFFF59E0B)
                    val shape = RoundedCornerShape(20.dp)
                    Column(
                        Modifier.fillMaxWidth().clip(shape).background(amber.copy(alpha = if (dark) 0.16f else 0.12f))
                            .border(1.dp, amber.copy(alpha = 0.35f), shape).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        overrideUntil?.let { u ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "מצב 'חניה חינם בכחול-לבן' פעיל עד ${java.text.SimpleDateFormat("EEE HH:mm", Locale("he")).format(java.util.Date(u))}",
                                    Modifier.weight(1f),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                                TextButton(onClick = { FreeOverride.clear(ctx); overrideUntil = null }) { Text("כבה") }
                            }
                        }
                        notices.take(3).forEachIndexed { idx, n ->
                            if (idx > 0 || overrideUntil != null) HorizontalDivider(color = amber.copy(alpha = 0.25f))
                            val label = when (n.kind) { Notice.Kind.FREE_PARKING -> "חניה חינם?"; Notice.Kind.PRICE_CHANGE -> "שינוי מחיר"; Notice.Kind.EVENT -> "אירוע באזור" }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).clickable { Launch.web(ctx, n.link) }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("$label · ${n.source}", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(n.title, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                if (n.kind == Notice.Kind.FREE_PARKING && overrideUntil == null) TextButton(onClick = {
                                    val midnight = java.time.LocalDate.now().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                                    FreeOverride.set(ctx, midnight); overrideUntil = midnight
                                }) { Text("הפעל עד חצות") }
                            }
                        }
                    }
                }
            }

            if (pLat != null && pLon != null) {
                item {
                    val plan = remember(pLat, pLon, events.size, curbMarks.size) { Planner.searchRoute(repo, events, curbMarks, pLat, pLon) }
                    plan?.let { r ->
                        val shape = RoundedCornerShape(20.dp)
                        Row(
                            Modifier.fillMaxWidth().clip(shape).background(cardColor).border(1.dp, cardBorder, shape)
                                .clickable { Launch.web(ctx, r.url) }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Route, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("מסלול חיפוש חניה${place?.let { " ל${it.label}" } ?: ""}", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(r.streets.joinToString(" ← "), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(r.reason, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            pangoEnd?.let { end ->
                item {
                    val blue = MaterialTheme.colorScheme.primary
                    val shape = RoundedCornerShape(20.dp)
                    Column(
                        Modifier.fillMaxWidth().clip(shape).background(blue.copy(alpha = if (dark) 0.16f else 0.10f))
                            .border(1.dp, blue.copy(alpha = 0.30f), shape).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(blue.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.LocalParking, null, Modifier.size(20.dp), tint = blue)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("חניה בפנגו פעילה עד ${java.text.SimpleDateFormat("HH:mm", Locale("he")).format(java.util.Date(end))}", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text("תזכורת 10 דקות לפני הסוף", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { askPango = true; Launch.pango(ctx) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = blue,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ) {
                                Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                    Text("הארך", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                }
                            }
                            Surface(
                                onClick = { PangoSession.stop(ctx); pangoEnd = null },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = cardColor.copy(alpha = 0.85f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(1.dp, cardBorder),
                            ) {
                                Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                    Text("סיימתי", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }

            item {
                val cardShape = RoundedCornerShape(24.dp)
                Column(
                    Modifier.fillMaxWidth().clip(cardShape).background(cardColor).border(1.dp, cardBorder, cardShape).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val s = spot
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.DirectionsCar, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("הרכב שלי", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            val sub = when {
                                s == null -> "לא שמור מקום חניה"
                                state.myLat != null -> "${s.timeText()} · ${distanceText(Geo.distance(state.myLat!!, state.myLon!!, s.lat, s.lon))}"
                                else -> s.timeText()
                            }
                            if (s != null) {
                                // The saved parking's own lot and address win; otherwise the address found for the spot.
                                val last = events.firstOrNull()?.takeIf { it.time == s.time || (it.lat == s.lat && it.lon == s.lon) }
                                val street = last?.street ?: repo.streetNear(s.lat, s.lon)
                                var address by remember(s.lat, s.lon) { mutableStateOf(Address.cached(ctx, s.lat, s.lon)) }
                                LaunchedEffect(s.lat, s.lon) { if (last?.address == null) Address.of(ctx, s.lat, s.lon, street)?.let { address = it } }
                                val addr = last?.address ?: address
                                val line = when {
                                    last?.lot != null -> listOfNotNull(lotLabel(last.lot), addr).joinToString(" · ")
                                    addr != null -> "ליד $addr"
                                    else -> street
                                }
                                line?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                            Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (s != null) {
                            Spacer(Modifier.width(8.dp))
                            CircleIcon(
                                icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
                                description = "ניווט רגלי לרכב",
                                bg = MaterialTheme.colorScheme.primary,
                                fg = MaterialTheme.colorScheme.onPrimary,
                                size = 50,
                            ) { Launch.navigate(ctx, s.lat, s.lon, walking = true) }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoftButton(
                                label = "חניתי כאן",
                                icon = Icons.Outlined.PinDrop,
                                modifier = Modifier.weight(1f),
                                dark = dark,
                                accentBg = MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.22f else 0.12f),
                                accentFg = MaterialTheme.colorScheme.primary,
                            ) {
                                if (state.myLat != null) {
                                    val e = Parking.record(ctx, state.myLat!!, state.myLon!!, "manual")
                                    spot = store.load(); events = history.all(); classifying = e
                                }
                            }
                            if (s != null) SoftButton("שתף", Icons.Outlined.Share, Modifier.weight(1f), dark) {
                                val last = events.firstOrNull()?.takeIf { it.time == s.time || (it.lat == s.lat && it.lon == s.lon) }
                                ctx.startActivity(shareCarIntent(s, last?.placeText() ?: Address.cached(ctx, s.lat, s.lon) ?: repo.streetNear(s.lat, s.lon)))
                            }
                            if (s != null) SoftButton(
                                label = "מחק",
                                icon = Icons.Outlined.Delete,
                                modifier = Modifier.weight(1f),
                                dark = dark,
                                accentFg = if (dark) Color(0xFFF87171) else Color(0xFFDC2626),
                            ) { store.clear(); spot = null }
                        }
                        // Forgot to save when leaving the car, or the saved spot is off.
                        SoftButton(if (s != null) "תקן על המפה" else "סמן על המפה איפה חניתי", Icons.Outlined.Map, Modifier.fillMaxWidth(), dark) {
                            pickCarOnMap = true; showMap = true
                        }
                        // A spot that must be left by a set time: a close-to-home lot sets it by itself, anything else by hand.
                        if (s != null) {
                            var moveAt by remember(s.time, events.firstOrNull()?.type) { mutableStateOf(Reminders.moveDeadline(ctx)) }
                            // A dialog needs the activity's window; ctx is the application context (crashed in 0.6.2).
                            val activity = LocalContext.current
                            val pick = {
                                val start = moveAt ?: LocalDateTime.now().plusHours(2)
                                android.app.TimePickerDialog(activity, { _, h, m ->
                                    var t = LocalDateTime.now().withHour(h).withMinute(m).withSecond(0).withNano(0)
                                    if (!t.isAfter(LocalDateTime.now())) t = t.plusDays(1)
                                    Reminders.moveBy(ctx, t)
                                    moveAt = Reminders.moveDeadline(ctx)
                                }, start.hour, start.minute, true).show()
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val label = moveAt?.let { t ->
                                    val day = when (t.toLocalDate()) {
                                        java.time.LocalDate.now() -> ""
                                        java.time.LocalDate.now().plusDays(1) -> "מחר "
                                        else -> "${t.dayOfMonth}.${t.monthValue} "
                                    }
                                    "להוציא עד $day${Reminders.hhmm(t)}"
                                } ?: "תזכיר לי להוציא את הרכב"
                                val activeAlarmBg = if (moveAt != null) Color(0xFFF59E0B).copy(alpha = if (dark) 0.22f else 0.16f) else null
                                val activeAlarmFg = if (moveAt != null) (if (dark) Color(0xFFFBBF24) else Color(0xFFB45309)) else null
                                SoftButton(label, Icons.Outlined.Alarm, Modifier.weight(1f), dark, accentBg = activeAlarmBg, accentFg = activeAlarmFg) { pick() }
                                if (moveAt != null) SoftButton("בטל", Icons.Outlined.Close, Modifier, dark) { Reminders.cancelMove(ctx); moveAt = null }
                            }
                        }
                    }

                    HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { setupOpen = true }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(28.dp).clip(CircleShape)
                                .background((if (autoReady) Color(0xFF22C55E) else Color(0xFFF59E0B)).copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Bluetooth, null, Modifier.size(16.dp), tint = if (autoReady) Color(0xFF22C55E) else Color(0xFFF59E0B))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (autoReady) "שמירה אוטומטית · $carName" else "הפעל שמירה אוטומטית",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            events.firstOrNull()?.takeIf { it.type == null }?.let { last ->
                item {
                    val amber = Color(0xFFF59E0B)
                    val shape = RoundedCornerShape(18.dp)
                    Row(
                        Modifier.fillMaxWidth().clip(shape).background(amber.copy(alpha = if (dark) 0.18f else 0.13f))
                            .border(1.dp, amber.copy(alpha = 0.35f), shape)
                            .clickable { classifying = last }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(amber.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.PinDrop, null, Modifier.size(18.dp), tint = if (dark) Color(0xFFFBBF24) else Color(0xFFB45309))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("סמן איזו חניה הייתה האחרונה", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
                    }
                }
            }

            item {
                SectionHeader("חניונים קרובים", if (state.live) "תפוסה חיה" else "נתונים שמורים", if (state.live) Color(0xFF22C55E) else null, dark)
            }
            item {
                val shape = RoundedCornerShape(24.dp)
                Column(Modifier.fillMaxWidth().clip(shape).background(cardColor).border(1.dp, cardBorder, shape)) {
                    if (garages.isEmpty()) Text(
                        if (state.loading) "טוען…" else "אין חניונים להצגה",
                        Modifier.padding(18.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                    garages.forEachIndexed { i, g ->
                        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = cardBorder.copy(alpha = 0.6f))
                        val night = nightByName[g.name.replace("חניון", "").trim()]
                        val letterLot = repo.rules.permit.assignedLot(g.name) // from the permit letter
                        val mine = letterLot != null || (night != null && g.name.trim() in assigned)
                        val lotName = letterLot ?: g.name
                        val hours = repo.rules.permit.hoursOf(lotName)
                        val exception = closeToHomeException(lotName)
                        val watching = remember(watchTick, g.name) { GarageWatch.isWatched(ctx, g.name) }
                        val freeNowAssigned = mine && !(hours == "default" && exception != null) && repo.rules.closeToHomeFree(now, hours)
                        GarageRow(
                            g = g,
                            night = night,
                            open = expanded == g.name,
                            assignedNote = when {
                                !mine -> null
                                hours == "default" && exception != null -> "משויך לך · שעות מיוחדות"
                                freeNowAssigned -> "משויך לך · חינם עכשיו"
                                else -> "משויך לך · חינם מ-${repo.rules.closeToHomeFreeFrom(now, hours)}"
                            },
                            assignedFreeNow = freeNowAssigned,
                            discount = repo.rules.permit.discountFor(g.name),
                            exception = exception,
                            watching = watching,
                            dark = dark,
                            onToggleWatch = { GarageWatch.toggle(ctx, g.name, g.status); watchTick++ },
                            onToggleAssigned = if (night == null || letterLot != null) null else ({
                                assigned = if (mine) assigned - g.name.trim() else assigned + g.name.trim()
                                assignedPrefs.edit().putStringSet("lots", assigned).apply()
                                scope.launch { Sync.push(ctx) }
                            }),
                            isAssigned = mine,
                            onToggle = { expanded = if (expanded == g.name) null else g.name },
                        ) { Launch.navigate(ctx, g.lat, g.lon) }
                    }
                }
            }

            if (otherLots.isNotEmpty()) {
                item { SectionHeader("חניונים נוספים", "עירייה ו-OpenStreetMap", null, dark) }
                item {
                    val shape = RoundedCornerShape(24.dp)
                    Column(Modifier.fillMaxWidth().clip(shape).background(cardColor).border(1.dp, cardBorder, shape)) {
                        otherLots.forEachIndexed { i, l ->
                            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = cardBorder.copy(alpha = 0.6f))
                            Row(
                                Modifier.fillMaxWidth().clickable { Launch.navigate(ctx, l.lat, l.lon) }.padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(l.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(l.kind, l.spots?.let { "$it מקומות" }, when (l.free) { true -> "חינם"; false -> "בתשלום"; null -> null }).joinToString(" · "),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(distanceText(l.distance), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            crashReport?.let { report ->
                item {
                    val shape = RoundedCornerShape(20.dp)
                    Column(
                        Modifier.fillMaxWidth().clip(shape).background(cardColor).border(1.dp, cardBorder, shape).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("האפליקציה נתקלה בשגיאה", fontWeight = FontWeight.SemiBold)
                        Text("הפרטים נשמרו רק בטלפון. שליחה שלהם עוזרת לתקן.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row {
                            TextButton(onClick = {
                                ctx.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).setType("text/plain")
                                            .putExtra(Intent.EXTRA_SUBJECT, "parking-tlv: דוח שגיאה")
                                            .putExtra(Intent.EXTRA_TEXT, report),
                                        "שלח דוח שגיאה",
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }) { Text("שלח דוח") }
                            TextButton(onClick = { CrashLog.clear(ctx); crashReport = null }) { Text("נקה") }
                        }
                    }
                }
            }

            item {
                val shape = RoundedCornerShape(20.dp)
                Row(
                    Modifier.fillMaxWidth().clip(shape).background(cardColor).border(1.dp, cardBorder, shape).clickable {
                        scope.launch {
                            val base = Sync.baseUrl(ctx)
                            val token = Sync.token(ctx)
                            if (base == null || token == null) copied = "השרת עוד לא מחובר"
                            else { clipboard.setText(AnnotatedString(Sync.agentPrompt(base, token))); copied = "הפרומפט הועתק" }
                        }
                    }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.SmartToy, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("העתק פרומפט לאייג'נט", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            copied ?: "חיבור ל-MCP: חניה ליד יעד, הרכב שלי, היסטוריה",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Tag(text: String, bg: Color, fg: Color) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun SectionHeader(title: String, note: String, dot: Color?, dark: Boolean) {
    val noteColor = if (dot != null) (if (dark) Color(0xFF4ADE80) else Color(0xFF15803D)) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Row(
            Modifier.clip(CircleShape)
                .background((dot ?: MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.12f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dot != null) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(6.dp))
            }
            Text(note, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = noteColor)
        }
    }
}

@Composable
private fun Pill(label: String, icon: ImageVector, loading: Boolean, bg: Color, border: Color, onClick: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(bg).border(1.dp, border, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
        } else {
            Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(7.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CircleIcon(icon: ImageVector, description: String, bg: Color, fg: Color, size: Int = 42, border: Color? = null, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, Modifier.size(21.dp), tint = fg)
    }
}

@Composable
private fun SoftButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    dark: Boolean,
    accentBg: Color? = null,
    accentFg: Color? = null,
    onClick: () -> Unit,
) {
    val bg = accentBg ?: if (dark) Color(0xFF232834) else Color(0xFFF1F3F6)
    val fg = accentFg ?: MaterialTheme.colorScheme.onSurface
    Row(
        modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).background(bg)
            .clickable(onClick = onClick).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = fg)
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GarageRow(
    g: Garage,
    night: NightLot?,
    open: Boolean,
    assignedNote: String?,
    assignedFreeNow: Boolean,
    discount: Int,
    exception: String?,
    watching: Boolean,
    dark: Boolean,
    onToggleWatch: () -> Unit,
    onToggleAssigned: (() -> Unit)?,
    isAssigned: Boolean,
    onToggle: () -> Unit,
    onNavigate: () -> Unit,
) {
    val dotColor = occupancyColor(g.status)
    val blueFg = MaterialTheme.colorScheme.primary
    val blueBg = blueFg.copy(alpha = if (dark) 0.18f else 0.12f)
    val greenFg = if (dark) Color(0xFF4ADE80) else Color(0xFF15803D)
    val greenBg = Color(0xFF22C55E).copy(alpha = if (dark) 0.20f else 0.14f)
    val amberFg = if (dark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val amberBg = Color(0xFFF59E0B).copy(alpha = if (dark) 0.20f else 0.14f)
    val neutralBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (dark) 0.8f else 0.7f)
    val neutralFg = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxWidth().animateContentSize().clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(20.dp).clip(CircleShape).background(dotColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(dotColor))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(g.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(statusLabel(g.status), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (assignedNote != null) {
                        Tag(assignedNote, if (assignedFreeNow) greenBg else blueBg, if (assignedFreeNow) greenFg else blueFg)
                    } else if (night != null) {
                        Tag("קרוב לבית", blueBg, blueFg)
                    }
                    if (watching) Tag("מעקב פעיל", amberBg, amberFg)
                    // per the permit letter: 50% in listed garages, 75% in the rest
                    Tag("$discount% הנחת תושב", neutralBg, neutralFg)
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(distanceText(g.distance), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(
                    if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    null,
                    Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (open) {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val hasInfo = g.dayTariff.isNotBlank() || g.nightTariff.isNotBlank() || night != null || assignedNote != null || g.notes.isNotBlank()
                if (hasInfo) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (dark) 0.55f else 0.50f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (g.dayTariff.isNotBlank()) Text(g.dayTariff, fontSize = 13.sp, lineHeight = 18.sp)
                        if (g.nightTariff.isNotBlank()) Text("לילה: ${g.nightTariff}", fontSize = 13.sp, lineHeight = 18.sp)
                        if (night != null || assignedNote != null) Text(
                            exception?.let { "חניון 'קרוב לבית' עם שעות מיוחדות: $it" }
                                ?: "חניון 'קרוב לבית': חינם לבעלי תו משויך בא׳–ה׳ 19:00–08:00, ובשישי וערבי חג מ-15:00 עד ראשון 08:00 / צאת החג",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                        if (g.notes.isNotBlank()) Text(g.notes, fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    onClick = onNavigate,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Navigation, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("נווט לחניון", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
                Column {
                    TextButton(onClick = onToggleWatch, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                        Icon(if (watching) Icons.Outlined.NotificationsOff else Icons.Outlined.NotificationsActive, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (watching) "הפסק מעקב" else "התראה כשמתפנה / מתמלא (3 שעות)", fontSize = 13.sp)
                    }
                    if (onToggleAssigned != null) TextButton(onClick = onToggleAssigned, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                        Text(if (isAssigned) "הסר: החניון לא משויך אליי" else "החניון הזה משויך אליי (לפי דיגיתל / 3013*)", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupStep(n: Int, title: String, status: String, done: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(if (done) Color(0xFF22C55E) else MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Text(if (done) "✓" else "$n", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun CarPicker(ctx: Context, onPick: (String, String) -> Unit, onDismiss: () -> Unit) {
    val devices = remember {
        try {
            ctx.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices
                ?.map { it.address to (it.name ?: it.address) }?.sortedBy { it.second } ?: emptyList()
        } catch (_: SecurityException) { emptyList() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("איזה Bluetooth הוא הרכב?", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (devices.isEmpty()) Text("אין מכשירים מצומדים", color = MaterialTheme.colorScheme.onSurfaceVariant)
                devices.forEach { (addr, name) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable { onPick(addr, name) }.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Bluetooth, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(name, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    )
}

/** Close-to-home lots with their own hours (tel-aviv.gov.il ParkingArrangements). */
fun closeToHomeException(name: String): String? = when {
    "רוטשילד" in name || name.trim() == "התרבות" -> "א׳–ה׳ מ-22:00; בסופ״ש עד שבת 12:00, ומ-22:00 עד 07:00 למחרת"
    "רמז" in name -> "א׳–ה׳ מ-21:00; שישי מ-16:00 עד 08:00 למחרת; שבת מ-16:00 עד 07:00 למחרת"
    "מפעל הפיס" in name -> "עד 08:00 בבוקר"
    "מוזיאון" in name -> "22:00–08:00 כל יום, כולל שבת וחג, בהצגת תעודה מזהה"
    "שרתון 2" in name -> "19:00–06:30 כל יום, כולל שבת וחג"
    name.replace("חניון", "").trim() == "בזל" -> "א׳–ה׳ 21:00–08:00; ו׳ וערבי חג מ-15:00 עד ראשון 08:00 / אחרי החג"
    else -> null
}
