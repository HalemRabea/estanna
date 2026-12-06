package app.estanna.core.device

/** Facts about the phone, measured by the platform layer (Android/iOS) and passed in. */
data class DeviceSpecs(
    val totalRamMb: Long,
    val freeStorageMb: Long,
    val isLowRamDevice: Boolean = false,
)

enum class AiTier {
    /** Rules only. Every phone. */
    RULES_ONLY,
    /** Phone can run the local LLM (Gemma E2B) if the user downloads it. */
    LOCAL_LLM_CAPABLE,
}

/**
 * Decides whether to OFFER the optional model download.
 * Thresholds are conservative starting points — tune them with real measurements
 * on budget phones (that measurement is great content for your README/blog).
 */
object DevicePolicy {
    const val MIN_RAM_MB = 6_000L          // E2B active memory ~1.5GB, but the OS + app need headroom
    const val MODEL_SIZE_MB = 2_700L       // gemma-4-E2B-it.litertlm is ~2.6 GB
    const val STORAGE_HEADROOM_MB = 1_000L

    fun tierFor(specs: DeviceSpecs): AiTier =
        if (!specs.isLowRamDevice && specs.totalRamMb >= MIN_RAM_MB) AiTier.LOCAL_LLM_CAPABLE
        else AiTier.RULES_ONLY

    fun hasSpaceForModel(specs: DeviceSpecs): Boolean =
        specs.freeStorageMb >= MODEL_SIZE_MB + STORAGE_HEADROOM_MB
}
