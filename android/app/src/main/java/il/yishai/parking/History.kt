package il.yishai.parking

import android.content.Context
import android.location.Geocoder
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

/** Parking types the user marks after parking, each shown as a picture of the sign/curb. */
enum class SpotType(val key: String, val label: String) {
    BLUE_WHITE("blue_white", "כחול-לבן"),
    PERMIT_ONLY("permit_only", "מועדפת / תו אזורי"),
    UNMARKED("unmarked", "אפור / ללא סימון"),
    RED_WHITE("red_white", "אדום-לבן"),
    LOADING("loading", "פריקה וטעינה"),
    GARAGE("garage", "חניון"),
    CLOSE_TO_HOME("close_to_home", "חניון קרוב לבית"),
    SHORT_TERM("short_term", "קצרת מועד"),
    PRIVATE("private", "חניה פרטית"),
    OTHER("other", "אחר");

    companion object {
        fun of(k: String?) = entries.firstOrNull { it.key == k }
        /** Curb colors shown first in the picker; the rest are off-street options. */
        val curbs = listOf(BLUE_WHITE, UNMARKED, PERMIT_ONLY, SHORT_TERM, RED_WHITE, LOADING)
        val offStreet = listOf(GARAGE, CLOSE_TO_HOME, PRIVATE, OTHER)
    }
}

/** How long the search took — the signal for "where is it worth looking". */
enum class SearchTime(val key: String, val label: String, val minutes: Int) {
    NONE("0", "מיד", 0),
    SHORT("5", "עד 5 ד׳", 3),
    MID("15", "5–15 ד׳", 10),
    LONG("30", "מעל 15 ד׳", 20);

    companion object { fun of(k: String?) = entries.firstOrNull { it.key == k } }
}

data class ParkingEvent(
    val id: String,
    val lat: Double,
    val lon: Double,
    val time: Long,
    val source: String,
    val zone: Int?,
    val street: String?,
    val type: String?,
    val search: String?,
    val synced: Boolean = false,
    /** Street address of the spot ("נורדאו 86"): from the city's address layer, the lot's address, or typed by the owner. */
    val address: String? = null,
    /** Name of the parking lot, when the car is in one (garage or close-to-home lot). */
    val lot: String? = null,
) {
    /** One line for where the car is: the lot, then the address (or the street when there is no address yet). */
    fun placeText(): String? = listOfNotNull(lot?.let { lotLabel(it) }, address ?: street).joinToString(" · ").ifBlank { null }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("lat", lat); put("lon", lon); put("time", time); put("source", source)
        put("zone", zone ?: JSONObject.NULL); put("street", street ?: JSONObject.NULL)
        put("type", type ?: JSONObject.NULL); put("search", search ?: JSONObject.NULL); put("synced", synced)
        put("address", address ?: JSONObject.NULL); put("lot", lot ?: JSONObject.NULL)
    }

    companion object {
        private fun JSONObject.optStr(k: String) = if (!has(k) || isNull(k)) null else optString(k).ifBlank { null }
        fun fromJson(o: JSONObject) = ParkingEvent(
            o.getString("id"), o.getDouble("lat"), o.getDouble("lon"), o.getLong("time"), o.optString("source"),
            if (o.isNull("zone")) null else o.getInt("zone"), o.optStr("street"), o.optStr("type"), o.optStr("search"),
            o.optBoolean("synced", false), o.optStr("address"), o.optStr("lot"),
        )
    }
}

/** Local history in a JSON file (hundreds to a few thousand rows). A bad row is skipped, never the whole file. */
class HistoryStore(ctx: Context) {
    private val file = JsonListFile(File(ctx.applicationContext.filesDir, "history.json"))

    fun all(): List<ParkingEvent> = synchronized(LOCK) {
        (file.read() ?: JSONArray()).mapSafe { ParkingEvent.fromJson(it) }.sortedByDescending { it.time }
    }

    private fun write(list: List<ParkingEvent>) = synchronized(LOCK) { file.write(JSONArray().apply { list.forEach { put(it.toJson()) } }) }

    fun add(e: ParkingEvent) = synchronized(LOCK) { write(all() + e) }
    fun get(id: String) = all().firstOrNull { it.id == id }
    fun update(id: String, f: (ParkingEvent) -> ParkingEvent) = synchronized(LOCK) { write(all().map { if (it.id == id) f(it) else it }) }
    fun delete(id: String) = synchronized(LOCK) { write(all().filterNot { it.id == id }) }

