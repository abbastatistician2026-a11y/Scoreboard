package com.gamenight.scorer.logic

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.gamenight.scorer.data.GameEntity
import com.gamenight.scorer.data.ScoreEntryEntity
import com.gamenight.scorer.data.TeamEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds the CSV text and the leaderboard picture, and opens Android's share sheet. All offline. */
object Export {

    private fun csvCell(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    private fun csvLine(vararg cells: Any): String = cells.joinToString(",") { csvCell(it.toString()) }

    /** Two tables in one file: the leaderboard with a per-game breakdown, then the full score log. */
    fun buildCsv(
        eventName: String,
        teams: List<TeamEntity>,
        games: List<GameEntity>,
        entries: List<ScoreEntryEntity>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine(csvLine("Event", eventName))
        sb.appendLine()
        sb.appendLine(csvLine("Rank", "Team", *games.map { it.name }.toTypedArray(), "Total"))
        for (s in ScoreCalc.standings(teams, entries)) {
            val perGame = games.map { ScoreCalc.total(entries, s.team.id, gameId = it.id) }
            sb.appendLine(csvLine(s.rank, s.team.name, *perGame.toTypedArray(), s.total))
        }
        sb.appendLine()
        sb.appendLine(csvLine("Time", "Game", "Round", "Team", "Points", "Note"))
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        for (e in entries.sortedWith(compareBy({ it.timestamp }, { it.id }))) {
            sb.appendLine(
                csvLine(
                    fmt.format(Date(e.timestamp)),
                    games.firstOrNull { it.id == e.gameId }?.name ?: "",
                    e.round,
                    teams.firstOrNull { it.id == e.teamId }?.name ?: "",
                    e.points,
                    e.note,
                ),
            )
        }
        return sb.toString()
    }

    /** Draws the final standings as a PNG-ready picture (name, rank, bar and total per team). */
    fun renderLeaderboard(eventName: String, dateText: String, standings: List<ScoreCalc.Standing>): Bitmap {
        val width = 1080
        val rowH = 130
        val top = 230
        val height = top + standings.size * rowH + 70
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFF0F1115.toInt())

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xFFFFFFFF.toInt()
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 64f
        c.drawText(eventName.take(30), 50f, 100f, paint)
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 36f
        paint.color = 0xFFB0B8C4.toInt()
        c.drawText("Leaderboard · $dateText", 50f, 160f, paint)

        val max = maxOf(1, standings.maxOfOrNull { it.total } ?: 1)
        val barLeft = 50f
        val barMaxW = width - 100f
        standings.forEachIndexed { i, s ->
            val y = top + i * rowH
            val rect = RectF(barLeft, y.toFloat(), barLeft + barMaxW, y + rowH - 20f)
            paint.color = 0xFF1E232B.toInt()
            c.drawRoundRect(rect, 24f, 24f, paint)
            val w = barMaxW * (maxOf(0, s.total).toFloat() / max)
            if (w > 0) {
                paint.color = s.team.color
                c.drawRoundRect(RectF(barLeft, y.toFloat(), barLeft + maxOf(w, 40f), y + rowH - 20f), 24f, 24f, paint)
            }
            paint.color = 0xFFFFFFFF.toInt()
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = 46f
            c.drawText("${s.rank}. ${s.team.name.take(18)}", barLeft + 28f, y + 68f, paint)
            paint.textAlign = Paint.Align.RIGHT
            c.drawText(s.total.toString(), barLeft + barMaxW - 28f, y + 68f, paint)
            paint.textAlign = Paint.Align.LEFT
        }
        return bmp
    }

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    /** A file name from the event name. Letters of every language stay, so Tamil names survive. */
    internal fun safeName(s: String) = s.replace(Regex("[^\\p{L}\\p{M}\\p{N}._-]+"), "_").trim('_').ifEmpty { "event" }

    /** The mark at the start tells Excel the file is UTF-8, so non-English names are not garbled. */
    internal fun csvFileText(csv: String) = "\uFEFF" + csv

    /** Opens the Android share sheet for [file]. */
    private fun share(context: Context, file: File, mime: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun shareCsv(context: Context, eventName: String, csv: String) {
        val f = File(exportsDir(context), "${safeName(eventName)}_results.csv")
        f.writeText(csvFileText(csv))
        share(context, f, "text/csv", "$eventName results")
    }

    fun shareImage(context: Context, eventName: String, bitmap: Bitmap) {
        val f = File(exportsDir(context), "${safeName(eventName)}_leaderboard.png")
        f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        share(context, f, "image/png", "$eventName leaderboard")
    }
}
