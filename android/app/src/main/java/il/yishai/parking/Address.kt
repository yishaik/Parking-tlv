package il.yishai.parking

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Street address of a point (the parked car), from the city's address layer (527): the nearest house number,
 * preferring the street the point is on. Cached per spot; null when offline or nothing is near.
 */
object Address {
    private fun key(lat: Double, lon: Double) = "%.5f,%.5f".format(java.util.Locale.US, lat, lon)

    fun cached(ctx: Context, lat: Double, lon: Double): String? =
        ctx.getSharedPreferences("addresses", Context.MODE_PRIVATE).getString(key(lat, lon), null)

    suspend fun of(ctx: Context, lat: Double, lon: Double, street: String?): String? {
        cached(ctx, lat, lon)?.let { return it }
        val found = withContext(Dispatchers.IO) { runCatching { lookup(lat, lon, street) }.getOrNull() } ?: return null
        ctx.getSharedPreferences("addresses", Context.MODE_PRIVATE).edit().apply {
            if (ctx.getSharedPreferences("addresses", Context.MODE_PRIVATE).all.size > 200) clear()
        }.putString(key(lat, lon), found).apply()
        return found
    }

    private fun lookup(lat: Double, lon: Double, street: String?): String? {
        val q = listOf(
            "geometry" to "$lon,$lat", "geometryType" to "esriGeometryPoint", "inSR" to "4326",
            "spatialRel" to "esriSpatialRelIntersects", "distance" to "60", "units" to "esriSRUnit_Meter",
            "outFields" to "t_ktovet_melea,lat,lon", "returnGeometry" to "false", "f" to "json",
        ).joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        val conn = (URL("$GIS_BASE/527/query?$q").openConnection() as HttpURLConnection).apply { connectTimeout = 8000; readTimeout = 8000 }
        val body = try { conn.inputStream.bufferedReader().readText() } finally { conn.disconnect() }
        val features = JSONObject(body).optJSONArray("features") ?: return null
        val all = (0 until features.length()).mapNotNull { i ->
            val a = features.getJSONObject(i).getJSONObject("attributes")
            val name = a.optString("t_ktovet_melea").trim().replace(Regex("\\s+"), " ")
            if (name.isEmpty()) null else name to Geo.distance(lat, lon, a.optDouble("lat"), a.optDouble("lon"))
        }
        return pick(all, street)
    }

    /** The nearest address, on the car's own street when one is within reach (at a corner the nearest house can be on the cross street). */
    fun pick(candidates: List<Pair<String, Double>>, street: String?): String? {
        val onStreet = street?.trim()?.takeIf { it.length > 1 }?.let { s -> candidates.filter { it.first.startsWith(s) } }.orEmpty()
        return (onStreet.ifEmpty { candidates }).minByOrNull { it.second }?.first
    }
}
