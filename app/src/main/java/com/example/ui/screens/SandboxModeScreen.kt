package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FormulationAnalysis
import com.example.data.Medicine
import com.example.data.SafetyStatus
import com.example.data.roundToOneDecimal
import com.example.ui.SandboxInputState
import com.example.ui.components.roleColor
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabCrimson
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SandboxModeScreen(
    medicines: List<Medicine>,
    state: SandboxInputState,
    onSelectMedicine: (String) -> Unit,
    onUpdateValues: (
        apiMg: Double?,
        binderMg: Double?,
        diluentMg: Double?,
        disintegrantMg: Double?,
        lubricantMg: Double?
    ) -> Unit,
    onAnalyze: () -> Unit,
    onResetToSafe: () -> Unit,
    onExportPdf: (Medicine, FormulationAnalysis) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val medicine = medicines.firstOrNull { it.id == state.selectedMedicineId } ?: medicines.first()
    val totalWeight = (state.apiMg + state.binderMg + state.diluentMg + state.disintegrantMg + state.lubricantMg)
        .roundToOneDecimal()
        .coerceAtLeast(1.0)

    val apiSliderMax = (medicine.toxicLimitMg * 1.15).toFloat().coerceAtLeast(20f)
    val binderSliderMax = (totalWeight * 0.25).toFloat().coerceAtLeast(25f)
    val diluentSliderMax = (totalWeight * 0.95).toFloat().coerceAtLeast(120f)
    val disSliderMax = (totalWeight * 0.18).toFloat().coerceAtLeast(20f)
    val lubSliderMax = (totalWeight * 0.08).toFloat().coerceAtLeast(10f)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Make Your Own Tablet", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "R&D Sandbox · IP Dose Analyzer",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("sandbox_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = onResetToSafe,
                        modifier = Modifier.testTag("sandbox_reset_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset to safe reference formula")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Medicine selector strip
                item {
                    Text(
                        text = "Select Base Active Salt",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(medicines, key = { it.id }) { med ->
                            FilterChip(
                                selected = med.id == medicine.id,
                                onClick = { onSelectMedicine(med.id) },
                                label = { Text(med.saltName.substringBefore(" (")) },
                                modifier = Modifier.testTag("sandbox_med_${med.id}")
                            )
                        }
                    }
                }

                // Live Mass Balance Ratio Bar
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "LIVE FORMULATION WEIGHT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "$totalWeight mg",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(50))
                            ) {
                                val parts = listOf(
                                    state.apiMg to roleColor("api"),
                                    state.binderMg to roleColor("binder"),
                                    state.diluentMg to roleColor("diluent"),
                                    state.disintegrantMg to roleColor("disintegrant"),
                                    state.lubricantMg to roleColor("lubricant")
                                )
                                parts.forEach { (mg, color) ->
                                    val w = (mg / totalWeight).toFloat().coerceAtLeast(0.005f)
                                    Box(
                                        modifier = Modifier
                                            .weight(w)
                                            .fillMaxSize()
                                            .background(color)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "IP Adult Single-Dose Window: ${medicine.minEffectiveDoseMg.roundToOneDecimal()} – ${medicine.maxSafeSingleDoseMg.roundToOneDecimal()} mg  |  Toxic Limit: ${medicine.toxicLimitMg.roundToOneDecimal()} mg",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Sliders for API + 4 Excipients
                item {
                    SandboxSliderCard(
                        role = "API",
                        name = medicine.saltName,
                        valueMg = state.apiMg,
                        totalWeightMg = totalWeight,
                        maxRange = apiSliderMax,
                        accent = roleColor("api"),
                        hint = "Safe single dose: ${medicine.minEffectiveDoseMg}–${medicine.maxSafeSingleDoseMg} mg",
                        onValueChange = { onUpdateValues(it, null, null, null, null) }
                    )
                }
                item {
                    val spec = medicine.excipientSpec("Binder")
                    SandboxSliderCard(
                        role = "Binder",
                        name = spec?.name ?: "Binder",
                        valueMg = state.binderMg,
                        totalWeightMg = totalWeight,
                        maxRange = binderSliderMax,
                        accent = roleColor("binder"),
                        hint = "Target ${spec?.minPercent ?: 2.0}%–${spec?.maxPercent ?: 8.0}% of total weight",
                        onValueChange = { onUpdateValues(null, it, null, null, null) }
                    )
                }
                item {
                    val spec = medicine.excipientSpec("Diluent")
                    SandboxSliderCard(
                        role = "Diluent",
                        name = spec?.name ?: "Diluent",
                        valueMg = state.diluentMg,
                        totalWeightMg = totalWeight,
                        maxRange = diluentSliderMax,
                        accent = roleColor("diluent"),
                        hint = "Bulk carrier (${spec?.minPercent ?: 5.0}%–${spec?.maxPercent ?: 90.0}%)",
                        onValueChange = { onUpdateValues(null, null, it, null, null) }
                    )
                }
                item {
                    val spec = medicine.excipientSpec("Disintegrant")
                    SandboxSliderCard(
                        role = "Disintegrant",
                        name = spec?.name ?: "Disintegrant",
                        valueMg = state.disintegrantMg,
                        totalWeightMg = totalWeight,
                        maxRange = disSliderMax,
                        accent = roleColor("disintegrant"),
                        hint = "Target ${spec?.minPercent ?: 2.0}%–${spec?.maxPercent ?: 7.0}% for rapid breakup",
                        onValueChange = { onUpdateValues(null, null, null, it, null) }
                    )
                }
                item {
                    val spec = medicine.excipientSpec("Lubricant")
                    SandboxSliderCard(
                        role = "Lubricant",
                        name = spec?.name ?: "Lubricant",
                        valueMg = state.lubricantMg,
                        totalWeightMg = totalWeight,
                        maxRange = lubSliderMax,
                        accent = roleColor("lubricant"),
                        hint = "Target ${spec?.minPercent ?: 0.5}%–${spec?.maxPercent ?: 2.0}% (anti-sticking)",
                        onValueChange = { onUpdateValues(null, null, null, null, it) }
                    )
                }

                // Analyze CTA
                item {
                    Button(
                        onClick = onAnalyze,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("analyze_safety_button")
                    ) {
                        Icon(Icons.Rounded.Analytics, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Analyze Formulation Safety",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Safety & Dose Analyzer Result Panel
                item {
                    AnimatedVisibility(visible = state.analysis != null) {
                        state.analysis?.let { analysis ->
                            val (bannerColor, icon) = when (analysis.status) {
                                SafetyStatus.SAFE -> LabEmerald to Icons.Rounded.CheckCircle
                                SafetyStatus.SUB_THERAPEUTIC -> LabAmber to Icons.Rounded.WarningAmber
                                SafetyStatus.OVERDOSE -> LabCrimson to Icons.Rounded.Dangerous
                            }

                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = bannerColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.8.dp, bannerColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sandbox_analysis_result_${analysis.status.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(icon, contentDescription = null, tint = bannerColor, modifier = Modifier.size(30.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = analysis.status.badgeText.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = bannerColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = analysis.headline,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Text(
                                        text = analysis.summary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        MiniMetric("Disintegration", "${analysis.estimatedDisintegrationMin} min", Modifier.weight(1f))
                                        MiniMetric("Hardness", "${analysis.estimatedHardnessKgCm2} kg/cm²", Modifier.weight(1f))
                                    }

                                    Text(
                                        text = "Clinical & Excipient Findings",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    analysis.findings.forEach { finding ->
                                        Text(
                                            text = "• $finding",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (analysis.recommendations.isNotEmpty()) {
                                        Text(
                                            text = "Recommended Actions",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = bannerColor
                                        )
                                        analysis.recommendations.forEach { rec ->
                                            Text(
                                                text = "→ $rec",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(4.dp))

                                    if (analysis.pdfAllowed) {
                                        Button(
                                            onClick = { onExportPdf(medicine, analysis) },
                                            colors = ButtonDefaults.buttonColors(containerColor = LabEmerald),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("sandbox_export_pdf_button")
                                        ) {
                                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Generate College Lab Approval PDF", fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = onResetToSafe,
                                            border = BorderStroke(1.5.dp, bannerColor),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = bannerColor),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("sandbox_retry_adjust_button")
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Retry & Adjust Dose", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SandboxSliderCard(
    role: String,
    name: String,
    valueMg: Double,
    totalWeightMg: Double,
    maxRange: Float,
    accent: Color,
    hint: String,
    onValueChange: (Double) -> Unit
) {
    val pct = ((valueMg / totalWeightMg) * 100.0).roundToOneDecimal()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$role · $name",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${valueMg.roundToOneDecimal()} mg ($pct%)",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Slider(
                value = valueMg.toFloat().coerceIn(0f, maxRange),
                onValueChange = { onValueChange(it.toDouble().roundToOneDecimal()) },
                valueRange = 0f..maxRange,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent
                ),
                modifier = Modifier.testTag("slider_${role.lowercase()}")
            )
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
