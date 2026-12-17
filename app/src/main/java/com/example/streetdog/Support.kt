package com.example.streetdog

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.LruCache
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** 照顧者真實資料以 Android Keystore 的 AES-GCM 加密後才寫入資料庫，前台永不解密顯示（W1）。 */
object Crypto {
    private const val ALIAS = "streetdog_caretaker_key"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
        }.generateKey()
    }

    fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val body = c.doFinal(plain.toByteArray())
        return Base64.encodeToString(c.iv + body, Base64.NO_WRAP)
    }
}

object Fmt {
    fun date(ms: Long): String = SimpleDateFormat("yyyy/MM/dd", Locale.TAIWAN).format(Date(ms))
    fun dateTime(ms: Long): String = SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN).format(Date(ms))
}

fun Context.toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

/** 示範犬隻用程式繪製的插畫當照片；實際使用時由志工拍照取代。 */
object DogArt {
    private val colors = mapOf(
        "黑" to Color.rgb(46, 43, 42), "黃" to Color.rgb(217, 164, 65), "白" to Color.rgb(236, 228, 214),
        "棕" to Color.rgb(138, 90, 54), "花" to Color.rgb(201, 162, 122)
    )
    private val backgrounds = intArrayOf(
        Color.rgb(213, 234, 230), Color.rgb(251, 230, 211), Color.rgb(226, 232, 245), Color.rgb(236, 240, 214)
    )

    fun render(coat: String, angle: Int, seed: Int, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(backgrounds[seed % backgrounds.size])
        c.scale(size / 100f, size / 100f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val fur = colors[coat] ?: Color.GRAY
        val dark = if (coat == "黑") Color.rgb(20, 18, 18) else blend(fur, Color.rgb(60, 40, 25))
        if (angle == 0) front(c, p, fur, dark, coat, seed) else {
            if (angle == 2) c.scale(-1f, 1f, 50f, 50f)
            side(c, p, fur, dark, coat, seed)
        }
        return bmp
    }

    private fun blend(a: Int, b: Int) = Color.rgb(
        (Color.red(a) + Color.red(b)) / 2, (Color.green(a) + Color.green(b)) / 2, (Color.blue(a) + Color.blue(b)) / 2
    )

    private fun front(c: Canvas, p: Paint, fur: Int, dark: Int, coat: String, seed: Int) {
        p.color = dark
        if (seed % 2 == 0) {
            c.drawOval(RectF(16f, 26f, 36f, 66f), p)
            c.drawOval(RectF(64f, 26f, 84f, 66f), p)
        } else {
            c.drawPath(Path().apply { moveTo(22f, 44f); lineTo(25f, 12f); lineTo(45f, 28f); close() }, p)
            c.drawPath(Path().apply { moveTo(78f, 44f); lineTo(75f, 12f); lineTo(55f, 28f); close() }, p)
        }
        p.color = fur
        c.drawOval(RectF(24f, 22f, 76f, 78f), p)
        if (coat == "花") {
            p.color = Color.rgb(90, 62, 42)
            c.drawOval(RectF(25f + seed % 3 * 3, 26f, 50f, 54f), p)
        }
        p.color = if (coat == "黑") Color.rgb(112, 92, 76) else Color.rgb(245, 235, 220)
        c.drawOval(RectF(36f, 50f, 64f, 76f), p)
        p.color = if (coat == "黑") Color.WHITE else Color.rgb(35, 30, 28)
        c.drawCircle(40f, 44f, 3.6f, p)
        c.drawCircle(60f, 44f, 3.6f, p)
        p.color = Color.rgb(25, 22, 22)
        c.drawOval(RectF(45f, 53f, 55f, 61f), p)
        p.color = Color.rgb(217, 119, 43)
        c.drawRoundRect(RectF(33f, 80f, 67f, 87f), 3f, 3f, p)
        c.drawCircle(50f, 91f, 5f, p)
    }

    private fun side(c: Canvas, p: Paint, fur: Int, dark: Int, coat: String, seed: Int) {
        p.color = fur
        c.drawRoundRect(RectF(22f, 42f, 72f, 70f), 13f, 13f, p)
        p.strokeWidth = 7f
        p.strokeCap = Paint.Cap.ROUND
        p.color = fur
        c.drawLine(30f, 66f, 30f, 85f, p)
        c.drawLine(42f, 66f, 42f, 85f, p)
        c.drawLine(58f, 66f, 58f, 85f, p)
        c.drawLine(68f, 66f, 68f, 85f, p)
        p.strokeWidth = 6f
        c.drawLine(24f, 47f, 12f, if (seed % 2 == 0) 32f else 40f, p)
        c.drawCircle(76f, 36f, 16f, p)
        c.drawRoundRect(RectF(80f, 35f, 97f, 47f), 6f, 6f, p)
        if (coat == "花") {
            p.color = Color.rgb(90, 62, 42)
            c.drawOval(RectF(36f, 44f, 56f + seed % 4 * 2, 62f), p)
        }
        p.color = dark
        c.drawOval(RectF(62f, 22f, 75f, 48f), p)
        p.color = if (coat == "黑") Color.WHITE else Color.rgb(35, 30, 28)
        c.drawCircle(82f, 32f, 2.6f, p)
        p.color = Color.rgb(25, 22, 22)
        c.drawCircle(96f, 38f, 3.2f, p)
        p.color = Color.rgb(217, 119, 43)
        c.drawRoundRect(RectF(61f, 48f, 69f, 58f), 2f, 2f, p)
    }
}

object ImageStore {
    private val cache = LruCache<String, Bitmap>(40)

