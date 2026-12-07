package org.aarogya.edge

import org.junit.Assert.*
import org.junit.Test

class AdaptivePolicyTest {
    @Test fun safetyOverridesHighMemoryAndReadyMedicalModel() {
        val decision = AdaptivePolicy.decide(
            RoutingSignals(
                route = Route.EMERGENCY,
                language = Lang.HI,
                evidenceCount = 3,
                totalRamBytes = 16_000_000_000L,
                medicalModelReady = true,
                lightweightModelReady = true,
            )
        )
        assertEquals(ExecutionPathway.DETERMINISTIC_EMERGENCY, decision.pathway)
    }

    @Test fun abstainsWhenNoEvidenceRetrievedEvenWithModelReady() {
        val decision = AdaptivePolicy.decide(
            RoutingSignals(
                route = Route.LIBRARY,
                language = Lang.EN,
                evidenceCount = 0,
                totalRamBytes = 16_000_000_000L,
                medicalModelReady = true,
                lightweightModelReady = true,
            )
        )
        assertEquals(ExecutionPathway.SAFE_ABSTENTION, decision.pathway)
    }

    @Test fun routesIndicLightweightQueriesToCuratedKnowledge() {
        val hiDecision = AdaptivePolicy.decide(
            RoutingSignals(
                route = Route.LIBRARY,
                language = Lang.HI,
                evidenceCount = 2,
                totalRamBytes = 8_000_000_000L,
                medicalModelReady = false,
                lightweightModelReady = true,
            )
        )
        assertEquals(ExecutionPathway.CURATED_KNOWLEDGE, hiDecision.pathway)
        assertEquals("indic_fluency_guard_fallback", hiDecision.reason)

        val enDecision = AdaptivePolicy.decide(
            RoutingSignals(
                route = Route.LIBRARY,
                language = Lang.EN,
                evidenceCount = 2,
                totalRamBytes = 8_000_000_000L,
                medicalModelReady = false,
                lightweightModelReady = true,
            )
        )
        assertEquals(ExecutionPathway.LIGHTWEIGHT_GROUNDED, enDecision.pathway)
    }

    @Test fun thermalThrottlingFallsBackToCuratedKnowledge() {
        val decision = AdaptivePolicy.decide(
            RoutingSignals(
                route = Route.LIBRARY,
                language = Lang.EN,
                evidenceCount = 2,
                totalRamBytes = 16_000_000_000L,
                medicalModelReady = true,
                lightweightModelReady = true,
                thermalThrottled = true,
            )
        )
        assertEquals(ExecutionPathway.CURATED_KNOWLEDGE, decision.pathway)
    }
}
