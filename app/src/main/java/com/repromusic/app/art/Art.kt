package com.repromusic.app.art

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.repromusic.app.R
import com.repromusic.app.library.Track
import java.io.File
import java.io.FileNotFoundException
import kotlin.math.min

/** Carga la caratula de una cancion: la incrustada en el archivo o la imagen de su carpeta (cover.jpg, folder.jpg...). */
object ArtLoader {
    fun trackUri(trackId: Long): Uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, trackId)

    /** Caratula cuadrada de [size] px, o null si la cancion no tiene. */
    fun load(context: Context, trackId: Long, size: Int): Bitmap? = try {
        val bmp = context.contentResolver.loadThumbnail(trackUri(trackId), Size(size, size), null)
        squareCrop(bmp, size)
    } catch (_: Exception) {
        null // IOException si no tiene caratula; SecurityException si falta el permiso
    }

    fun squareCrop(src: Bitmap, size: Int): Bitmap {
        val s = min(src.width, src.height)
        val x = (src.width - s) / 2
        val y = (src.height - s) / 2
        val cropped = if (s == src.width && s == src.height) src else Bitmap.createBitmap(src, x, y, s, s)
        return if (s == size) cropped else Bitmap.createScaledBitmap(cropped, size, size, true)
    }

    /** Esquinas redondeadas (para el widget, que no puede recortar la imagen con un contorno). */
    fun rounded(src: Bitmap, radiusFraction: Float = 0.16f): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = min(src.width, src.height) * radiusFraction
        canvas.drawRoundRect(RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), r, r, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /**
     * La carátula del widget para las canciones sin imagen: un tocadiscos visto desde arriba sobre una tarjeta del color
     * de la combinación elegida. Una fila de botones arriba, una columna a la derecha, el disco de vinilo y el brazo
     * con la aguja cruzado por encima. [bgColor] es la tarjeta (color de la combinación); los botones destacados y la
     * etiqueta son turquesa. Colores en ARGB. Coordenadas en fracciones del lado (igual que `ic_cover_placeholder.xml`, que es
     * también el dibujo del icono de la app).
     */
    fun themedPlaceholder(size: Int, bgColor: Int, radiusFraction: Float): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = size.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val light = 0xDDD8D8E2.toInt()
        // Turquesa: el color de los botones, el piloto y la etiqueta; a propósito no coincide con ninguna combinación de la app.
        val accent = 0xFF22D3EE.toInt()

        // tarjeta
        p.color = bgColor
        val r = s * radiusFraction
        c.drawRoundRect(RectF(0f, 0f, s, s), r, r, p)

        // fila de botones de arriba
        p.color = light
        for (x in floatArrayOf(0.13f, 0.23f, 0.33f)) c.drawCircle(s * x, s * 0.12f, s * 0.035f, p)
        p.color = accent
        c.drawCircle(s * 0.43f, s * 0.12f, s * 0.027f, p)

        // columna de botones de la derecha
        val bw = s * 0.05f
        val bh = s * 0.032f
        val bx = s * 0.89f
        for ((i, y) in floatArrayOf(0.38f, 0.52f, 0.64f).withIndex()) {
            p.color = if (i == 0) accent else light
            c.drawRoundRect(RectF(bx - bw, s * y - bh, bx + bw, s * y + bh), s * 0.016f, s * 0.016f, p)
        }
        p.color = 0xFF8C8EA6.toInt()
        c.drawCircle(bx, s * 0.80f, s * 0.045f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.009f
        p.color = light
        c.drawCircle(bx, s * 0.80f, s * 0.045f, p)

        // disco (centro 0,43 · 0,60; radio 0,30), surcos, etiqueta y agujero
        val cx = s * 0.43f
        val cy = s * 0.60f
        val rr = s * 0.30f
        p.style = Paint.Style.FILL
        p.color = 0xFF0C0C10.toInt()
        c.drawCircle(cx, cy, rr, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.008f
        p.color = 0x2AFFFFFF
        for (f in floatArrayOf(0.88f, 0.76f, 0.64f)) c.drawCircle(cx, cy, rr * f, p)
        p.style = Paint.Style.FILL
        p.color = accent
        c.drawCircle(cx, cy, s * 0.085f, p)
        p.color = 0xFF2B2D3E.toInt()
        c.drawCircle(cx, cy, s * 0.02f, p)

        // brazo: de la base (arriba) cruza el disco hasta el cabezal, con la aguja sobre los surcos
        val px = s * 0.74f
        val py = s * 0.22f
        val ex = s * 0.55f
        val ey = s * 0.58f
        val tx = s * 0.505f
        val ty = s * 0.675f
        val o = s * 0.008f // desplazamiento de la sombra
        p.strokeCap = Paint.Cap.ROUND
        p.style = Paint.Style.STROKE
        p.color = 0x66000000
        p.strokeWidth = s * 0.032f
        c.drawLine(px + o, py + o, ex + o, ey + o, p)
        p.strokeWidth = s * 0.052f
        c.drawLine(ex + o, ey + o, tx + o, ty + o, p)
        p.color = 0xFFEDEDF4.toInt()
        p.strokeWidth = s * 0.03f
        c.drawLine(px, py, ex, ey, p)
        p.color = 0xFFD8D8E2.toInt()
        p.strokeWidth = s * 0.052f
        c.drawLine(ex, ey, tx, ty, p)
        p.style = Paint.Style.FILL
        p.color = 0xFF1A1A22.toInt()
        c.drawCircle(tx, ty, s * 0.013f, p)
        // base giratoria
        p.color = 0xFFDCDCE6.toInt()
        c.drawCircle(px, py, s * 0.055f, p)
        p.color = 0xFF5D5D6B.toInt()
        c.drawCircle(px, py, s * 0.023f, p)
        return bmp
    }

    /** Un CD, para las canciones sin caratula. */
    fun placeholder(context: Context, size: Int): Bitmap =
        ContextCompat.getDrawable(context, R.drawable.ic_cover_placeholder)!!.toBitmap(size, size)
}

