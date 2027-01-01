package com.example.pdf

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.FormulationAnalysis
import com.example.data.Medicine
import com.example.data.StudentProfile
import com.example.data.roundToOneDecimal
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GeneratedPdfResult(
    val uri: Uri,
    val displayLocation: String,
    val fileName: String
)

object PdfGeneratorHelper {

    // A4 page dimensions at 72 DPI
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f

    fun generateApprovalSheet(
        context: Context,
        profile: StudentProfile,
        medicine: Medicine,
        analysis: FormulationAnalysis,
        modeLabel: String
    ): Result<GeneratedPdfResult> {
        return try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            drawApprovalPage(page.canvas, profile, medicine, analysis, modeLabel)
            document.finishPage(page)

            val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val cleanSalt = medicine.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val fileName = "PharmaSim_${cleanSalt}_${analysis.apiMg.toInt()}mg_$dateStamp.pdf"

            val savedResult = savePdfToStorage(context, document, fileName)
            document.close()
            Result.success(savedResult)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawApprovalPage(
        canvas: Canvas,
        profile: StudentProfile,
        medicine: Medicine,
        analysis: FormulationAnalysis,
        modeLabel: String
    ) {
        val contentWidth = PAGE_WIDTH - MARGIN * 2

        val primaryTeal = Color.rgb(11, 110, 117)
        val emerald = Color.rgb(15, 157, 138)
        val emeraldBg = Color.rgb(216, 245, 239)
        val lightBg = Color.rgb(243, 247, 249)
        val borderGray = Color.rgb(197, 213, 218)
        val darkText = Color.rgb(15, 34, 41)
        val mutedText = Color.rgb(75, 98, 107)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = borderGray
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 239, 239)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryTeal
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // Outer document border
        strokePaint.color = primaryTeal
        strokePaint.strokeWidth = 1.5f
        canvas.drawRect(24f, 24f, PAGE_WIDTH - 24f, PAGE_HEIGHT - 24f, strokePaint)
        strokePaint.color = borderGray
        strokePaint.strokeWidth = 0.8f

        var y = 40f

        // 1. Header Banner
        fillPaint.color = primaryTeal
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 72f), 8f, 8f, fillPaint)

        val collegeTitle = profile.collegeName.ifBlank { "COLLEGE OF PHARMACY" }.uppercase(Locale.US)
        canvas.drawText(
            truncate(collegeTitle, 52),
            PAGE_WIDTH / 2f,
            y + 29f,
            titlePaint
        )
        subHeaderPaint.textSize = 10.5f
        subHeaderPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        canvas.drawText(
            "PHARMACY VIRTUAL LAB - FORMULATION APPROVAL SHEET",
            PAGE_WIDTH / 2f,
            y + 48f,
            subHeaderPaint
        )
        subHeaderPaint.textSize = 8.5f
        subHeaderPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        canvas.drawText(
            "Generated via PharmaSim 3D  |  Mode: $modeLabel",
            PAGE_WIDTH / 2f,
            y + 62f,
            subHeaderPaint
        )
        y += 90f

        // 2. Student Metadata Box
        canvas.drawText("1. STUDENT & ACADEMIC DETAILS", MARGIN, y, sectionPaint)
        y += 8f
        val metaRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 86f)
        fillPaint.color = lightBg
        canvas.drawRoundRect(metaRect, 6f, 6f, fillPaint)
        canvas.drawRoundRect(metaRect, 6f, 6f, strokePaint)

        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
        val col1X = MARGIN + 14f
        val col2X = MARGIN + contentWidth * 0.52f

        drawField(canvas, "STUDENT NAME", truncate(profile.studentName.ifBlank { "N/A" }, 30), col1X, y + 20f, labelPaint, boldBodyPaint)
        drawField(canvas, "COURSE & YEAR", "${profile.course} — ${profile.year}", col2X, y + 20f, labelPaint, boldBodyPaint)
        drawField(canvas, "GOOGLE EMAIL", truncate(profile.email.ifBlank { "N/A" }, 34), col1X, y + 48f, labelPaint, bodyPaint)
        drawField(canvas, "ROLL NUMBER", profile.rollNumber.ifBlank { "Not Provided" }, col2X, y + 48f, labelPaint, bodyPaint)
        drawField(canvas, "REPORT DATE", dateStr, col1X, y + 74f, labelPaint, bodyPaint)
        drawField(canvas, "CATEGORY", medicine.category, col2X, y + 74f, labelPaint, bodyPaint)
        y += 108f

        // 3. Formulation Table
        canvas.drawText("2. TABLET FORMULATION MASTER FORMULA", MARGIN, y, sectionPaint)
        y += 8f

        val infoLineRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 46f)
        fillPaint.color = Color.WHITE
        canvas.drawRoundRect(infoLineRect, 6f, 6f, fillPaint)
        canvas.drawRoundRect(infoLineRect, 6f, 6f, strokePaint)

        drawField(canvas, "ACTIVE SALT (API)", truncate(medicine.saltName, 32), col1X, y + 18f, labelPaint, boldBodyPaint)
        drawField(canvas, "BRAND REF", truncate(medicine.brandExample, 24), col2X, y + 18f, labelPaint, bodyPaint)
        drawField(canvas, "TARGET STRENGTH", "${analysis.apiMg} mg", col1X, y + 38f, labelPaint, boldBodyPaint)
        drawField(canvas, "MANUFACTURING METHOD", medicine.manufacturingMethod, col2X, y + 38f, labelPaint, boldBodyPaint)
        y += 58f

        // Table Header
        val tableLeft = MARGIN
        val tableRight = PAGE_WIDTH - MARGIN
        val colRoleX = tableLeft + 10f
        val colNameX = tableLeft + 102f
        val colQtyX = tableLeft + 345f
        val colPctX = tableLeft + 435f

        fillPaint.color = primaryTeal
        canvas.drawRect(tableLeft, y, tableRight, y + 24f, fillPaint)
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("ROLE", colRoleX, y + 16f, thPaint)
        canvas.drawText("INGREDIENT NAME", colNameX, y + 16f, thPaint)
        canvas.drawText("WEIGHT (mg)", colQtyX, y + 16f, thPaint)
        canvas.drawText("RATIO (%)", colPctX, y + 16f, thPaint)
        y += 24f

        val totalWt = if (analysis.totalWeightMg > 0) analysis.totalWeightMg else 1.0
        val rows = listOf(
            Triple("API", medicine.saltName, analysis.apiMg),
            Triple("Binder", medicine.excipientSpec("Binder")?.name ?: "Binder", analysis.binderMg),
            Triple("Diluent", medicine.excipientSpec("Diluent")?.name ?: "Diluent", analysis.diluentMg),
            Triple("Disintegrant", medicine.excipientSpec("Disintegrant")?.name ?: "Disintegrant", analysis.disintegrantMg),
            Triple("Lubricant", medicine.excipientSpec("Lubricant")?.name ?: "Lubricant", analysis.lubricantMg)
        )

        rows.forEachIndexed { index, (role, name, mg) ->
            fillPaint.color = if (index % 2 == 0) Color.WHITE else lightBg
            canvas.drawRect(tableLeft, y, tableRight, y + 25f, fillPaint)
            canvas.drawLine(tableLeft, y + 25f, tableRight, y + 25f, strokePaint)

            val pct = ((mg / totalWt) * 100.0).roundToOneDecimal()
            canvas.drawText(role, colRoleX, y + 16f, boldBodyPaint)
            canvas.drawText(truncate(name, 38), colNameX, y + 16f, bodyPaint)
            canvas.drawText("${mg.roundToOneDecimal()} mg", colQtyX, y + 16f, boldBodyPaint)
            canvas.drawText("$pct%", colPctX, y + 16f, bodyPaint)
            y += 25f
        }

        // Total Row
        fillPaint.color = Color.rgb(205, 239, 239)
        canvas.drawRect(tableLeft, y, tableRight, y + 26f, fillPaint)
        canvas.drawRect(tableLeft, y, tableRight, y + 26f, strokePaint)
        canvas.drawText("TOTAL", colRoleX, y + 17f, boldBodyPaint)
        canvas.drawText("Compressed Single Tablet Core", colNameX, y + 17f, boldBodyPaint)
        canvas.drawText("${analysis.totalWeightMg.roundToOneDecimal()} mg", colQtyX, y + 17f, boldBodyPaint)
        canvas.drawText("100.0%", colPctX, y + 17f, boldBodyPaint)
        y += 42f

        // 4. Safety Verification Banner
        canvas.drawText("3. SAFETY & QUALITY CONTROL VERIFICATION", MARGIN, y, sectionPaint)
        y += 8f

        val safetyRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 64f)
        fillPaint.color = emeraldBg
        canvas.drawRoundRect(safetyRect, 6f, 6f, fillPaint)
        strokePaint.color = emerald
        strokePaint.strokeWidth = 1.2f
        canvas.drawRoundRect(safetyRect, 6f, 6f, strokePaint)
        strokePaint.color = borderGray
        strokePaint.strokeWidth = 0.8f

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 95, 82)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            "VERIFIED SAFE FOR SUPERVISED LAB PRACTICE",
            MARGIN + 14f,
            y + 22f,
            badgePaint
        )
        canvas.drawText(
            "IP Single-Dose Range: ${medicine.minEffectiveDoseMg.roundToOneDecimal()} mg – ${medicine.maxSafeSingleDoseMg.roundToOneDecimal()} mg   |   " +
                "Est. Disintegration: ${analysis.estimatedDisintegrationMin} min   |   " +
                "Est. Hardness: ${analysis.estimatedHardnessKgCm2} kg/cm²",
            MARGIN + 14f,
            y + 40f,
            bodyPaint
        )
        canvas.drawText(
            truncate("Uses: ${medicine.therapeuticUses}", 92),
            MARGIN + 14f,
            y + 55f,
            bodyPaint
        )
        y += 82f

        // 5. Key Precautions
        canvas.drawText("4. PRECAUTIONS & ACADEMIC NOTES", MARGIN, y, sectionPaint)
        y += 14f
        val precLines = wrapText(medicine.precautions, 92)
        precLines.take(4).forEach { line ->
            canvas.drawText(line, MARGIN, y, bodyPaint)
            y += 13f
        }
        y += 16f

        // 6. Signature Section near bottom of A4 sheet
        val sigLineY = PAGE_HEIGHT - 125f
        val disclaimerY = PAGE_HEIGHT - 178f

        fillPaint.color = Color.rgb(254, 243, 199)
        val discRect = RectF(MARGIN, disclaimerY, PAGE_WIDTH - MARGIN, disclaimerY + 30f)
        canvas.drawRoundRect(discRect, 5f, 5f, fillPaint)
        val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 53, 15)
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "Strictly for Educational & Academic Lab Simulation Purpose Only.",
            PAGE_WIDTH / 2f,
            disclaimerY + 18.5f,
            discPaint
        )

        val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            strokeWidth = 1f
        }
        // Left: Student Signature
        canvas.drawLine(MARGIN, sigLineY, MARGIN + 190f, sigLineY, sigPaint)
        canvas.drawText("Student Signature", MARGIN, sigLineY + 15f, boldBodyPaint)
        canvas.drawText(truncate(profile.studentName.ifBlank { "" }, 28), MARGIN, sigLineY + 29f, bodyPaint)

        // Right: Lab In-Charge / Principal Approval Signature
        val rightStart = PAGE_WIDTH - MARGIN - 220f
        canvas.drawLine(rightStart, sigLineY, PAGE_WIDTH - MARGIN, sigLineY, sigPaint)
        canvas.drawText("Lab In-Charge / Principal Approval Signature", rightStart, sigLineY + 15f, boldBodyPaint)
        canvas.drawText("Date & Official Seal", rightStart, sigLineY + 29f, bodyPaint)

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 8f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "PharmaSim 3D Virtual Pharmacy Lab  •  Indian Pharmacopoeia Educational Reference",
            PAGE_WIDTH / 2f,
            PAGE_HEIGHT - 38f,
            footerPaint
        )
    }

    private fun drawField(
        canvas: Canvas,
        label: String,
        value: String,
        x: Float,
        y: Float,
        labelPaint: Paint,
        valuePaint: Paint
    ) {
        canvas.drawText(label, x, y - 8f, labelPaint)
        canvas.drawText(value, x, y + 4f, valuePaint)
    }

    private fun savePdfToStorage(
        context: Context,
        document: PdfDocument,
        fileName: String
    ): GeneratedPdfResult {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PharmaSim3D")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw IllegalStateException("Unable to create PDF entry in Downloads folder.")
            resolver.openOutputStream(uri)?.use { out ->
                document.writeTo(out)
            } ?: throw IllegalStateException("Unable to open PDF output stream.")

            contentValues.clear()
            contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)

            GeneratedPdfResult(
                uri = uri,
                displayLocation = "Downloads/PharmaSim3D/$fileName",
                fileName = fileName
            )
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                "PharmaSim3D"
            ).apply { mkdirs() }
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                document.writeTo(out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            GeneratedPdfResult(
                uri = uri,
                displayLocation = "Documents/PharmaSim3D/$fileName",
                fileName = fileName
            )
        }
    }

    fun openPdfIntent(context: Context, uri: Uri): Result<Unit> {
        return try {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
            Result.success(Unit)
        } catch (_: Exception) {
            try {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Open or Share Lab Approval PDF")
                    .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(chooser)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private fun truncate(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"

    private fun wrapText(text: String, maxCharsPerLine: Int): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= maxCharsPerLine) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }
}