    // One lock for every instance: receivers, workers and the UI each create their own store.
    private companion object { val LOCK = Any() }
}

object Parking {
    /** Single entry point for every save (manual, Bluetooth, Android Auto). */
    fun record(ctx: Context, lat: Double, lon: Double, source: String): ParkingEvent {
        val app = ctx.applicationContext
        LastSpotStore(app).save(lat, lon, source)
        val repo = ParkingRepository.get(app)
        val zone = repo.zoneAt(lat, lon)
        val history = HistoryStore(app)
        val used = freeMinutesUsedToday(repo.rules, history.all())
        val e = ParkingEvent(UUID.randomUUID().toString(), lat, lon, System.currentTimeMillis(), source, zone, repo.streetNear(lat, lon), null, null)
        history.add(e)
        Reminders.schedule(app, repo.rules, zone, repo.onPermitBoundary(lat, lon), used)
        if (source != "manual") Notifications.askType(app, e.id, e.street)
        AppScope.io.launch {
            if (e.street == null) streetAt(app, lat, lon)?.let { s -> history.update(e.id) { it.copy(street = s) } }
            fillAddress(app, e.id)
            try { ParkingWidget().updateAll(app) } catch (x: Exception) { CrashLog.error("widget update", x) }
            Sync.push(app)
        }
        return e
    }

    /**
     * The owner corrects where the car is (picked on the map). A parking from the last 12 hours is moved,
     * keeping its time and type, and its reminders are set again for the new spot; otherwise it is a new parking.
     */
    fun relocate(ctx: Context, lat: Double, lon: Double): ParkingEvent {
        val app = ctx.applicationContext
        val history = HistoryStore(app)
        val last = history.all().firstOrNull()
        if (last == null || System.currentTimeMillis() - last.time > 12 * 3600_000L) return record(app, lat, lon, "map")
        val repo = ParkingRepository.get(app)
        val zone = repo.zoneAt(lat, lon)
        // The address belongs to the old point; a lot stays only if it is near the corrected spot.
        val keepLot = last.lot?.takeIf { name -> Lots.near(repo, lat, lon, radius = 300.0).any { Lots.sameName(it.name, name) } }
        history.update(last.id) { it.copy(lat = lat, lon = lon, zone = zone, street = repo.streetNear(lat, lon), address = null, lot = keepLot, synced = false) }
        LastSpotStore(app).save(lat, lon, last.source, last.time)
        val type = SpotType.of(last.type)
        if (type == SpotType.CLOSE_TO_HOME) closeToHomeDeadline(app, lat, lon, keepLot)
        if (type != SpotType.GARAGE && type != SpotType.CLOSE_TO_HOME && type != SpotType.PRIVATE) {
            val others = history.all().filter { it.id != last.id }
            Reminders.schedule(app, repo.rules, zone, repo.onPermitBoundary(lat, lon), freeMinutesUsedToday(repo.rules, others))
        }
        AppScope.io.launch {
            fillAddress(app, last.id)
            try { ParkingWidget().updateAll(app) } catch (x: Exception) { CrashLog.error("widget update", x) }
            Sync.push(app)
        }
        return history.get(last.id)!!
    }

