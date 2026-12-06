package app.estanna.android

import android.app.ActivityManager
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.StatFs
import app.estanna.core.device.AiTier
import app.estanna.core.device.DevicePolicy
import app.estanna.core.device.DeviceSpecs
import app.estanna.ui.ModelStatus
import java.io.File

/**
 * Handles the OPTIONAL model download. The app works fully without it (rules layer).
 *
 * v0.1 uses the system DownloadManager (resumable, shows a notification, survives app kill).
 * For the Play Store build, consider "Play for On-device AI" delivery instead.
 */
class ModelManager(private val context: Context) {

    val modelFile: File = File(context.getExternalFilesDir("models"), MODEL_FILE_NAME)

    fun deviceSpecs(): DeviceSpecs {
        val am = context.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        val stat = StatFs((context.getExternalFilesDir(null) ?: context.filesDir).absolutePath)
        return DeviceSpecs(
            totalRamMb = mem.totalMem / (1024 * 1024),
            freeStorageMb = stat.availableBytes / (1024 * 1024),
            isLowRamDevice = am.isLowRamDevice,
        )
    }

    fun status(): ModelStatus = when {
        modelFile.exists() && modelFile.length() > 0 -> ModelStatus.Ready
        DevicePolicy.tierFor(deviceSpecs()) == AiTier.RULES_ONLY -> ModelStatus.DeviceNotSupported
        else -> ModelStatus.NotDownloaded
    }

    /** Starts the download. Returns false if there isn't enough storage. */
    fun startDownload(): Boolean {
        if (!DevicePolicy.hasSpaceForModel(deviceSpecs())) return false
        val request = DownloadManager.Request(Uri.parse(MODEL_URL))
            .setTitle("استنّى – الشرح الذكي")
            .setDescription("بيتنزل مرة واحدة بس")
            .setAllowedOverMetered(false)          // Wi-Fi only by default: respect users' data plans
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationUri(Uri.fromFile(modelFile))
        context.getSystemService(DownloadManager::class.java).enqueue(request)
        return true
    }

    companion object {
        const val MODEL_FILE_NAME = "gemma-4-E2B-it.litertlm"

        /*
         * TODO: verify before first run. Open the model page on Hugging Face
         * (huggingface.co/litert-community/gemma-4-E2B-it-litert-lm), accept the license if asked,
         * and copy the "download" link of the .litertlm file. Better long-term: host your own
         * copy (GitHub Release / your CDN) so a repo rename doesn't break installed apps,
         * and verify a SHA-256 after download.
         */
        const val MODEL_URL =
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"
    }
}
