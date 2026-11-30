package com.classbunk.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.graphics.Typeface
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.math.floor

data class Subject(
    val code: String,
    val name: String,
    val weekly: Int,
    var attended: Int,
    var held: Int
)

class MainActivity : Activity() {
    private val prefsName = "classbunk_data"
    private val key = "subjects"
    private val blue = Color.rgb(16, 63, 112)
    private val ink = Color.rgb(25, 38, 57)
    private val muted = Color.rgb(100, 116, 139)
    private val green = Color.rgb(22, 132, 91)
    private val red = Color.rgb(194, 70, 70)
    private val amber = Color.rgb(174, 111, 20)
    private val subjects = mutableListOf<Subject>()

    private val screenshotRequestCode = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadData()
        render()
    }

    private fun defaults() = mutableListOf(
        Subject("UM26MB651A", "Financial Reporting", 3, 1, 4),
        Subject("UM26MB652A", "Data and Decisions", 3, 5, 5),
        Subject("UM26MB60012A", "Case Writing", 3, 1, 1),
        Subject("UM26MB0602A", "Study Forum", 5, 0, 1),
        Subject("UM26MB653A", "Managerial Economics", 3, 5, 6),
        Subject("UM26MB654A", "Marketing Management", 3, 4, 6),
        Subject("UM26MB621A", "Corporate Communication", 1, 3, 3),
        Subject("UM26MB0601A", "Mentor - Mentee", 1, 1, 1),
        Subject("UM26MB0603A", "CXO Talk", 1, 0, 0)
    )

    private fun loadData() {
        val raw = getSharedPreferences(prefsName, MODE_PRIVATE).getString(key, null)
        if (raw.isNullOrBlank()) {
            subjects.clear()
            subjects.addAll(defaults())
            saveData()
            return
        }
        try {
            val arr = JSONArray(raw)
            subjects.clear()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                subjects.add(Subject(
                    o.getString("code"), o.getString("name"), o.getInt("weekly"),
                    o.getInt("attended"), o.getInt("held")
                ))
            }
            if (subjects.size != 9) {
                subjects.clear()
                subjects.addAll(defaults())
            }
        } catch (_: Exception) {
            subjects.clear()
            subjects.addAll(defaults())
        }
    }

    private fun saveData() {
        val arr = JSONArray()
        subjects.forEach { s ->
            arr.put(JSONObject().apply {
                put("code", s.code); put("name", s.name); put("weekly", s.weekly)
                put("attended", s.attended); put("held", s.held)
            })
        }
        getSharedPreferences(prefsName, MODE_PRIVATE).edit().putString(key, arr.toString()).apply()
    }

    private fun total(s: Subject) = s.weekly * 12
    private fun minAttend(s: Subject) = ceil(total(s) * 0.75).toInt()
    private fun maxAbsences(s: Subject) = floor(total(s) * 0.25).toInt()
    private fun missed(s: Subject) = s.held - s.attended
    private fun remainingBunks(s: Subject) = maxAbsences(s) - missed(s)
    private fun pct(s: Subject) = if (s.held == 0) null else 100.0 * s.attended / s.held

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun rounded(bg: Int, radius: Int = 16, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(bg)
            cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun text(value: String, size: Float, color: Int = ink, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun render() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(244, 247, 251)) }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(28))
        }
        scroll.addView(page)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(22))
            background = rounded(blue, 18)
        }
        header.addView(text("GJBC M 201  •  TRIMESTER 1", 12f, Color.rgb(210, 229, 247), true))
        header.addView(text("ClassBunk", 29f, Color.WHITE, true).apply { setPadding(0, dp(5), 0, dp(3)) })
        header.addView(text("Your MBA attendance tracker · 2026–27", 14f, Color.WHITE))
        page.addView(header, matchWrap())

        val attSum = subjects.sumOf { it.attended }
        val heldSum = subjects.sumOf { it.held }
        val totalRemainingBunks = subjects.sumOf { remainingBunks(it).coerceAtLeast(0) }
        val summary = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(14), 0, dp(6))
        }
        summary.addView(text("YOUR ATTENDANCE", 12f, muted, true))
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stats.addView(statBox("Overall", if (heldSum == 0) "—" else "${(100.0 * attSum / heldSum).toInt()}%"), LinearLayout.LayoutParams(0, dp(88), 1f).apply { marginEnd = dp(6) })
        stats.addView(statBox("Attended", "$attSum / $heldSum"), LinearLayout.LayoutParams(0, dp(88), 1f).apply { marginStart = dp(6); marginEnd = dp(6) })
        stats.addView(statBox("Bunks left", "$totalRemainingBunks"), LinearLayout.LayoutParams(0, dp(88), 1f).apply { marginStart = dp(6) })
        summary.addView(stats)
        page.addView(summary)

        val importButton = Button(this).apply {
            text = "Analyse attendance screenshot"
            setOnClickListener { chooseAttendanceScreenshot() }
        }
        page.addView(importButton, matchWrap(dp(8)))
        page.addView(text("Upload a screenshot of the attendance table. Check the extracted numbers before saving.", 12f, muted).apply {
            setPadding(dp(2), 0, dp(2), dp(8))
        })

        page.addView(text("SUBJECT TRACKER", 13f, muted, true).apply {
            setPadding(0, dp(15), 0, dp(9))
        })
        subjects.forEachIndexed { index, s ->
            page.addView(subjectCard(index, s), matchWrap(dp(12)))
        }

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(Color.WHITE, 14, Color.rgb(226, 233, 242))
        }
        info.addView(text("How the calculation works", 16f, ink, true))
        info.addView(text(
            "Each subject is calculated separately over 12 weeks. The app uses 75% as the target and counts your current portal attendance as the starting point. A planned class is assumed to count as one attendance session.",
            13f, muted
        ).apply { setPadding(0, dp(7), 0, 0) })
        val reset = Button(this).apply {
            text = "Reset to portal screenshot"
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Reset attendance?")
                    .setMessage("This will replace your saved records with the original portal numbers.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Reset") { _, _ ->
                        subjects.clear(); subjects.addAll(defaults()); saveData(); render()
                    }.show()
            }
        }
        info.addView(reset, matchWrap(dp(10)))
        page.addView(info, matchWrap(dp(14)))
        page.addView(text("Saved offline on this phone. No account or internet connection required.", 11f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        })
        setContentView(scroll)
    }


    private fun chooseAttendanceScreenshot() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(Intent.createChooser(intent, "Select attendance screenshot"), screenshotRequestCode)
    }

    @Deprecated("Deprecated in Android API; retained for compatibility with the minimum SDK")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != screenshotRequestCode || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        readAttendanceScreenshot(uri)
    }

    private fun readAttendanceScreenshot(uri: Uri) {
        val image = try {
            InputImage.fromFilePath(this, uri)
        } catch (e: Exception) {
            Toast.makeText(this, "Could not open that image. Please try another screenshot.", Toast.LENGTH_LONG).show()
            return
        }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                val extracted = parseAttendanceText(result.text)
                recognizer.close()
                if (extracted.isEmpty()) {
                    AlertDialog.Builder(this)
                        .setTitle("No attendance rows detected")
                        .setMessage("I couldn't confidently find subject codes and attended/total values. Use a clear screenshot showing the full attendance table.\n\nText detected:\n${result.text.take(1800)}")
                        .setPositiveButton("OK", null)
                        .show()
                } else {
                    confirmAttendanceImport(extracted)
                }
            }
            .addOnFailureListener {
                recognizer.close()
                Toast.makeText(this, "Screenshot analysis failed. Please try again.", Toast.LENGTH_LONG).show()
            }
    }

    private fun parseAttendanceText(raw: String): List<Pair<Subject, Pair<Int, Int>>> {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
        val found = linkedMapOf<String, Pair<Int, Int>>()
        val codeRegex = Regex("UM26MB[A-Z0-9]+", RegexOption.IGNORE_CASE)
        val ratioRegex = Regex("(\\d{1,3})\\s*/\\s*(\\d{1,3})")
        var currentCode: String? = null
        for (line in lines) {
            val code = codeRegex.find(line)?.value?.uppercase()
            if (code != null) currentCode = code
            val ratio = ratioRegex.find(line)
            if (currentCode != null && ratio != null) {
                val attended = ratio.groupValues[1].toIntOrNull()
                val held = ratio.groupValues[2].toIntOrNull()
                if (attended != null && held != null && attended <= held && held <= 500) {
                    found[currentCode!!] = attended to held
                    currentCode = null
                }
            }
        }
        return subjects.mapNotNull { subject ->
            val value = found[subject.code.uppercase()]
            if (value == null) null else subject to value
        }
    }

    private fun confirmAttendanceImport(rows: List<Pair<Subject, Pair<Int, Int>>>) {
        val message = rows.joinToString("\\n") { (subject, counts) ->
            "${subject.name}: ${counts.first}/${counts.second}"
        } + "\\n\\nThese values will replace the saved attended/held counts for the matched subjects."
        AlertDialog.Builder(this)
            .setTitle("Review screenshot results (${rows.size} subjects)")
            .setMessage(message)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save results") { _, _ ->
                rows.forEach { (subject, counts) ->
                    subject.attended = counts.first
                    subject.held = counts.second
                }
                saveData()
                render()
                Toast.makeText(this, "Attendance updated from screenshot", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun statBox(label: String, value: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(12), dp(7), dp(8))
            background = rounded(Color.WHITE, 13, Color.rgb(226, 233, 242))
            addView(text(label, 11f, muted, true))
            addView(text(value, 20f, ink, true).apply { setPadding(0, dp(5), 0, 0) })
        }
    }

    private fun subjectCard(index: Int, s: Subject): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = rounded(Color.WHITE, 15, Color.rgb(226, 233, 242))
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val nameBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        nameBox.addView(text(s.name, 16f, ink, true))
        nameBox.addView(text(s.code, 10f, muted))
        top.addView(nameBox, LinearLayout.LayoutParams(0, -2, 1f))
        val p = pct(s)
        val pText = if (p == null) "Not recorded" else "${p.toInt()}%"
        val pColor = when { p == null -> muted; p >= 80 -> green; p >= 75 -> amber; else -> red }
        top.addView(text(pText, 17f, pColor, true))
        card.addView(top)

        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = (p ?: 0.0).toInt().coerceIn(0, 100)
            progressTintList = android.content.res.ColorStateList.valueOf(pColor)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(235, 239, 244))
        }
        card.addView(bar, LinearLayout.LayoutParams(-1, dp(8)).apply { topMargin = dp(11); bottomMargin = dp(10) })

        val details = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val bunkLeft = remainingBunks(s)
        details.addView(detailBox("ATTENDED / HELD", "${s.attended} / ${s.held}"), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) })
        details.addView(detailBox("BUNKS LEFT", bunkLeft.coerceAtLeast(0).toString()), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        details.addView(detailBox("12-WEEK TOTAL", total(s).toString()), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4) })
        card.addView(details)

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(11), 0, 0)
        }
        val attend = Button(this).apply {
            text = "+ Attend"
            setOnClickListener { s.attended++; s.held++; saveData(); render() }
        }
        val bunk = Button(this).apply {
            text = "+ Bunk"
            setOnClickListener { s.held++; saveData(); render() }
        }
        val undo = Button(this).apply {
            text = "Undo"
            setOnClickListener {
                if (s.held > 0) {
                    s.held--
                    if (s.attended > s.held) s.attended = s.held
                    saveData(); render()
                }
            }
        }
        buttons.addView(attend, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(4) })
        buttons.addView(bunk, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        buttons.addView(undo, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(4) })
        card.addView(buttons)
        val foot = when {
            bunkLeft < 0 -> "Allowance exceeded by ${-bunkLeft} absence(s). Attend upcoming classes."
            else -> "${total(s) - s.held} planned session(s) remain · ${minAttend(s)} total attendances needed by week 12."
        }
        card.addView(text(foot, 11f, muted).apply { setPadding(0, dp(8), 0, 0) })
        return card
    }

    private fun detailBox(label: String, value: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(7), dp(8), dp(4), dp(8))
            background = rounded(Color.rgb(247, 249, 252), 9)
            addView(text(label, 9f, muted, true))
            addView(text(value, 15f, ink, true).apply { setPadding(0, dp(3), 0, 0) })
        }

    private fun matchWrap(bottom: Int = 0) =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            if (bottom > 0) bottomMargin = dp(bottom)
        }
}
