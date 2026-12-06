package app.estanna.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.estanna.ai.AnalysisResult
import app.estanna.ai.ScamAnalyzer
import app.estanna.core.ScanInput
import app.estanna.core.Source
import app.estanna.core.VerdictLevel
import kotlinx.coroutines.launch

/**
 * Shared UI for Android and iOS.
 *
 * @param sharedText text received from the share sheet (null when opened normally)
 * @param sharedImagePath screenshot received from the share sheet
 * @param modelStatus shows the "download smart explanations" card; null hides it
 * @param elderMode bigger text everywhere
 */
@Composable
fun EstannaApp(
    analyzer: ScamAnalyzer,
    sharedText: String? = null,
    sharedImagePath: String? = null,
    modelStatus: ModelStatus? = null,
    onDownloadModel: () -> Unit = {},
    onShareResult: (String) -> Unit = {},
    elderMode: Boolean = false,
) {
    val scale = if (elderMode) 1.3f else 1f
    MaterialTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize()) {
                CheckScreen(analyzer, sharedText, sharedImagePath, modelStatus, onDownloadModel, onShareResult, scale)
            }
        }
    }
}

sealed interface ModelStatus {
    data object NotDownloaded : ModelStatus
    data class Downloading(val progress: Float) : ModelStatus
    data object Ready : ModelStatus
    data object DeviceNotSupported : ModelStatus
}

@Composable
private fun CheckScreen(
    analyzer: ScamAnalyzer,
    sharedText: String?,
    sharedImagePath: String?,
    modelStatus: ModelStatus?,
    onDownloadModel: () -> Unit,
    onShareResult: (String) -> Unit,
    scale: Float,
) {
    var text by remember { mutableStateOf(sharedText.orEmpty()) }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<AnalysisResult?>(null) }
    val scope = rememberCoroutineScope()

    fun runCheck() {
        if (text.isBlank() && sharedImagePath == null) return
        loading = true
        scope.launch {
            val source = when {
                sharedImagePath != null -> Source.SHARE_IMAGE
                sharedText != null -> Source.SHARE_TEXT
                else -> Source.PASTE
            }
            result = analyzer.analyze(ScanInput(text, source), sharedImagePath)
            loading = false
        }
    }

    // Opened from the share sheet → check immediately, no extra tap.
    LaunchedEffect(sharedText, sharedImagePath) {
        if (sharedText != null || sharedImagePath != null) runCheck()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("استنّى", fontSize = (32 * scale).sp, fontWeight = FontWeight.Bold)
        Text("اتأكد من أي رسالة قبل ما تحوّل أو تدوس على لينك", fontSize = (16 * scale).sp)

        OutlinedTextField(
            value = text,
            onValueChange = { text = it; result = null },
            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
            label = { Text("الصق الرسالة هنا", fontSize = (14 * scale).sp) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = (16 * scale).sp),
        )

        Button(
            onClick = ::runCheck,
            enabled = !loading && (text.isNotBlank() || sharedImagePath != null),
            modifier = Modifier.fillMaxWidth().heightIn(min = (52 * scale).dp),
        ) { Text("افحص الرسالة", fontSize = (18 * scale).sp) }

        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Spacer(Modifier.size(12.dp))
                Text("بنفحص على الموبايل بتاعك… مفيش حاجة بتطلع برّه", fontSize = (14 * scale).sp)
            }
        }

        result?.let { ResultCard(it, scale, onShareResult) }

        modelStatus?.let { ModelCard(it, onDownloadModel, scale) }

        Text(
            "🔒 كل الفحص بيتم على موبايلك. الرسايل مش بتتبعت لأي سيرفر.",
            fontSize = (12 * scale).sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResultCard(result: AnalysisResult, scale: Float, onShareResult: (String) -> Unit) {
    val (bg, fg) = when (result.level) {
        VerdictLevel.LIKELY_SCAM -> Color(0xFFFDE7E7) to Color(0xFFB3261E)
        VerdictLevel.SUSPICIOUS -> Color(0xFFFFF4DC) to Color(0xFF8A5A00)
        VerdictLevel.LOOKS_OK -> Color(0xFFE6F4EA) to Color(0xFF1E6B34)
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = bg),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(result.headline, color = fg, fontSize = (22 * scale).sp, fontWeight = FontWeight.Bold)

            if (result.reasons.isNotEmpty()) {
                Text("ليه؟", fontWeight = FontWeight.SemiBold, fontSize = (16 * scale).sp)
                result.reasons.forEach { r ->
                    Text("• ${r.text}", fontSize = (16 * scale).sp)
                    if (r.evidence.isNotBlank()) {
                        Text(
                            "«${r.evidence}»",
                            fontSize = (13 * scale).sp,
                            modifier = Modifier.background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Text("تعمل إيه دلوقتي؟", fontWeight = FontWeight.SemiBold, fontSize = (16 * scale).sp)
            result.actions.forEachIndexed { i, a -> Text("${i + 1}. $a", fontSize = (16 * scale).sp) }

            OutlinedButton(onClick = { onShareResult(shareText(result)) }) {
                Text("ابعت النتيجة لحد من العيلة", fontSize = (15 * scale).sp)
            }
            Text(
                if (result.usedLocalModel) "تم الشرح بالذكاء الاصطناعي على جهازك" else "فحص سريع بالقواعد",
                fontSize = (11 * scale).sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ModelCard(status: ModelStatus, onDownload: () -> Unit, scale: Float) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (status) {
                ModelStatus.NotDownloaded -> {
                    Text("الشرح الذكي (اختياري)", fontWeight = FontWeight.SemiBold, fontSize = (16 * scale).sp)
                    Text(
                        "بيقرا صور الشاشة ويشرح بالتفصيل. حجمه حوالي 2.6 جيجا، بيتنزل مرة واحدة ويشتغل من غير نت. يفضل على واي فاي.",
                        fontSize = (14 * scale).sp,
                    )
                    TextButton(onClick = onDownload) { Text("نزّل الشرح الذكي", fontSize = (15 * scale).sp) }
                }
                is ModelStatus.Downloading ->
                    Text("بيتنزل… ${(status.progress * 100).toInt()}%", fontSize = (14 * scale).sp)
                ModelStatus.Ready ->
                    Text("✓ الشرح الذكي شغال على جهازك", fontSize = (14 * scale).sp)
                ModelStatus.DeviceNotSupported ->
                    Text("الفحص السريع شغال. الشرح الذكي محتاج موبايل فيه رامات أكتر.", fontSize = (14 * scale).sp)
            }
        }
    }
}

private fun shareText(r: AnalysisResult): String = buildString {
    appendLine("فحصت رسالة بتطبيق استنّى:")
    appendLine(r.headline)
    r.reasons.forEach { appendLine("• ${it.text}") }
}
