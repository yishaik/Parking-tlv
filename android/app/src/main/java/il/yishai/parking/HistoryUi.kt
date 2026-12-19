package il.yishai.parking

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val SignBlue = Color(0xFF1E5AA8)
private val Asphalt = Color(0xFF3A3D44)
private val CurbGray = Color(0xFFB8BBC2)

/** Hand-drawn picture of what the spot looks like: curb colors or the parking sign. */
@Composable
fun SignImage(type: SpotType, size: Dp = 64.dp) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        fun label(text: String, color: Color, sizeSp: Float, center: Offset) {
            val layout = measurer.measure(text, TextStyle(color = color, fontSize = sizeSp.sp, fontWeight = FontWeight.Bold))
            drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
        }
        fun pSign(top: Float, height: Float) {
            drawRoundRect(SignBlue, Offset(w * 0.15f, top), Size(w * 0.7f, height), CornerRadius(w * 0.08f))
            drawRoundRect(Color.White, Offset(w * 0.19f, top + w * 0.04f), Size(w * 0.62f, height - w * 0.08f), CornerRadius(w * 0.06f), style = Stroke(w * 0.02f))
            label("P", Color.White, size.value * 0.42f, Offset(w / 2, top + height / 2))
        }
        fun plate(text: String) {
            drawRoundRect(Color.White, Offset(w * 0.1f, h * 0.68f), Size(w * 0.8f, h * 0.28f), CornerRadius(w * 0.05f))
            drawRoundRect(Color(0xFF222222), Offset(w * 0.1f, h * 0.68f), Size(w * 0.8f, h * 0.28f), CornerRadius(w * 0.05f), style = Stroke(w * 0.015f))
            label(text, Color(0xFF111111), size.value * 0.14f, Offset(w / 2, h * 0.82f))
        }
        when (type) {
            SpotType.BLUE_WHITE, SpotType.UNMARKED, SpotType.RED_WHITE, SpotType.LOADING, SpotType.PERMIT_ONLY -> {
                drawRoundRect(Asphalt, Offset.Zero, Size(w, h), CornerRadius(w * 0.12f))
                val curbTop = h * 0.62f
                val stripes = 5
                for (i in 0 until stripes) {
                    val c = when (type) {
                        SpotType.UNMARKED, SpotType.LOADING -> CurbGray
                        SpotType.RED_WHITE -> if (i % 2 == 0) Color(0xFFD32F2F) else Color.White
                        else -> if (i % 2 == 0) SignBlue else Color.White
                    }
                    drawRect(c, Offset(w * i / stripes, curbTop), Size(w / stripes + 1, h * 0.2f))
                }
                drawRect(Color(0xFFD9D4C7), Offset(0f, curbTop + h * 0.2f), Size(w, h * 0.18f))
                if (type == SpotType.PERMIT_ONLY || type == SpotType.LOADING) {
                    val bg = if (type == SpotType.LOADING) Color(0xFFF59E0B) else Color.White
                    drawRoundRect(bg, Offset(w * 0.14f, h * 0.12f), Size(w * 0.72f, h * 0.36f), CornerRadius(w * 0.05f))
                    label(if (type == SpotType.LOADING) "פריקה" else "תו אזורי", Color(0xFF111111), size.value * 0.15f, Offset(w / 2, h * 0.30f))
                }
            }
            SpotType.GARAGE -> pSign(h * 0.08f, h * 0.84f)
            SpotType.CLOSE_TO_HOME -> { pSign(h * 0.02f, h * 0.62f); plate("לתושבים") }
            SpotType.SHORT_TERM -> { pSign(h * 0.02f, h * 0.62f); plate("60 דק׳") }
            SpotType.PRIVATE -> {
                drawRoundRect(Color.White, Offset(w * 0.1f, h * 0.15f), Size(w * 0.8f, h * 0.7f), CornerRadius(w * 0.06f))
                drawRoundRect(Color(0xFFD32F2F), Offset(w * 0.1f, h * 0.15f), Size(w * 0.8f, h * 0.7f), CornerRadius(w * 0.06f), style = Stroke(w * 0.05f))
                label("פרטי", Color(0xFFD32F2F), size.value * 0.22f, Offset(w / 2, h / 2))
            }
            SpotType.OTHER -> {
                drawCircle(Color(0xFF6B7280), w * 0.4f)
                label("?", Color.White, size.value * 0.4f, Offset(w / 2, h / 2))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpotTiles(types: List<SpotType>, selected: SpotType?, onPick: (SpotType) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    // Three uniform-height tiles per row whatever the screen width or font size; labels wrap inside the tile, never cut.
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 3) {
        types.forEach { t ->
            val sel = selected == t
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier.weight(1f).heightIn(min = 110.dp).clip(shape)
                    .border(if (sel) 2.dp else 1.dp, if (sel) accent else MaterialTheme.colorScheme.outlineVariant, shape)
                    .background(if (sel) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                    .clickable { onPick(t) }.padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                SignImage(t, 54.dp)
                Spacer(Modifier.height(7.dp))
                Text(
                    t.label,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 3,
                    textAlign = TextAlign.Center,
                )
            }
        }
        repeat((3 - types.size % 3) % 3) { Spacer(Modifier.weight(1f)) } // keep the last row's tiles the same width
    }
}

/** Result of the after-parking sheet. [lot] is null when the owner chose "not on the list" or the spot is not in a lot. */
data class Classification(val type: SpotType?, val search: SearchTime?, val lot: ParkingLot?, val address: String?)

private fun SpotType?.inLot() = this == SpotType.GARAGE || this == SpotType.CLOSE_TO_HOME

/**
 * Bottom sheet shown after parking: pick the sign picture and how long the search took.
 * In a lot it also asks which lot; the address is shown and can be corrected by hand.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClassifySheet(event: ParkingEvent, lotsFor: (SpotType) -> List<ParkingLot>, onSave: (Classification) -> Unit, onDismiss: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var type by remember { mutableStateOf(SpotType.of(event.type)) }
    var search by remember { mutableStateOf(SearchTime.of(event.search)) }
    val lots = remember(type) { type?.takeIf { it.inLot() }?.let(lotsFor).orEmpty() }
    // The saved lot, else the nearest one when it is close enough to be a fair guess (underground GPS drifts).
    var lot by remember(type) { mutableStateOf(lots.firstOrNull { l -> event.lot?.let { Lots.sameName(it, l.name) } == true } ?: lots.firstOrNull()?.takeIf { it.distance <= 150 }) }
    var address by remember { mutableStateOf(event.address.orEmpty()) }
    var addressEdited by remember { mutableStateOf(false) }
    var geo by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(event.id) { geo = Address.of(ctx, event.lat, event.lon, event.street) }
    // Until the owner types: a lot's own address, otherwise the saved address (when it was not a lot's) or the one found by location.
    LaunchedEffect(type, lot, geo) {
        if (addressEdited) return@LaunchedEffect
        val l = lot
        address = if (type.inLot() && l != null && l.address.isNotBlank()) l.address
        else event.address?.takeIf { event.lot == null } ?: geo ?: address
    }
    var photoNote by remember { mutableStateOf<String?>(null) }
    val camera = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp == null) return@rememberLauncherForActivityResult
        val guess = CurbPhoto.detect(bmp)
        if (guess != null) { type = guess; photoNote = "מהתמונה זה נראה כמו ${guess.label}. בדוק ואשר." }
        else photoNote = "לא הצלחתי לזהות מהתמונה. נסה לצלם מקרוב, כשהמדרכה ממלאת את חלקו התחתון של הפריים."
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("מה צבע המדרכה איפה שחנית?", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                event.street?.let { Text("ליד $it", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            OutlinedButton(
                onClick = { camera.launch(null) },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("צלם את המדרכה וזהה צבע", fontWeight = FontWeight.Medium)
            }
            photoNote?.let {
                Text(
                    it,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            SpotTiles(SpotType.curbs, type) { type = it }
            Text("או שחנית מחוץ לרחוב", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SpotTiles(SpotType.offStreet, type) { type = it }
            if (type.inLot()) {
                Text("באיזה חניון?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (lots.isEmpty()) Text("לא מצאתי חניון מוכר ליד המיקום. אפשר לכתוב את הכתובת למטה.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val lotRows = buildList<ParkingLot?> { addAll(lots); add(null) }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))) {
                    lotRows.forEachIndexed { idx, l ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        val sel = lot == l
                        Row(
                            Modifier.fillMaxWidth().background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { lot = l }.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    l?.let { lotLabel(it.name) } ?: "חניון אחר / לא ברשימה",
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (l != null) Text(
                                    listOf(l.address, l.kind, "${l.distance.toInt()} מ׳").filter { it.isNotBlank() }.joinToString(" · "),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (sel) {
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            Text("כמה זמן חיפשת?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchTime.entries.forEach { s ->
                    val selected = search == s
                    Text(
                        s.label,
                        Modifier.clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .clickable { search = s }.padding(horizontal = 16.dp, vertical = 10.dp),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 14.sp,
                    )
                }
            }
            Text("כתובת", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = address,
                onValueChange = { address = it; addressEdited = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                placeholder = { Text("למשל נורדאו 86") },
                supportingText = { Text(if (addressEdited) "הכתובת שכתבת תישמר" else "לפי המיקום. אפשר לתקן.") },
            )
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary)
                    .clickable { onSave(Classification(type, search, if (type.inLot()) lot else null, address.trim().ifBlank { null })) },
                contentAlignment = Alignment.Center,
            ) {
                Text("שמור", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

private fun bucket(time: Long): String {
    val h = Calendar.getInstance().apply { timeInMillis = time }.get(Calendar.HOUR_OF_DAY)
    return when (h) { in 6..11 -> "בוקר"; in 12..16 -> "צהריים"; in 17..20 -> "ערב"; else -> "לילה" }
}

/** History list with the statistics that answer "where is it worth looking". */
@Composable
fun HistoryScreen(cardColor: Color, onBack: () -> Unit, onEdit: (ParkingEvent) -> Unit, onDelete: (ParkingEvent) -> Unit, events: List<ParkingEvent>) {
    val fmt = remember { SimpleDateFormat("EEE d/M · HH:mm", Locale("he")) }
    val cardBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).clip(CircleShape).background(cardColor)
                        .border(1.dp, cardBorder, CircleShape).clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "חזרה")
                }
                Spacer(Modifier.width(12.dp))
                Text("היסטוריה וסטטיסטיקה", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (events.isEmpty()) {
            item {
                val shape = RoundedCornerShape(24.dp)
                Column(
                    Modifier.fillMaxWidth().clip(shape).background(cardColor).border(1.dp, cardBorder, shape).padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        "עוד אין חניות שמורות. אחרי כל חניה סמן את סוג החניה, והסטטיסטיקה תיבנה כאן.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
        } else {
            item { StatsCard(events, cardColor, cardBorder) }
            item { Text("כל החניות", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp, start = 4.dp)) }
            items(events, key = { it.id }) { e ->
                val shape = RoundedCornerShape(18.dp)
                Row(
                    Modifier.fillMaxWidth().clip(shape).background(cardColor).border(1.dp, cardBorder, shape)
                        .clickable { onEdit(e) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val t = SpotType.of(e.type)
                    if (t != null) SignImage(t, 44.dp) else Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF59E0B).copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("?", color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            listOfNotNull(e.placeText(), e.zone?.let { "אזור $it" }).joinToString(" · ").ifBlank { "מיקום שמור" },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val parts = listOfNotNull(fmt.format(Date(e.time)), t?.label ?: "לא סומן", SearchTime.of(e.search)?.let { "חיפוש: ${it.label}" })
                        Text(
                            parts.joinToString(" · "),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(Modifier.size(36.dp).clip(CircleShape).clickable { onDelete(e) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Delete, "מחק", Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsCard(events: List<ParkingEvent>, cardColor: Color, cardBorder: Color) {
    val typed = events.filter { it.type != null }
    val searched = events.filter { SearchTime.of(it.search) != null }
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(cardColor).border(1.dp, cardBorder, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("חניות", events.size.toString(), Modifier.weight(1f))
            Metric("חיפוש ממוצע", if (searched.isEmpty()) "–" else "${searched.map { SearchTime.of(it.search)!!.minutes }.average().toInt()} ד׳", Modifier.weight(1f))
            Metric("לא סומנו", (events.size - typed.size).toString(), Modifier.weight(1f))
        }
        if (typed.isNotEmpty()) {
            HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("לפי סוג", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                typed.groupBy { it.type }.entries.sortedByDescending { it.value.size }.forEach { (k, list) ->
                    val share = list.size.toFloat() / typed.size
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SignImage(SpotType.of(k) ?: SpotType.OTHER, 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            SpotType.of(k)?.label ?: k.orEmpty(),
                            Modifier.width(110.dp),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                            Box(Modifier.fillMaxWidth(share).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("${list.size}", Modifier.widthIn(min = 24.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
                    }
                }
            }
        }
        val byLot = events.mapNotNull { it.lot }.groupingBy { lotLabel(it) }.eachCount().entries.sortedByDescending { it.value }.take(5)
        if (byLot.isNotEmpty()) {
            HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("חניונים", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                byLot.forEach { (name, n) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(8.dp))
                        Text("$n חניות", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        val fastStreets = searched.filter { it.street != null }.groupBy { it.street!! }
            .mapValues { (_, l) -> l.size to l.map { SearchTime.of(it.search)!!.minutes }.average() }
            .entries.sortedWith(compareBy({ it.value.second }, { -it.value.first })).take(5)
        if (fastStreets.isNotEmpty()) {
            HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("איפה מצאת הכי מהר", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                fastStreets.forEach { (street, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(street, Modifier.weight(1f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(8.dp))
                        Text("${v.first} חניות · ~${v.second.toInt()} ד׳", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (searched.isNotEmpty()) {
            HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("לפי שעה ביום", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                listOf("בוקר", "צהריים", "ערב", "לילה").forEach { b ->
                    val l = searched.filter { bucket(it.time) == b }
                    if (l.isNotEmpty()) {
                        val topType = l.mapNotNull { SpotType.of(it.type) }.groupBy { it }.maxByOrNull { it.value.size }?.key?.label ?: "–"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(b, Modifier.weight(1f), fontSize = 13.sp)
                            Text("~${l.map { SearchTime.of(it.search)!!.minutes }.average().toInt()} ד׳ · בעיקר $topType", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
