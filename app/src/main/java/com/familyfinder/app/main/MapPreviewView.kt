package com.familyfinder.app.main

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.util.Base64
import android.view.View

class MapPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val members = mutableListOf<FamilyMember>()
    private val bitmapCache = mutableMapOf<String, Bitmap?>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun setMembers(newMembers: List<FamilyMember>) {
        members.clear()
        members.addAll(newMembers)
        bitmapCache.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val width = width.toFloat()
        val height = height.toFloat()
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(14, 42, 71)
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.color = Color.rgb(38, 93, 130)
        canvas.drawCircle(width * 0.58f, height * 0.52f, height * 0.28f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(10)
        paint.color = Color.rgb(190, 200, 190)
        canvas.drawLine(0f, height * 0.25f, width, height * 0.75f, paint)
        canvas.drawLine(width * 0.15f, 0f, width * 0.85f, height, paint)
        canvas.drawLine(0f, height * 0.75f, width, height * 0.25f, paint)
        paint.strokeWidth = dp(3)
        paint.color = Color.rgb(245, 185, 66)
        canvas.drawLine(0f, height * 0.50f, width, height * 0.50f, paint)

        if (members.isEmpty()) {
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.textSize = dp(16)
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("No shared locations yet", width / 2, height / 2, paint)
            return
        }

        val xPositions = floatArrayOf(0.22f, 0.72f, 0.35f, 0.82f)
        val yPositions = floatArrayOf(0.30f, 0.28f, 0.68f, 0.68f)
        members.take(4).forEachIndexed { index, member ->
            drawPin(canvas, member, width * xPositions[index], height * yPositions[index])
        }
    }

    private fun drawPin(canvas: Canvas, member: FamilyMember, centerX: Float, centerY: Float) {
        val radius = dp(24)
        val pinPath = Path()
        pinPath.moveTo(centerX - radius * 0.55f, centerY + radius * 0.55f)
        pinPath.lineTo(centerX, centerY + radius * 1.45f)
        pinPath.lineTo(centerX + radius * 0.55f, centerY + radius * 0.55f)
        pinPath.close()
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(245, 185, 66)
        canvas.drawPath(pinPath, paint)

        val bitmap = bitmapFor(member)
        if (bitmap != null) {
            val circle = Path()
            circle.addCircle(centerX, centerY, radius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(circle)
            canvas.drawBitmap(bitmap, null, RectF(centerX - radius, centerY - radius, centerX + radius, centerY + radius), paint)
            canvas.restore()
        } else {
            paint.color = Color.rgb(245, 185, 66)
            canvas.drawCircle(centerX, centerY, radius, paint)
            val initials = member.name.trim().take(2).uppercase().ifBlank { "?" }
            paint.color = Color.rgb(7, 27, 51)
            paint.textSize = dp(18)
            paint.textAlign = Paint.Align.CENTER
            val metrics = paint.fontMetrics
            canvas.drawText(initials, centerX, centerY - (metrics.ascent + metrics.descent) / 2, paint)
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2)
        paint.color = Color.WHITE
        canvas.drawCircle(centerX, centerY, radius, paint)
    }

    private fun bitmapFor(member: FamilyMember): Bitmap? {
        if (!bitmapCache.containsKey(member.uid)) {
            val bytes = member.photoData
                ?.takeIf { it.isNotBlank() }
                ?.let { encoded -> runCatching { Base64.decode(encoded, Base64.DEFAULT) }.getOrNull() }
            bitmapCache[member.uid] = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        }
        return bitmapCache[member.uid]
    }

    private fun dp(value: Int): Float = value * resources.displayMetrics.density
}