    /**
     * Saves the parking type (from the app or the notification), adds the curb to the map, sets type-specific reminders.
     * In a lot, [lot] is the one the owner picked; from the notification (null) the nearest known lot is used.
     * [lotChosen] means [lot] came from the sheet (null = not on the list). [address] is the owner's text from the sheet; null keeps the one found (or the lot's address).
     */
    fun classify(ctx: Context, id: String, type: SpotType?, search: SearchTime?, lot: ParkingLot? = null, address: String? = null, lotChosen: Boolean = false) {
        val app = ctx.applicationContext
        val history = HistoryStore(app)
        val ev = history.get(id) ?: return
        val inLot = type == SpotType.GARAGE || type == SpotType.CLOSE_TO_HOME
        val pickedLot = when {
            !inLot -> null
            lotChosen -> lot // the owner's choice in the sheet, "not on the list" included
            else -> lot ?: Lots.near(ParkingRepository.get(app), ev.lat, ev.lon, closeToHome = type == SpotType.CLOSE_TO_HOME, radius = 120.0).firstOrNull()
        }
        val lotName = if (!inLot) null else if (lotChosen) lot?.name else pickedLot?.name ?: ev.lot
        val newAddress = address?.trim()?.ifBlank { null } ?: pickedLot?.address?.ifBlank { null } ?: ev.address
        history.update(id) { it.copy(type = type?.key, search = search?.key ?: it.search, lot = lotName, address = newAddress, synced = false) }
        CurbType.fromSpot(type)?.let { c -> CurbStore(app).add(ev.lat, ev.lon, c, ev.street ?: ParkingRepository.get(app).streetNear(ev.lat, ev.lon), "parking") }
        if (type == SpotType.SHORT_TERM) Reminders.shortTerm(app, ev.time)
        if (type == SpotType.GARAGE || type == SpotType.CLOSE_TO_HOME || type == SpotType.PRIVATE) Reminders.cancelAll(app)
        if (type == SpotType.CLOSE_TO_HOME) closeToHomeDeadline(app, ev.lat, ev.lon, lotName)
        AppScope.io.launch {
            try { ParkingWidget().updateAll(app) } catch (x: Exception) { CrashLog.error("widget update", x) }
            Sync.push(app)
        }
    }

    /** In a close-to-home lot the car must be out when the free hours end; the lot's own hours come from the permit letter. */
    fun closeToHomeDeadline(ctx: Context, lat: Double, lon: Double, lotName: String? = null) {
        val repo = ParkingRepository.get(ctx)
        val lot = lotName?.let { n -> repo.nightLots.firstOrNull { Lots.sameName(it.name, n) } }
            ?: repo.nightLots.minByOrNull { Geo.distance(lat, lon, it.lat, it.lon) }
                ?.takeIf { Geo.distance(lat, lon, it.lat, it.lon) <= 250 }
        val hours = lot?.let { repo.rules.permit.hoursOf(it.name) } ?: "default"
        val deadline = repo.rules.closeToHomeUntil(java.time.LocalDateTime.now(), hours) ?: return
        Reminders.moveBy(ctx, deadline, lot?.name?.replace("חניון", "")?.trim()?.let { "חניון $it" })
    }

    /**
     * Estimate of today's free street minutes already used outside the permit zone:
     * paid-window minutes from each of today's parkings until the next one (capped at the daily allowance).
     */
    private fun freeMinutesUsedToday(rules: Rules, events: List<ParkingEvent>): Int {
        val zoneId = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.now()
        val sorted = events.sortedBy { it.time }
        var used = 0
        sorted.forEachIndexed { i, e ->
            val start = java.time.Instant.ofEpochMilli(e.time).atZone(zoneId).toLocalDateTime()
            if (start.toLocalDate() != today || e.zone == null || e.zone == rules.permitZone) return@forEachIndexed
            if (e.type in setOf(SpotType.GARAGE.key, SpotType.CLOSE_TO_HOME.key, SpotType.PRIVATE.key)) return@forEachIndexed
            val g = rules.groupFor(e.zone) ?: return@forEachIndexed
            val endMillis = sorted.getOrNull(i + 1)?.time ?: System.currentTimeMillis()
            var t = start
            val end = java.time.Instant.ofEpochMilli(endMillis).atZone(zoneId).toLocalDateTime()
            while (t.isBefore(end) && used < rules.outsideFreeMinutes) { if (rules.isPaid(g, t)) used++; t = t.plusMinutes(1) }
        }
        return used.coerceAtMost(rules.outsideFreeMinutes)
    }

    /** Looks up the spot's street address once (city address layer) unless the owner already has one. */
    private suspend fun fillAddress(ctx: Context, id: String) {
        val history = HistoryStore(ctx)
        val e = history.get(id) ?: return
        if (e.address != null) return
        val found = Address.of(ctx, e.lat, e.lon, e.street) ?: return
        // The owner may have typed an address while the lookup ran: never overwrite it.
        history.update(id) { if (it.address != null || it.lat != e.lat || it.lon != e.lon) it else it.copy(address = found, synced = false) }
    }

    @Suppress("DEPRECATION")
    private fun streetAt(ctx: Context, lat: Double, lon: Double): String? = try {
        Geocoder(ctx, Locale("he")).getFromLocation(lat, lon, 1)?.firstOrNull()?.thoroughfare
    } catch (_: Exception) { null }
}
