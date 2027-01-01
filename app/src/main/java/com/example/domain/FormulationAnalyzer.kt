package com.example.domain

import com.example.data.FormulationAnalysis
import com.example.data.Medicine
import com.example.data.SafetyStatus
import com.example.data.roundToOneDecimal
import kotlin.math.abs

object FormulationAnalyzer {

    /**
     * Evaluates a custom tablet formulation against Indian Pharmacopoeia (IP) reference
     * single-dose thresholds and pharmaceutical excipient percentage ranges.
     */
    fun analyze(
        medicine: Medicine,
        apiMg: Double,
        binderMg: Double,
        diluentMg: Double,
        disintegrantMg: Double,
        lubricantMg: Double
    ): FormulationAnalysis {
        val total = (apiMg + binderMg + diluentMg + disintegrantMg + lubricantMg).roundToOneDecimal()
        val safeTotal = if (total <= 0.0) 1.0 else total

        val binderPct = (binderMg / safeTotal * 100.0).roundToOneDecimal()
        val diluentPct = (diluentMg / safeTotal * 100.0).roundToOneDecimal()
        val disintegrantPct = (disintegrantMg / safeTotal * 100.0).roundToOneDecimal()
        val lubricantPct = (lubricantMg / safeTotal * 100.0).roundToOneDecimal()

        val binderSpec = medicine.excipientSpec("Binder")
        val diluentSpec = medicine.excipientSpec("Diluent")
        val disSpec = medicine.excipientSpec("Disintegrant")
        val lubSpec = medicine.excipientSpec("Lubricant")

        val findings = mutableListOf<String>()
        val recommendations = mutableListOf<String>()

        var hasOverdose = false
        var hasSubTherapeuticOrFailure = false

        // 1. Evaluate API Dose vs IP Single-Dose & Toxic Limits
        when {
            apiMg >= medicine.toxicLimitMg -> {
                hasOverdose = true
                findings.add("CRITICAL TOXICITY: ${apiMg.roundToOneDecimal()} mg reaches/exceeds the toxic threshold (${medicine.toxicLimitMg.roundToOneDecimal()} mg).")
                findings.add("Clinical risk: ${medicine.precautions}")
                recommendations.add("Immediately reduce API dose below ${medicine.maxSafeSingleDoseMg.roundToOneDecimal()} mg for safe adult single dosing.")
            }
            apiMg > medicine.maxSafeSingleDoseMg -> {
                hasOverdose = true
                findings.add("OVERDOSE WARNING: ${apiMg.roundToOneDecimal()} mg exceeds max safe single adult dose (${medicine.maxSafeSingleDoseMg.roundToOneDecimal()} mg).")
                findings.add("Risk note: ${medicine.precautions}")
                recommendations.add("Adjust ${medicine.saltName} strength into the safe range (${medicine.minEffectiveDoseMg.roundToOneDecimal()}–${medicine.maxSafeSingleDoseMg.roundToOneDecimal()} mg).")
            }
            apiMg < medicine.minEffectiveDoseMg -> {
                hasSubTherapeuticOrFailure = true
                findings.add("Sub-therapeutic API: ${apiMg.roundToOneDecimal()} mg is below minimum effective dose (${medicine.minEffectiveDoseMg.roundToOneDecimal()} mg). Patient will receive inadequate relief.")
                recommendations.add("Increase API dose to at least ${medicine.minEffectiveDoseMg.roundToOneDecimal()} mg.")
            }
            else -> {
                findings.add("API dose (${apiMg.roundToOneDecimal()} mg) sits safely within the IP therapeutic window (${medicine.minEffectiveDoseMg.roundToOneDecimal()}–${medicine.maxSafeSingleDoseMg.roundToOneDecimal()} mg).")
            }
        }

        // 2. Evaluate Total Tablet Mass
        if (total < 60.0) {
            hasSubTherapeuticOrFailure = true
            findings.add("Tablet weight (${total} mg) is too small to compress reliably on standard rotary punches.")
            recommendations.add("Add diluent to bring total tablet weight to at least 120 mg.")
        } else if (total > 1800.0) {
            hasSubTherapeuticOrFailure = true
            findings.add("Tablet weight (${total} mg) is excessively bulky and difficult to swallow.")
            recommendations.add("Trim excess diluent or API to stay under 1600 mg per unit tablet.")
        }

        // 3. Evaluate Binder % (Hardness / Friability)
        val bMin = binderSpec?.minPercent ?: 1.5
        val bMax = binderSpec?.maxPercent ?: 12.0
        when {
            binderPct < bMin -> {
                hasSubTherapeuticOrFailure = true
                findings.add("Low binder ($binderPct% vs min $bMin%): tablet is weak, friable, and likely to crumble or cap during ejection.")
                recommendations.add("Increase ${binderSpec?.name ?: "binder"} toward ${binderSpec?.standardPercent ?: 4.0}% of total weight.")
            }
            binderPct > bMax -> {
                hasSubTherapeuticOrFailure = true
                findings.add("Excess binder ($binderPct% vs max $bMax%): tablet becomes overly hard, delaying disintegration and drug release.")
                recommendations.add("Reduce binder below $bMax% to preserve dissolution speed.")
            }
            else -> {
                findings.add("Binder ratio ($binderPct%) supports strong granule cohesion and low friability.")
            }
        }

        // 4. Evaluate Disintegrant %
        val dMin = disSpec?.minPercent ?: 1.5
        val dMax = disSpec?.maxPercent ?: 8.0
        when {
            disintegrantPct < dMin -> {
                hasSubTherapeuticOrFailure = true
                findings.add("Insufficient disintegrant ($disintegrantPct% vs min $dMin%): tablet may fail IP 15-minute disintegration test.")
                recommendations.add("Raise ${disSpec?.name ?: "disintegrant"} to ${disSpec?.standardPercent ?: 4.0}%.")
            }
            disintegrantPct > dMax -> {
                hasSubTherapeuticOrFailure = true
                findings.add("High disintegrant ($disintegrantPct% vs max $dMax%): hygroscopic swelling can soften tablets during storage.")
                recommendations.add("Lower disintegrant below $dMax%.")
            }
            else -> {
                findings.add("Disintegrant ratio ($disintegrantPct%) predicts prompt breakup in gastric fluid.")
            }
        }

        // 5. Evaluate Lubricant %
        val lMin = lubSpec?.minPercent ?: 0.4
        val lMax = lubSpec?.maxPercent ?: 2.5
        when {
            lubricantPct < lMin -> {
                hasSubTherapeuticOrFailure = true
                findings.add("Low lubricant ($lubricantPct% vs min $lMin%): powder will stick/pick onto punch faces and score the die wall.")
                recommendations.add("Increase ${lubSpec?.name ?: "lubricant"} to ${lubSpec?.standardPercent ?: 1.0}%.")
            }
            lubricantPct > lMax -> {
                hasSubTherapeuticOrFailure = true
                findings.add("Excess hydrophobic lubricant ($lubricantPct% vs max $lMax%): coats granules, weakens bonds, and drastically slows drug dissolution.")
                recommendations.add("Keep lubricant strictly between $lMin% and $lMax%.")
            }
            else -> {
                findings.add("Lubricant ratio ($lubricantPct%) gives clean punch ejection without impairing wetting.")
            }
        }

        // 6. Soft informational check on Diluent %
        if (diluentSpec != null && (diluentPct < diluentSpec.minPercent || diluentPct > diluentSpec.maxPercent)) {
            val note = if (diluentPct < diluentSpec.minPercent) {
                "Diluent ($diluentPct%) is slightly below standard (${diluentSpec.minPercent}%–${diluentSpec.maxPercent}%)."
            } else {
                "Diluent ($diluentPct%) is slightly above standard (${diluentSpec.minPercent}%–${diluentSpec.maxPercent}%)."
            }
            findings.add(note)
        }

        // Compute realistic physical QC estimates
        val binderStd = binderSpec?.standardPercent ?: 4.0
        val disStd = disSpec?.standardPercent ?: 4.0
        val lubStd = lubSpec?.standardPercent ?: 1.0

        val estimatedHardness = (
            medicine.hardnessTargetKgCm2 +
                (binderPct - binderStd) * 0.65 -
                (lubricantPct - lubStd) * 0.9
            ).coerceIn(1.5, 14.0).roundToOneDecimal()

        val estimatedDisintegration = (
            medicine.disintegrationTargetMin +
                (binderPct - binderStd) * 1.4 -
                (disintegrantPct - disStd) * 1.8 +
                (lubricantPct - lubStd) * 3.5
            ).coerceIn(2.0, 45.0).roundToOneDecimal()

        val status = when {
            hasOverdose -> SafetyStatus.OVERDOSE
            hasSubTherapeuticOrFailure -> SafetyStatus.SUB_THERAPEUTIC
            else -> SafetyStatus.SAFE
        }

        val headline = when (status) {
            SafetyStatus.SAFE -> "Verified Safe & Effective Formulation"
            SafetyStatus.OVERDOSE -> if (apiMg >= medicine.toxicLimitMg) {
                "Critical Toxicity Alert — Unsafe Dose"
            } else {
                "Overdose Alert — Exceeds Single-Dose Limit"
            }
            SafetyStatus.SUB_THERAPEUTIC -> "Formulation Warning — Sub-Therapeutic or Weak Tablet"
        }

        val summary = when (status) {
            SafetyStatus.SAFE ->
                "All API dosing and excipient ratios meet IP academic standards. Therapeutic use: ${medicine.therapeuticUses}"
            SafetyStatus.OVERDOSE ->
                "This tablet exceeds safe single-dose limits for ${medicine.saltName}. Lab PDF approval is blocked until the API dose is corrected."
            SafetyStatus.SUB_THERAPEUTIC ->
                "The tablet may fail to deliver therapeutic effect or exhibit physical defects (crumbling, sticking, slow disintegration)."
        }

        return FormulationAnalysis(
            status = status,
            headline = headline,
            summary = summary,
            findings = findings,
            recommendations = if (recommendations.isEmpty()) {
                listOf("Ready to generate your College Lab Approval PDF sheet for supervised practical work.")
            } else recommendations,
            estimatedDisintegrationMin = estimatedDisintegration,
            estimatedHardnessKgCm2 = estimatedHardness,
            apiMg = apiMg.roundToOneDecimal(),
            binderMg = binderMg.roundToOneDecimal(),
            diluentMg = diluentMg.roundToOneDecimal(),
            disintegrantMg = disintegrantMg.roundToOneDecimal(),
            lubricantMg = lubricantMg.roundToOneDecimal(),
            totalWeightMg = total,
            pdfAllowed = status == SafetyStatus.SAFE
        )
    }

    /**
     * Evaluates a single ingredient weighing accuracy inside Guided Practical Simulator.
     * Tolerance: within ±3% of target (or ±0.5 mg minimum for tiny lubricants).
     */
    fun weighingStatus(currentMg: Double, targetMg: Double): WeighingState {
        if (targetMg <= 0.0) return WeighingState.UNDERFILLED
        val tolerance = maxOf(0.5, targetMg * 0.03)
        return when {
            abs(currentMg - targetMg) <= tolerance -> WeighingState.EXACT
            currentMg < targetMg - tolerance -> WeighingState.UNDERFILLED
            else -> WeighingState.OVERFILLED
        }
    }
}

enum class WeighingState(val label: String) {
    UNDERFILLED("Underfilled"),
    EXACT("Exact Target"),
    OVERFILLED("Overfilled")
}
