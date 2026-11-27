package com.selenium.lightmeter.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.selenium.lightmeter.data.db.FilmRollEntity
import com.selenium.lightmeter.data.db.LoggedFrameEntity
import com.selenium.lightmeter.domain.ReciprocityEngine
import com.selenium.lightmeter.domain.StopScales
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object RollExporter {

    private fun formatIsoTimestamp(epochMs: Long, utc: Boolean = false): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        if (utc) sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMs))
    }

    fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    fun formatRollAsCsv(
        roll: FilmRollEntity,
        frames: List<LoggedFrameEntity>,
        useUtc: Boolean = false
    ): String {
        val sb = StringBuilder()
        sb.appendLine("# Roll,${escapeCsv(roll.name)},Stock,${escapeCsv(roll.filmStock)},BoxISO,${roll.boxIso},RatedISO,${roll.ratedIso},Format,${escapeCsv(roll.formatKey)},Camera,${escapeCsv(roll.cameraBody)}")
        sb.appendLine("Frame,Timestamp,EV100,Mode,ISO,Aperture,Shutter,ExpComp,ReciprocitySec,FocalLengthMm,Latitude,Longitude,Notes")
        for (frame in frames) {
            val row = listOf(
                frame.frameNumber.toString(),
                formatIsoTimestamp(frame.timestampEpochMs, useUtc),
                "%.2f".format(Locale.US, frame.ev100),
                frame.meteringMode,
                frame.iso.toString(),
                frame.apertureLabel,
                frame.shutterLabel,
                "%.2f".format(Locale.US, frame.exposureCompEv),
                frame.reciprocitySeconds?.let { "%.1f".format(Locale.US, it) } ?: "",
                frame.focalLengthMm?.toString() ?: "",
                frame.latitude?.let { "%.6f".format(Locale.US, it) } ?: "",
                frame.longitude?.let { "%.6f".format(Locale.US, it) } ?: "",
                frame.notes
            ).joinToString(",") { escapeCsv(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun formatRollAsText(
        roll: FilmRollEntity,
        frames: List<LoggedFrameEntity>,
        useUtc: Boolean = false
    ): String {
        val sb = StringBuilder()
        sb.appendLine("SELENIUM FILM NOTEBOOK — ${roll.name}")
        sb.appendLine("Stock: ${roll.filmStock} | Box ISO ${roll.boxIso} / Rated ISO ${roll.ratedIso}")
        if (roll.cameraBody.isNotBlank()) {
            sb.appendLine("Camera: ${roll.cameraBody}")
        }
        sb.appendLine("Format: ${roll.formatKey} (${frames.size}/${roll.maxFrames} frames)")
        sb.appendLine("------------------------------------------------------------")
        for (frame in frames) {
            val compStr = if (kotlin.math.abs(frame.exposureCompEv) >= 0.05) {
                " | EC ${StopScales.formatEvComp(frame.exposureCompEv)}"
            } else ""
            val lensStr = frame.focalLengthMm?.let { " | ${it}mm" } ?: ""
            val recipStr = frame.reciprocitySeconds?.let {
                " | Recip ${ReciprocityEngine.formatDuration(it)}"
            } ?: ""
            sb.appendLine(
                "#%02d  %s  %s  ISO %d  (EV %.1f %s)%s%s%s".format(
                    Locale.US,
                    frame.frameNumber,
                    frame.apertureLabel,
                    frame.shutterLabel,
                    frame.iso,
                    frame.ev100,
                    frame.meteringMode.take(3),
                    compStr,
                    lensStr,
                    recipStr
                )
            )
            val metaLine = buildList {
                add(formatIsoTimestamp(frame.timestampEpochMs, useUtc))
                if (frame.latitude != null && frame.longitude != null) {
                    add("GPS %.5f, %.5f".format(Locale.US, frame.latitude, frame.longitude))
                }
            }.joinToString(" • ")
            sb.appendLine("     $metaLine")
            if (frame.notes.isNotBlank()) {
                sb.appendLine("     Note: ${frame.notes}")
            }
        }
        return sb.toString()
    }

    fun shareRoll(
        context: Context,
        roll: FilmRollEntity,
        frames: List<LoggedFrameEntity>,
        asCsv: Boolean
    ) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = roll.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifBlank { "roll" }
        val ext = if (asCsv) "csv" else "txt"
        val outFile = File(exportDir, "${safeName}_selenium.$ext")
        val content = if (asCsv) formatRollAsCsv(roll, frames) else formatRollAsText(roll, frames)
        outFile.writeText(content)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val mime = if (asCsv) "text/csv" else "text/plain"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_SUBJECT, "Selenium Film Log — ${roll.name}")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Export ${roll.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
