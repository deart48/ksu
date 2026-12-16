package com.example.myvoronesh.core.platform

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

@Composable
actual fun rememberAchievementCardSharer(): (AchievementShareCardData) -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        { card ->
            runCatching {
                val bitmap = renderAchievementCardBitmap(card)
                val cacheDir = File(context.cacheDir, "shared").apply { mkdirs() }
                val safeId = card.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
                val outFile = File(cacheDir, "achievement_$safeId.png")
                FileOutputStream(outFile).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                bitmap.recycle()

                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, card.shareMessage)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, card.chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                true
            }.getOrDefault(false)
        }
    }
}

private fun renderAchievementCardBitmap(card: AchievementShareCardData): Bitmap {
    val width = 1080
    val height = 1350
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Deep obsidian background with warm amber radial accent
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            intArrayOf(
                Color.parseColor("#0D0E12"),
                Color.parseColor("#161922"),
                Color.parseColor("#0D0E12")
            ),
            null,
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(38, 255, 234, 92)
    }
    canvas.drawCircle(width * 0.85f, height * 0.16f, 260f, glowPaint)
    canvas.drawCircle(width * 0.14f, height * 0.84f, 220f, glowPaint)

    // Outer card surface
    val cardRect = RectF(64f, 76f, width - 64f, height - 76f)
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#151821")
    }
    canvas.drawRoundRect(cardRect, 56f, 56f, cardPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = if (card.unlocked) Color.parseColor("#FFEA5C") else Color.parseColor("#2E3342")
    }
    canvas.drawRoundRect(cardRect, 56f, 56f, borderPaint)

    // Header pill: MyVORONESH
    val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFEA5C")
    }
    val brandPill = RectF(120f, 140f, 440f, 212f)
    canvas.drawRoundRect(brandPill, 36f, 36f, pillPaint)

    val brandTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111318")
        textSize = 34f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("MyVORONESH", 156f, 188f, brandTextPaint)

    // Status badge on top-right
    val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#232734")
    }
    val statusPill = RectF(width - 430f, 140f, width - 120f, 212f)
    canvas.drawRoundRect(statusPill, 36f, 36f, statusPaint)
    val statusTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (card.unlocked) Color.parseColor("#A8FFA6") else Color.parseColor("#B4BAC9")
        textSize = 30f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(
        card.unlockedBadgeLabel,
        statusPill.centerX(),
        186f,
        statusTextPaint
    )

    // Trophy emblem circle
    val emblemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (card.unlocked) Color.parseColor("#FFEA5C") else Color.parseColor("#242937")
    }
    canvas.drawCircle(216f, 390f, 96f, emblemPaint)

    val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (card.unlocked) Color.parseColor("#111318") else Color.parseColor("#8A91A3")
        textSize = 84f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(if (card.unlocked) "★" else "☆", 216f, 420f, starPaint)

    // Progress pill beside emblem
    val progPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFEA5C")
        textSize = 54f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(card.progressLabel, 354f, 385f, progPaint)

    val explorerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B4BAC9")
        textSize = 34f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText(card.explorerName, 354f, 442f, explorerPaint)

    // Achievement title
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 70f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val titleLayout = StaticLayout.Builder.obtain(
        card.title,
        0,
        card.title.length,
        titlePaint,
        width - 240
    ).setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setMaxLines(2)
        .build()
    canvas.save()
    canvas.translate(120f, 560f)
    titleLayout.draw(canvas)
    canvas.restore()

    // Subtitle
    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C2C7D6")
        textSize = 40f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    val subLayout = StaticLayout.Builder.obtain(
        card.subtitle,
        0,
        card.subtitle.length,
        subPaint,
        width - 240
    ).setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setMaxLines(3)
        .build()
    canvas.save()
    canvas.translate(120f, 750f)
    subLayout.draw(canvas)
    canvas.restore()

    // Bottom stat boxes: Streak + Reward
    val leftBox = RectF(120f, 990f, width / 2f - 18f, 1170f)
    val rightBox = RectF(width / 2f + 18f, 990f, width - 120f, 1170f)
    val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1D2230")
    }
    canvas.drawRoundRect(leftBox, 32f, 32f, boxPaint)
    canvas.drawRoundRect(rightBox, 32f, 32f, boxPaint)

    val boxValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFEA5C")
        textSize = 42f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val boxLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9AA1B2")
        textSize = 28f
    }
    canvas.drawText(card.streakBadgeLabel, leftBox.left + 32f, leftBox.top + 82f, boxValPaint)
    canvas.drawText("Voronezh Quest", leftBox.left + 32f, leftBox.top + 132f, boxLblPaint)

    canvas.drawText(card.rewardBadgeLabel, rightBox.left + 32f, rightBox.top + 82f, boxValPaint)
    canvas.drawText("Achievement", rightBox.left + 32f, rightBox.top + 132f, boxLblPaint)

    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#7E8596")
        textSize = 28f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("myvoronez.deartdevops.tech", width / 2f, 1234f, footerPaint)

    return bitmap
}
