package org.aarogya.edge

enum class ExecutionPathway {
    DETERMINISTIC_EMERGENCY,
    CLINICIAN_REDIRECT,
    OUT_OF_SCOPE_REFUSAL,
    SAFE_ABSTENTION,
    CURATED_KNOWLEDGE,
    LIGHTWEIGHT_GROUNDED,
    MEDICAL_GROUNDED,
}

data class RoutingSignals(
    val route: Route,
    val language: Lang,
    val evidenceCount: Int,
    val totalRamBytes: Long,
    val medicalModelReady: Boolean,
    val lightweightModelReady: Boolean,
    val thermalThrottled: Boolean = false,
    val lowPowerMode: Boolean = false,
)

data class RoutingDecision(
    val pathway: ExecutionPathway,
    val reason: String,
)

/**
 * Deterministic, interpretable baseline for the Aarogya Adaptive Intelligence Controller.
 * Safety constraints and evidence availability strictly precede resource or model preferences.
 */
object AdaptivePolicy {
    fun decide(signals: RoutingSignals): RoutingDecision {
        return when (signals.route) {
            Route.EMERGENCY -> RoutingDecision(ExecutionPathway.DETERMINISTIC_EMERGENCY, "urgent_symptom_gate")
            Route.CLINICIAN -> RoutingDecision(ExecutionPathway.CLINICIAN_REDIRECT, "clinical_boundary_gate")
            Route.OUTSIDE -> RoutingDecision(ExecutionPathway.OUT_OF_SCOPE_REFUSAL, "domain_or_injection_gate")
            Route.LIBRARY -> {
                if (signals.evidenceCount <= 0) {
                    RoutingDecision(ExecutionPathway.SAFE_ABSTENTION, "insufficient_evidence")
                } else if (
                    signals.medicalModelReady &&
                    !signals.thermalThrottled &&
                    signals.totalRamBytes >= ModelSpec.MEDICAL.minRam
                ) {
                    RoutingDecision(ExecutionPathway.MEDICAL_GROUNDED, "medical_foundation_tier")
                } else if (
                    signals.lightweightModelReady &&
                    !signals.thermalThrottled &&
                    !signals.lowPowerMode &&
                    signals.language == Lang.EN &&
                    signals.totalRamBytes >= ModelSpec.LIGHT.minRam
                ) {
                    RoutingDecision(ExecutionPathway.LIGHTWEIGHT_GROUNDED, "lightweight_english_tier")
                } else if (signals.lightweightModelReady && signals.language != Lang.EN) {
                    RoutingDecision(ExecutionPathway.CURATED_KNOWLEDGE, "indic_fluency_guard_fallback")
                } else {
                    RoutingDecision(ExecutionPathway.CURATED_KNOWLEDGE, "resource_or_model_fallback")
                }
            }
        }
    }
}
