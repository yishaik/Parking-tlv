package il.yishai.parking

/** A parking lot the car can be in: an Ahuzot HaHof garage, a close-to-home lot, or another public lot. */
data class ParkingLot(val name: String, val address: String, val lat: Double, val lon: Double, val kind: String, val distance: Double)

/** "אסותא" and "חניון אסותא" are one lot; shown with the word חניון once. */
fun lotLabel(name: String): String = name.trim().let { if (it.startsWith("חניון")) it else "חניון $it" }

object Lots {
    private fun key(name: String) = name.replace("חניון", "").replace(Regex("\\s+"), " ").trim()
    fun sameName(a: String, b: String) = key(a) == key(b)

    /**
     * Lots near a point, nearest first, one row per lot. Close-to-home parking lists only the close-to-home lots.
     * [garages] is the live list when the screen has it; otherwise the bundled snapshot is used.
     */
    fun near(
        repo: ParkingRepository, lat: Double, lon: Double, garages: List<Garage> = emptyList(),
        closeToHome: Boolean = false, radius: Double = 400.0, limit: Int = 8,
    ): List<ParkingLot> {
        val all = mutableListOf<ParkingLot>()
        repo.nightLots.forEach { all += ParkingLot(it.name, it.address, it.lat, it.lon, "קרוב לבית", Geo.distance(lat, lon, it.lat, it.lon)) }
        if (!closeToHome) {
            garages.ifEmpty { repo.garageSnapshot }.forEach { all += ParkingLot(it.name, it.address, it.lat, it.lon, "אחוזות החוף", Geo.distance(lat, lon, it.lat, it.lon)) }
            repo.otherLots.filter { it.kind != "מפרץ חניה" }.forEach { all += ParkingLot(it.name, it.address, it.lat, it.lon, it.kind, Geo.distance(lat, lon, it.lat, it.lon)) }
        }
        return dedupe(all.filter { it.distance <= radius }.sortedBy { it.distance }).take(limit)
    }

    /** Same lot from two layers (same name, or under 40 m apart with a generic name): keep the nearer row, with an address if either has one. */
    fun dedupe(sorted: List<ParkingLot>): List<ParkingLot> {
        val out = mutableListOf<ParkingLot>()
        for (l in sorted) {
            val i = out.indexOfFirst { sameName(it.name, l.name) || (Geo.distance(it.lat, it.lon, l.lat, l.lon) < 40 && key(l.name).isEmpty()) }
            if (i < 0) { if (key(l.name).isNotEmpty() || l.address.isNotBlank()) out += l }
            else if (out[i].address.isBlank() && l.address.isNotBlank()) out[i] = out[i].copy(address = l.address)
        }
        return out
    }
}
