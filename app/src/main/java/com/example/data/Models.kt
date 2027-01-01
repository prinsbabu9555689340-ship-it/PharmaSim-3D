package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.max
import kotlin.math.roundToInt

enum class PharmacyCourse(val label: String, val years: List<String>) {
    D_PHARMA("D.Pharma", listOf("1st Year", "2nd Year")),
    B_PHARMA("B.Pharma", listOf("1st Year", "2nd Year", "3rd Year", "4th Year")),
    M_PHARMA("M.Pharma", listOf("1st Year", "2nd Year"));

    companion object {
        fun fromLabel(label: String): PharmacyCourse =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: B_PHARMA
    }
}

data class ExcipientSpec(
    val role: String,
    val name: String,
    val standardPercent: Double,
    val minPercent: Double,
    val maxPercent: Double,
    val colorHex: String,
    val description: String
)

data class Medicine(
    val id: String,
    val brandExample: String,
    val saltName: String,
    val category: String,
    val availableStrengths: List<Int>,
    val manufacturingMethod: String,
    val excipients: List<ExcipientSpec>,
    val minEffectiveDoseMg: Double,
    val maxSafeSingleDoseMg: Double,
    val toxicLimitMg: Double,
    val disintegrationTargetMin: Double,
    val hardnessTargetKgCm2: Double,
    val therapeuticUses: String,
    val precautions: String
) {
    /**
     * Calculates an exact mass-balanced tablet recipe (in mg) for the given API strength.
     * Small-dose drugs (e.g. Amlodipine 5mg, Cetirizine 10mg) are bulked up with Diluent to
     * at least 120 mg total tablet weight so the resulting tablet is physically swallowable.
     */
    fun calculateTargetRecipe(strengthMg: Int): FormulationRecipe {
        val excipientPercentSum = excipients.sumOf { it.standardPercent }.coerceIn(5.0, 96.0)
        val theoreticalTotal = strengthMg / (1.0 - excipientPercentSum / 100.0)
        val totalWeight = max(theoreticalTotal, 120.0).roundToOneDecimal()

        var binderMg = 0.0
        var diluentMg = 0.0
        var disintegrantMg = 0.0
        var lubricantMg = 0.0

        excipients.forEach { spec ->
            val raw = (totalWeight * spec.standardPercent / 100.0).roundToOneDecimal()
            when (spec.role.lowercase()) {
                "binder" -> binderMg = raw
                "diluent" -> diluentMg = raw
                "disintegrant" -> disintegrantMg = raw
                "lubricant" -> lubricantMg = raw
            }
        }

        // Balance Diluent so the exact sum matches target totalWeight cleanly
        val currentWithoutDiluent = strengthMg + binderMg + disintegrantMg + lubricantMg
        if (totalWeight > currentWithoutDiluent) {
            diluentMg = (totalWeight - currentWithoutDiluent).roundToOneDecimal()
        }
        val balancedTotal = (strengthMg + binderMg + diluentMg + disintegrantMg + lubricantMg).roundToOneDecimal()

        return FormulationRecipe(
            medicine = this,
            apiMg = strengthMg.toDouble(),
            binderMg = binderMg,
            diluentMg = diluentMg,
            disintegrantMg = disintegrantMg,
            lubricantMg = lubricantMg,
            totalWeightMg = balancedTotal
        )
    }

    fun excipientSpec(role: String): ExcipientSpec? =
        excipients.firstOrNull { it.role.equals(role, ignoreCase = true) }
}

data class FormulationRecipe(
    val medicine: Medicine,
    val apiMg: Double,
    val binderMg: Double,
    val diluentMg: Double,
    val disintegrantMg: Double,
    val lubricantMg: Double,
    val totalWeightMg: Double
) {
    fun amountForRole(role: String): Double = when (role.lowercase()) {
        "api" -> apiMg
        "binder" -> binderMg
        "diluent" -> diluentMg
        "disintegrant" -> disintegrantMg
        "lubricant" -> lubricantMg
        else -> 0.0
    }

    fun percentOfTotal(amountMg: Double): Double =
        if (totalWeightMg <= 0.0) 0.0 else ((amountMg / totalWeightMg) * 100.0).roundToOneDecimal()
}

enum class SafetyStatus(val label: String, val badgeText: String) {
    SAFE("SAFE", "Safe & Effective"),
    SUB_THERAPEUTIC("SUB_THERAPEUTIC", "Sub-Therapeutic / Failure"),
    OVERDOSE("OVERDOSE", "Overdose / Toxicity Alert")
}

data class FormulationAnalysis(
    val status: SafetyStatus,
    val headline: String,
    val summary: String,
    val findings: List<String>,
    val recommendations: List<String>,
    val estimatedDisintegrationMin: Double,
    val estimatedHardnessKgCm2: Double,
    val apiMg: Double,
    val binderMg: Double,
    val diluentMg: Double,
    val disintegrantMg: Double,
    val lubricantMg: Double,
    val totalWeightMg: Double,
    val pdfAllowed: Boolean
)

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val email: String = "",
    val collegeName: String = "",
    val rollNumber: String = "",
    val course: String = "B.Pharma",
    val year: String = "1st Year",
    val completedPracticals: List<String> = emptyList(),
    val sandboxUnlocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FormulationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val medicineId: String = "",
    val saltName: String = "",
    val brandExample: String = "",
    val strengthMg: Double = 0.0,
    val manufacturingMethod: String = "Wet Granulation",
    val mode: String = "GUIDED",
    val status: String = "SAFE",
    val totalWeightMg: Double = 0.0,
    val apiMg: Double = 0.0,
    val binderMg: Double = 0.0,
    val diluentMg: Double = 0.0,
    val disintegrantMg: Double = 0.0,
    val lubricantMg: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun Double.roundToOneDecimal(): Double = (this * 10.0).roundToInt() / 10.0
