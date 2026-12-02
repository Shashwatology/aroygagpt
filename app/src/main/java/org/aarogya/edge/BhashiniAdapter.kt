package org.aarogya.edge

/**
 * Interfaces and offline-safe adapters for multilingual translation and optional BHASHINI integration.
 *
 * The offline APK strips INTERNET and ACCESS_NETWORK_STATE permissions, so [BhashiniOnlineAdapter]
 * always reports [ProviderState.OFFLINE_DISABLED] or [ProviderState.UNCONFIGURED] unless packaged
 * into a separate network-enabled flavor with explicit user consent and runtime credentials.
 */
enum class ProviderState { READY, UNCONFIGURED, OFFLINE_DISABLED }

data class ProviderCapability(
    val id: String,
    val displayName: String,
    val onlineOnly: Boolean,
    val state: ProviderState,
    val supportedLanguages: Set<Lang>,
    val note: String,
)

interface TranslationProvider {
    fun status(): ProviderCapability
    fun translate(text: String, source: Lang, target: Lang): String?
}

/**
 * Honest offline baseline: serves curated multilingual medical cards in English, Hindi, and Marathi
 * without claiming arbitrary machine translation until IndicTrans2 checkpoints are ported and verified.
 */
class CuratedMultilingualProvider : TranslationProvider {
    override fun status() = ProviderCapability(
        id = "curated-multilingual",
        displayName = "Curated EN / HI / MR Library",
        onlineOnly = false,
        state = ProviderState.READY,
        supportedLanguages = setOf(Lang.EN, Lang.HI, Lang.MR),
        note = "Verified local topic cards; preserves medicine names, units, and printed lab ranges.",
    )

    override fun translate(text: String, source: Lang, target: Lang): String? =
        if (source == target) text else null
}

/**
 * Optional online BHASHINI ULCA pipeline adapter contract (ASR / NMT / TTS).
 * Never invoked in the mandatory offline path and stores no embedded API keys.
 */
class BhashiniOnlineAdapter(
    private val hasNetworkPermission: Boolean = false,
    private val userId: String? = null,
    private val ulcaApiKey: String? = null,
) : TranslationProvider {
    override fun status(): ProviderCapability {
        val state = when {
            !hasNetworkPermission -> ProviderState.OFFLINE_DISABLED
            userId.isNullOrBlank() || ulcaApiKey.isNullOrBlank() -> ProviderState.UNCONFIGURED
            else -> ProviderState.READY
        }
        return ProviderCapability(
            id = "bhashini-online",
            displayName = "BHASHINI (Optional Online)",
            onlineOnly = true,
            state = state,
            supportedLanguages = setOf(Lang.EN, Lang.HI, Lang.MR),
            note = "Requires explicit user consent, BHASHINI credentials, and an online build flavor.",
        )
    }

    override fun translate(text: String, source: Lang, target: Lang): String? = null
}

/**
 * Reference descriptor for future on-device IndicTrans2 distilled translation integration.
 */
object IndicTrans2Spec {
    const val EN_TO_INDIC = "ai4bharat/indictrans2-en-indic-dist-200M"
    const val INDIC_TO_EN = "ai4bharat/indictrans2-indic-en-dist-200M"
    const val VERIFIED_ON_ANDROID = false
}
