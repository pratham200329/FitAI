package com.fitai.util

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.fitai.domain.model.DietPlan
import java.io.OutputStream

object DietPlanPdfExporter {
    fun export(plans: List<DietPlan>, outputStream: OutputStream) {
        val document = PdfDocument()
        val titlePaint = Paint().apply { textSize = 16f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { textSize = 11f }

        val pageWidth = 595
        val pageHeight = 842
        val margin = 32
        val lineHeight = 16

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        fun newPage() {
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin
        }

        fun drawLine(text: String, paint: Paint = bodyPaint) {
            if (y > pageHeight - margin) newPage()
            canvas.drawText(text.take(120), margin.toFloat(), y.toFloat(), paint)
            y += lineHeight
        }

        drawLine("FitAI Saved Diet Plans", titlePaint)
        y += 8

        plans.forEachIndexed { index, plan ->
            if (index > 0) y += 10
            drawLine(plan.title, titlePaint)
            drawLine("Duration: ${plan.duration}")
            if (plan.calories > 0) drawLine("Target calories: ${plan.calories} kcal")
            y += 4

            val parsed = DietPlanFormatUtils.parse(plan.content)
            parsed.forEach { day ->
                drawLine(day.title, Paint(titlePaint).apply { textSize = 13f })
                day.meals.forEach { meal ->
                    val flat = meal.items.replace("\n", " ")
                    drawLine("- ${meal.slot}: $flat")
                }
                y += 2
            }
        }

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }
}

