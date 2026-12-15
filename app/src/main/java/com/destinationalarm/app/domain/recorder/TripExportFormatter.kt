package com.destinationalarm.app.domain.recorder

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure Kotlin CSV and GPX 1.1 export formatter for recorded field-test trips.
 * Self-contained output embeds destination metadata so Python analysis scripts
 * need only the single CSV file.
 */
object TripExportFormatter {
    private val isoFormatter = DateTimeFormatter.ISO_INSTANT.withZone(ZoneOffset.UTC)

    fun toCsv(
        trip: RecordedTrip,
        entries: List<RecordedTripEntry>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine(
            "timestamp_ms,iso_utc,entry_type,event_type,latitude,longitude,accuracy_m," +
                "speed_mps,distance_m,battery_pct,service_state,trigger_state," +
                "dest_name,dest_lat,dest_lng,dest_radius_m,note",
        )
        val escapedDestName = csvEscape(trip.destinationName)
        for (entry in entries.sortedBy { it.timestampMs }) {
            val iso = isoFormatter.format(Instant.ofEpochMilli(entry.timestampMs))
            sb.append(entry.timestampMs).append(',')
                .append(iso).append(',')
                .append(entry.entryType.name).append(',')
                .append(entry.eventType.name).append(',')
                .append(entry.latitude?.toString().orEmpty()).append(',')
                .append(entry.longitude?.toString().orEmpty()).append(',')
                .append(entry.accuracyMeters?.toString().orEmpty()).append(',')
                .append(entry.speedMps?.toString().orEmpty()).append(',')
                .append(entry.distanceToDestMeters?.let { String.format(Locale.US, "%.2f", it) }.orEmpty())
                .append(',')
                .append(entry.batteryPercent).append(',')
                .append(csvEscape(entry.serviceState)).append(',')
                .append(csvEscape(entry.triggerState)).append(',')
                .append(escapedDestName).append(',')
                .append(trip.destinationLat).append(',')
                .append(trip.destinationLng).append(',')
                .append(trip.radiusMeters).append(',')
                .appendLine(csvEscape(entry.note))
        }
        return sb.toString()
    }

    fun toGpx(
        trip: RecordedTrip,
        entries: List<RecordedTripEntry>,
    ): String {
        val sb = StringBuilder()
        val sorted = entries.sortedBy { it.timestampMs }
        val escapedDest = xmlEscape(trip.destinationName)

        sb.appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        sb.appendLine(
            "<gpx version=\"1.1\" creator=\"NearByAlert-FieldTest\" " +
                "xmlns=\"http://www.topografix.com/GPX/1/1\">",
        )
        sb.appendLine("  <metadata>")
        sb.appendLine("    <name>$escapedDest (Radius ${trip.radiusMeters}m)</name>")
        sb.appendLine("    <time>${isoFormatter.format(Instant.ofEpochMilli(trip.startedAtMs))}</time>")
        sb.appendLine("  </metadata>")

        // Destination waypoint
        sb.appendLine("  <wpt lat=\"${trip.destinationLat}\" lon=\"${trip.destinationLng}\">")
        sb.appendLine("    <name>DESTINATION: $escapedDest</name>")
        sb.appendLine("    <desc>Wake-up radius: ${trip.radiusMeters} m</desc>")
        sb.appendLine("  </wpt>")

        // Event waypoints (for events that have coordinates)
        sorted.filter {
            it.entryType == TripEntryType.EVENT && it.latitude != null && it.longitude != null
        }.forEach { event ->
            sb.appendLine("  <wpt lat=\"${event.latitude}\" lon=\"${event.longitude}\">")
            sb.appendLine("    <time>${isoFormatter.format(Instant.ofEpochMilli(event.timestampMs))}</time>")
            sb.appendLine("    <name>${xmlEscape(event.eventType.name)}</name>")
            val distText =
                event.distanceToDestMeters?.let {
                    String.format(Locale.US, "%.1fm", it)
                } ?: "unknown"
            sb.appendLine(
                "    <desc>${xmlEscape("dist=$distText battery=${event.batteryPercent}% ${event.note}".trim())}</desc>",
            )
            sb.appendLine("  </wpt>")
        }

        // GPS track points
        sb.appendLine("  <trk>")
        sb.appendLine("    <name>$escapedDest</name>")
        sb.appendLine("    <trkseg>")
        sorted.filter {
            it.entryType == TripEntryType.FIX && it.latitude != null && it.longitude != null
        }.forEach { fix ->
            sb.appendLine("      <trkpt lat=\"${fix.latitude}\" lon=\"${fix.longitude}\">")
            sb.appendLine("        <time>${isoFormatter.format(Instant.ofEpochMilli(fix.timestampMs))}</time>")
            val desc =
                buildString {
                    append("acc=").append(fix.accuracyMeters ?: -1f).append("m")
                    append(" speed=").append(fix.speedMps ?: 0f).append("m/s")
                    append(" dist=").append(
                        fix.distanceToDestMeters?.let { String.format(Locale.US, "%.1f", it) } ?: "na",
                    ).append("m")
                    append(" bat=").append(fix.batteryPercent).append("%")
                }
            sb.appendLine("        <desc>${xmlEscape(desc)}</desc>")
            sb.appendLine("      </trkpt>")
        }
        sb.appendLine("    </trkseg>")
        sb.appendLine("  </trk>")
        sb.appendLine("</gpx>")
        return sb.toString()
    }

    fun buildExportBaseName(trip: RecordedTrip): String {
        val slug =
            trip.destinationName
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(28)
                .ifBlank { "stop" }
        return "trip_${trip.id}_$slug"
    }

    private fun csvEscape(value: String): String {
        if (value.isEmpty()) return ""
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun xmlEscape(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
