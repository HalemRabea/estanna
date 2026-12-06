package app.estanna.android

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.estanna.ai.HybridScamAnalyzer
import app.estanna.ui.EstannaApp
import app.estanna.ui.ModelStatus
import java.io.File

/**
 * Entry points:
 *  - Launcher: paste a message.
 *  - Share sheet: share text (SMS/WhatsApp/Facebook) or a screenshot to Estanna.
 */
class MainActivity : ComponentActivity() {

    private lateinit var models: ModelManager
    private var modelStatus by mutableStateOf<ModelStatus>(ModelStatus.NotDownloaded)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        models = ModelManager(this)
        val analyzer = HybridScamAnalyzer(
            llm = LiteRtLmEngine(models.modelFile, cacheDir),
        )

        val (sharedText, sharedImagePath) = readShareIntent(intent)

        setContent {
            EstannaApp(
                analyzer = analyzer,
                sharedText = sharedText,
                sharedImagePath = sharedImagePath,
                modelStatus = modelStatus,
                onDownloadModel = {
                    if (models.startDownload()) modelStatus = ModelStatus.Downloading(0f)
                },
                onShareResult = ::shareResult,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // TODO: observe DownloadManager progress (query by id) instead of re-checking on resume.
        if (modelStatus !is ModelStatus.Downloading || models.modelFile.exists()) {
            modelStatus = models.status()
        }
    }

    private fun readShareIntent(intent: Intent?): Pair<String?, String?> {
        if (intent?.action != Intent.ACTION_SEND) return null to null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
        val imagePath = if (intent.type?.startsWith("image/") == true) {
            streamUri(intent)?.let(::copyToCache)
        } else null
        return text to imagePath
    }

    @Suppress("DEPRECATION")
    private fun streamUri(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else intent.getParcelableExtra(Intent.EXTRA_STREAM)

    /** The model needs a real file path; shared images arrive as content:// URIs. */
    private fun copyToCache(uri: Uri): String? = runCatching {
        val out = File(cacheDir, "shared_${System.currentTimeMillis()}.img")
        contentResolver.openInputStream(uri)!!.use { input -> out.outputStream().use(input::copyTo) }
        out.absolutePath
    }.getOrNull()

    private fun shareResult(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, null))
    }
}
