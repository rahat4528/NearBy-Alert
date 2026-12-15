package com.destinationalarm.app.debug

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.destinationalarm.app.domain.recorder.RecordedTrip
import com.destinationalarm.app.domain.recorder.RecordedTripEntry
import com.destinationalarm.app.domain.recorder.TripExportFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class TripExportFormat(val extension: String, val mimeType: String) {
    CSV("csv", "text/csv"),
    GPX("gpx", "application/gpx+xml"),
}

@Singleton
class TripShareExporter
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        fun shareTrip(
            activityContext: Context,
            trip: RecordedTrip,
            entries: List<RecordedTripEntry>,
            format: TripExportFormat,
        ) {
            val exportDir = File(context.cacheDir, "trip_exports").apply { mkdirs() }
            val baseName = TripExportFormatter.buildExportBaseName(trip)
            val outFile = File(exportDir, "$baseName.${format.extension}")

            val content =
                when (format) {
                    TripExportFormat.CSV -> TripExportFormatter.toCsv(trip, entries)
                    TripExportFormat.GPX -> TripExportFormatter.toGpx(trip, entries)
                }
            outFile.writeText(content, Charsets.UTF_8)

            val uri =
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.debug.fileprovider",
                    outFile,
                )

            val shareIntent =
                Intent(Intent.ACTION_SEND).apply {
                    type = format.mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "NearBy Alert Field Trip: ${trip.destinationName}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

            val chooser =
                Intent.createChooser(shareIntent, "Export ${format.extension.uppercase()}").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            activityContext.startActivity(chooser)
        }
    }
