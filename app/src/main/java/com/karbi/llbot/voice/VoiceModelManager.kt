package com.karbi.llbot.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

sealed class VoiceDownloadState {
    data object NotDownloaded : VoiceDownloadState()
    data class Downloading(val percent: Int, val downloadedMb: Int, val totalMb: Int) : VoiceDownloadState()
    data object Extracting : VoiceDownloadState()
    data object Ready : VoiceDownloadState()
    data class Error(val message: String) : VoiceDownloadState()
}

class VoiceModelManager(private val context: Context) {

    companion object {
        const val PARADEE_ONNX_URL =
            "https://huggingface.co/sahilmahendrakar/Paradee-8M-v1.3/resolve/main/onnx/paradee_int8.onnx"
        const val PARADEE_CONFIG_URL =
            "https://huggingface.co/sahilmahendrakar/Paradee-8M-v1.3/resolve/main/config.json"
        const val PARADEE_CONFIG_ALT_URL =
            "https://huggingface.co/sahilmahendrakar/Paradee-8M-v1.3/resolve/main/onnx/config.json"
        const val MMS_ASM_ZIP_URL =
            "https://huggingface.co/medhi79/mms-tts-asm-int8-onnx/resolve/main/mms_tts_asm_int8_onnx.zip"
    }

    val paradeeDir = File(context.filesDir, "paradee")
    val mmsAsmDir = File(context.filesDir, "mms_asm")

    private val _paradeeState = MutableStateFlow<VoiceDownloadState>(
        if (isParadeeReady()) VoiceDownloadState.Ready else VoiceDownloadState.NotDownloaded
    )
    val paradeeState: StateFlow<VoiceDownloadState> = _paradeeState.asStateFlow()

    private val _mmsAsmState = MutableStateFlow<VoiceDownloadState>(
        if (isMmsAsmReady()) VoiceDownloadState.Ready else VoiceDownloadState.NotDownloaded
    )
    val mmsAsmState: StateFlow<VoiceDownloadState> = _mmsAsmState.asStateFlow()

    fun isParadeeReady(): Boolean {
        val onnx = File(paradeeDir, "paradee_int8.onnx")
        val cfg = File(paradeeDir, "config.json")
        return onnx.exists() && onnx.length() > 100_000L && cfg.exists() && cfg.length() > 100L
    }

    fun isMmsAsmReady(): Boolean {
        val onnx = File(mmsAsmDir, "mms_tts_asm_int8.onnx")
        val vocab = File(mmsAsmDir, "vocab.json")
        return onnx.exists() && onnx.length() > 100_000L && vocab.exists() && vocab.length() > 100L
    }

    suspend fun downloadParadee() {
        if (_paradeeState.value is VoiceDownloadState.Downloading) return
        withContext(Dispatchers.IO) {
            try {
                paradeeDir.mkdirs()
                val cfgOut = File(paradeeDir, "config.json")
                val onnxOut = File(paradeeDir, "paradee_int8.onnx")

                _paradeeState.value = VoiceDownloadState.Downloading(0, 0, 9)
                if (!downloadFile(PARADEE_CONFIG_URL, cfgOut, null)) {
                    if (!downloadFile(PARADEE_CONFIG_ALT_URL, cfgOut, null)) {
                        _paradeeState.value = VoiceDownloadState.Error("Failed to fetch Paradee config.json")
                        return@withContext
                    }
                }
                val ok = downloadFile(PARADEE_ONNX_URL, onnxOut) { pct, dlMb, totMb ->
                    _paradeeState.value = VoiceDownloadState.Downloading(pct, dlMb, totMb.coerceAtLeast(9))
                }
                _paradeeState.value = if (ok && isParadeeReady()) {
                    VoiceDownloadState.Ready
                } else {
                    VoiceDownloadState.Error("Paradee download incomplete")
                }
            } catch (e: Exception) {
                _paradeeState.value = VoiceDownloadState.Error(e.message ?: "Download failed")
            }
        }
    }

    suspend fun downloadMmsAsm() {
        if (_mmsAsmState.value is VoiceDownloadState.Downloading || _mmsAsmState.value is VoiceDownloadState.Extracting) return
        withContext(Dispatchers.IO) {
            val tmpZip = File(context.cacheDir, "mms_tts_asm_int8_onnx.zip.tmp")
            try {
                _mmsAsmState.value = VoiceDownloadState.Downloading(0, 0, 28)
                val ok = downloadFile(MMS_ASM_ZIP_URL, tmpZip) { pct, dlMb, totMb ->
                    _mmsAsmState.value = VoiceDownloadState.Downloading(pct, dlMb, totMb.coerceAtLeast(28))
                }
                if (!ok) {
                    tmpZip.delete()
                    _mmsAsmState.value = VoiceDownloadState.Error("Upload mms_tts_asm_int8_onnx.zip to HF first")
                    return@withContext
                }

                _mmsAsmState.value = VoiceDownloadState.Extracting
                if (mmsAsmDir.exists()) mmsAsmDir.deleteRecursively()
                mmsAsmDir.mkdirs()

                val buf = ByteArray(65_536)
                ZipInputStream(BufferedInputStream(FileInputStream(tmpZip), 65_536)).use { zis ->
                    var entry = zis.nextEntry
                    val canonicalRoot = mmsAsmDir.canonicalPath + File.separator
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val outFile = File(mmsAsmDir, File(entry.name).name)
                            if (outFile.canonicalPath.startsWith(canonicalRoot)) {
                                FileOutputStream(outFile).use { fos ->
                                    while (true) {
                                        val r = zis.read(buf)
                                        if (r == -1) break
                                        fos.write(buf, 0, r)
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                tmpZip.delete()
                _mmsAsmState.value = if (isMmsAsmReady()) {
                    VoiceDownloadState.Ready
                } else {
                    VoiceDownloadState.Error("Incomplete MMS-TTS files")
                }
            } catch (e: Exception) {
                tmpZip.delete()
                _mmsAsmState.value = VoiceDownloadState.Error(e.message ?: "Download failed")
            }
        }
    }

    fun deleteParadee() {
        runCatching { if (paradeeDir.exists()) paradeeDir.deleteRecursively() }
        _paradeeState.value = VoiceDownloadState.NotDownloaded
    }

    fun deleteMmsAsm() {
        runCatching { if (mmsAsmDir.exists()) mmsAsmDir.deleteRecursively() }
        _mmsAsmState.value = VoiceDownloadState.NotDownloaded
    }

    private fun downloadFile(
        urlStr: String,
        dest: File,
        onProgress: ((Int, Int, Int) -> Unit)?
    ): Boolean {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 60_000
        }
        if (conn.responseCode !in 200..299) return false
        val total = conn.contentLengthLong.takeIf { it > 0L } ?: 1L
        val totalMb = (total / 1_000_000L).toInt()
        val buf = ByteArray(65_536)
        var downloaded = 0L
        BufferedInputStream(conn.inputStream, 65_536).use { input ->
            FileOutputStream(dest).use { out ->
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    out.write(buf, 0, read)
                    downloaded += read
                    if (onProgress != null && total > 1L) {
                        val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                        onProgress(pct, (downloaded / 1_000_000L).toInt(), totalMb)
                    }
                }
            }
        }
        return true
    }
}