/** Memoria de caratulas pequenas para las listas (varias canciones de un disco comparten la misma). */
object ArtCache {
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val without = HashSet<String>()

    fun keyOf(track: Track, px: Int) = (if (track.albumId > 0) "a${track.albumId}" else "t${track.id}") + "_$px"

    fun peek(key: String): Bitmap? = synchronized(this) { cache.get(key) }
    fun knownMissing(key: String): Boolean = synchronized(this) { key in without }

    fun load(context: Context, key: String, trackId: Long, px: Int): Bitmap? {
        peek(key)?.let { return it }
        if (knownMissing(key)) return null
        val bmp = ArtLoader.load(context, trackId, px)
        synchronized(this) { if (bmp != null) cache.put(key, bmp) else without += key }
        return bmp
    }
}

/**
 * Sirve las caratulas por content:// (solo lectura). La notificacion, el Bluetooth del coche y
 * Android Auto no pueden leer tu biblioteca, pero si pedirnos esta imagen.
 * Direccion: content://<paquete>.art/v<revision>/<idDeAlbum>/<idDeCancion>
 */
class ArtProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = "image/jpeg"

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = context ?: throw FileNotFoundException()
        if (mode != "r") throw FileNotFoundException("solo lectura")
        val seg = uri.pathSegments
        // /<revision>/<idDeAlbum>/<idDeCancion>; la revision solo sirve para que Android Auto y el coche no reutilicen
        // imagenes antiguas guardadas por su direccion. (Tambien se acepta el formato antiguo de dos partes.)
        if (seg.size != 3 && seg.size != 2) throw FileNotFoundException()
        val albumId = seg[seg.size - 2].toLongOrNull() ?: throw FileNotFoundException()
        val trackId = seg[seg.size - 1].toLongOrNull() ?: throw FileNotFoundException()
        // «art2»: carpeta nueva; la antigua «art» guardaba también el CD viejo de las canciones sin carátula.
        File(ctx.cacheDir, "art").takeIf { it.exists() }?.deleteRecursively()
        val dir = File(ctx.cacheDir, "art2").apply { mkdirs() }
        val file = File(dir, if (albumId > 0) "a$albumId.jpg" else "t$trackId.jpg")
        if (!file.exists() || file.length() == 0L) {
            val real = ArtLoader.load(ctx, trackId, 512)
            if (real == null) {
                // Sin carátula: se sirve el dibujo por defecto (un solo archivo para todas, versionado por si cambia el dibujo).
                val ph = File(dir, "sin_caratula_$PLACEHOLDER_REV.jpg")
                if (!ph.exists() || ph.length() == 0L) {
                    val tmp = File(dir, ph.name + ".tmp")
                    tmp.outputStream().use { ArtLoader.placeholder(ctx, 512).compress(Bitmap.CompressFormat.JPEG, 90, it) }
                    tmp.renameTo(ph)
                }
                return ParcelFileDescriptor.open(ph, ParcelFileDescriptor.MODE_READ_ONLY)
            }
            val tmp = File(dir, file.name + ".tmp")
            tmp.outputStream().use { real.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            tmp.renameTo(file)
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        /** Súbelo cuando cambie el dibujo por defecto (ic_cover_placeholder.xml) para que no se sirva el viejo. */
        private const val PLACEHOLDER_REV = 3

        fun uriFor(context: Context, track: Track): Uri =
            Uri.parse("content://${context.packageName}.art/v$PLACEHOLDER_REV/${track.albumId}/${track.id}")
    }
}