    fun load(uri: String, px: Int): Bitmap? {
        val key = "$uri@$px"
        cache.get(key)?.let { return it }
        val bmp = if (uri.startsWith("art:")) {
            val parts = uri.split(":")
            DogArt.render(parts[1], parts[2].toInt(), parts[3].toInt(), px)
        } else {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(uri, o)
            var sample = 1
            while (o.outWidth / (sample * 2) >= px && o.outHeight / (sample * 2) >= px) sample *= 2
            BitmapFactory.decodeFile(uri, BitmapFactory.Options().apply { inSampleSize = sample })
        }
        if (bmp != null) cache.put(key, bmp)
        return bmp
    }

    /** 重新編碼成 JPEG，順便移除 EXIF（GPS、裝置資訊），避免照片洩漏回報者身分。 */
    fun saveStripped(ctx: Context, src: File): String? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.path, o)
        var sample = 1
        while (o.outWidth / sample > 1600 || o.outHeight / sample > 1600) sample *= 2
        val bmp = BitmapFactory.decodeFile(src.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val dir = File(ctx.filesDir, "photos").apply { mkdirs() }
        val out = File(dir, UUID.randomUUID().toString() + ".jpg")
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        return out.path
    }
}

class PhotoCapture(private val f: Fragment, private val onDone: (String) -> Unit) {
    private var pending: File? = null

    private val take = f.registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val src = pending ?: return@registerForActivityResult
        if (ok) ImageStore.saveStripped(f.requireContext(), src)?.let(onDone)
        src.delete()
        pending = null
    }
    private val permission = f.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launch() else f.requireContext().toast("需要相機權限才能拍照")
    }

    fun capture() {
        val ctx = f.requireContext()
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) launch()
        else permission.launch(Manifest.permission.CAMERA)
    }

    private fun launch() {
        val ctx = f.requireContext()
        val dir = File(ctx.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, UUID.randomUUID().toString() + ".jpg")
        pending = file
        val uri: Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
        take.launch(uri)
    }
}

class VoiceMemo(private val f: Fragment, private val onChange: (recording: Boolean, path: String?) -> Unit) {
    private var recorder: MediaRecorder? = null
    private var file: File? = null

    private val permission = f.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else f.requireContext().toast("需要麥克風權限才能錄音")
    }

    val isRecording get() = recorder != null

    fun toggle() {
        if (isRecording) { stop(); return }
        val ctx = f.requireContext()
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun start() {
        val ctx = f.requireContext()
        val dir = File(ctx.filesDir, "voice").apply { mkdirs() }
        val out = File(dir, UUID.randomUUID().toString() + ".m4a")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setOutputFile(out.path)
            r.prepare()
            r.start()
            recorder = r
            file = out
            onChange(true, null)
        } catch (e: Exception) {
            r.release()
            out.delete()
            ctx.toast("目前無法錄音，請再試一次")
        }
    }

    fun stop() {
        val r = recorder ?: return
        recorder = null
        val ok = try { r.stop(); true } catch (e: RuntimeException) { false }
        r.release()
        val path = if (ok) file?.path else { file?.delete(); null }
        file = null
        onChange(false, path)
    }

    companion object {
        fun play(ctx: Context, path: String) {
            try {
                MediaPlayer().apply {
                    setDataSource(path)
                    setOnCompletionListener { it.release() }
                    prepare()
                    start()
                }
            } catch (e: Exception) {
                ctx.toast("語音檔無法播放")
            }
        }
    }
}
