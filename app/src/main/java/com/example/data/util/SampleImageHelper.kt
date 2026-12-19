package com.example.data.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * 100% Offline image utility to create, encode, and decode PNG & JPEG drawables and photos.
 * Zero external APIs, zero network dependencies.
 */
object SampleImageHelper {

    /**
     * Decodes a Base64 string into an Android Bitmap.
     */
    fun decodeBase64ToBitmap(base64String: String): Bitmap? {
        return try {
            val cleanBase64 = if (base64String.contains(",")) {
                base64String.substringAfter(",")
            } else {
                base64String
            }
            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Encodes a Bitmap to Base64 (PNG or JPEG format).
     */
    fun encodeBitmapToBase64(bitmap: Bitmap, format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG, quality: Int = 100): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(format, quality, stream)
        val bytes = stream.toByteArray()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    /**
     * Generates a sample Android Robot App Logo (PNG).
     */
    fun createSampleLogoPngBase64(): String {
        val bitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Background rounded square
        paint.color = Color.parseColor("#1B2332")
        canvas.drawRoundRect(0f, 0f, 128f, 128f, 24f, 24f, paint)

        // Android Green circle
        paint.color = Color.parseColor("#3DDC84")
        canvas.drawCircle(64f, 64f, 44f, paint)

        // Eyes
        paint.color = Color.parseColor("#0C1017")
        canvas.drawCircle(50f, 56f, 6f, paint)
        canvas.drawCircle(78f, 56f, 6f, paint)

        // Antennae
        paint.color = Color.parseColor("#3DDC84")
        paint.strokeWidth = 4f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(50f, 32f, 40f, 20f, paint)
        canvas.drawLine(78f, 32f, 88f, 20f, paint)

        return encodeBitmapToBase64(bitmap, Bitmap.CompressFormat.PNG)
    }

    /**
     * Generates a sample Cyber Background Banner (JPEG).
     */
    fun createSampleBannerJpegBase64(): String {
        val bitmap = Bitmap.createBitmap(240, 120, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Dark gradient base
        paint.color = Color.parseColor("#0D1117")
        canvas.drawRect(0f, 0f, 240f, 120f, paint)

        // Blue cyber grid lines
        paint.color = Color.parseColor("#1F6FEB")
        paint.strokeWidth = 2f
        for (x in 0..240 step 30) {
            canvas.drawLine(x.toFloat(), 0f, x.toFloat(), 120f, paint)
        }
        for (y in 0..120 step 20) {
            canvas.drawLine(0f, y.toFloat(), 240f, y.toFloat(), paint)
        }

        // Green glowing accent
        paint.color = Color.parseColor("#2EA043")
        canvas.drawCircle(120f, 60f, 28f, paint)

        return encodeBitmapToBase64(bitmap, Bitmap.CompressFormat.JPEG, quality = 85)
    }
}
