package com.destinationalarm.app.domain.recorder

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TripExportFormatterTest {
    private val sampleTrip =
        RecordedTrip(
            id = 7L,
            destinationName = "Farmgate, \"Dhaka\" & Bus Stand",
            destinationLat = 23.7561,
            destinationLng = 90.3872,
            radiusMeters = 300,
            startedAtMs = 1_700_000_000_000L,
            endedAtMs = 1_700_000_600_000L,
            alarmFiredAtMs = 1_700_000_550_000L,
            fixCount = 2,
            eventCount = 1,
        )

    private val sampleEntries =
        listOf(
            RecordedTripEntry(
                id = 1L,
                tripId = 7L,
                timestampMs = 1_700_000_000_000L,
                entryType = TripEntryType.FIX,
                eventType = TripEventType.NONE,
                latitude = 23.7776,
                longitude = 90.4054,
                accuracyMeters = 14.5f,
                speedMps = 11.2f,
                distanceToDestMeters = 3020.5,
                batteryPercent = 82,
                serviceState = "TRACKING",
                triggerState = "consec=0;preWarn=false;fired=false",
            ),
            RecordedTripEntry(
                id = 2L,
                tripId = 7L,
                timestampMs = 1_700_000_550_000L,
                entryType = TripEntryType.EVENT,
                eventType = TripEventType.ALARM_FIRED,
                latitude = 23.7570,
                longitude = 90.3872,
                accuracyMeters = 9.0f,
                speedMps = 8.5f,
                distanceToDestMeters = 100.1,
                batteryPercent = 80,
                serviceState = "ALARM_TRIGGERED",
                triggerState = "consec=2;preWarn=true;fired=true",
                note = "2nd consecutive fix",
            ),
        )

    @Test
    fun `toCsv includes header and properly escapes destination quotes and commas`() {
        val csv = TripExportFormatter.toCsv(sampleTrip, sampleEntries)
        val lines = csv.trimEnd().lines()

        assertThat(lines).hasSize(3)
        assertThat(lines[0]).isEqualTo(
            "timestamp_ms,iso_utc,entry_type,event_type,latitude,longitude,accuracy_m," +
                "speed_mps,distance_m,battery_pct,service_state,trigger_state," +
                "dest_name,dest_lat,dest_lng,dest_radius_m,note",
        )
        assertThat(lines[1]).contains("2023-11-14T22:13:20Z")
        assertThat(lines[1]).contains("\"Farmgate, \"\"Dhaka\"\" & Bus Stand\"")
        assertThat(lines[2]).contains("EVENT,ALARM_FIRED")
        assertThat(lines[2]).contains("2nd consecutive fix")
    }

    @Test
    fun `toGpx produces valid GPX 1_1 with destination waypoint, trackpoints, and XML escaping`() {
        val gpx = TripExportFormatter.toGpx(sampleTrip, sampleEntries)

        assertThat(gpx).contains("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        assertThat(gpx).contains("<gpx version=\"1.1\"")
        assertThat(gpx).contains("Farmgate, &quot;Dhaka&quot; &amp; Bus Stand")
        assertThat(gpx).contains("<wpt lat=\"23.7561\" lon=\"90.3872\">")
        assertThat(gpx).contains("<trkpt lat=\"23.7776\" lon=\"90.4054\">")
        assertThat(gpx).contains("<wpt lat=\"23.757\" lon=\"90.3872\">")
        assertThat(gpx).contains("<name>ALARM_FIRED</name>")
        assertThat(gpx).contains("</gpx>")
    }

    @Test
    fun `buildExportBaseName sanitizes destination name into safe filename`() {
        val name = TripExportFormatter.buildExportBaseName(sampleTrip)
        assertThat(name).startsWith("trip_7_")
        assertThat(name).doesNotContain(" ")
        assertThat(name).doesNotContain("\"")
        assertThat(name).doesNotContain("&")

        val symbolOnlyTrip = sampleTrip.copy(id = 9L, destinationName = "!!!")
        assertThat(TripExportFormatter.buildExportBaseName(symbolOnlyTrip)).isEqualTo("trip_9_stop")
    }

    @Test
    fun `exports null coordinates and empty optional fields safely without invalid XML or CSV`() {
        val partialEntries =
            listOf(
                RecordedTripEntry(
                    id = 3L,
                    tripId = 7L,
                    timestampMs = 1_700_000_200_000L,
                    entryType = TripEntryType.EVENT,
                    eventType = TripEventType.GPS_LOST,
                    latitude = null,
                    longitude = null,
                    accuracyMeters = null,
                    speedMps = null,
                    distanceToDestMeters = null,
                    batteryPercent = 42,
                    serviceState = "SIGNAL_WEAK",
                    triggerState = "consec=0",
                    note = "Tunnel 'A'\nnewline",
                ),
            )
        val csv = TripExportFormatter.toCsv(sampleTrip, partialEntries)
        assertThat(csv).contains("EVENT,GPS_LOST,,,,,,42")
        assertThat(csv).contains("\"Tunnel 'A'\nnewline\"")

        val gpx = TripExportFormatter.toGpx(sampleTrip, partialEntries)
        assertThat(gpx).doesNotContain("<wpt lat=\"null\"")
        assertThat(gpx).doesNotContain("<trkpt")
    }
}
