package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Medicine
import com.example.data.roundToOneDecimal
import com.example.domain.FormulationAnalyzer
import com.example.domain.WeighingState
import com.example.ui.GuidedWeighingState
import com.example.ui.components.BeakerWeighingScaleCanvas
import com.example.ui.components.ManufacturingStageDiagram
import com.example.ui.components.roleColor
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabCrimson
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GuidedPracticalScreen(
    medicine: Medicine,
    state: GuidedWeighingState,
    onSelectStrength: (Int) -> Unit,
    onPourIngredient: (role: String, deltaMg: Double) -> Unit,
    onAutoFillRole: (role: String) -> Unit,
    onClearActivePour: () -> Unit,
    onResetBeaker: () -> Unit,
    onSelectStep: (Int) -> Unit,
    onCompletePractical: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenSandbox: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val recipe = medicine.calculateTargetRecipe(state.selectedStrengthMg)
    val overallStatus = FormulationAnalyzer.weighingStatus(state.totalPouredMg, recipe.totalWeightMg)
    val roles = listOf(
        Triple("API", medicine.saltName.substringBefore(" ("), recipe.apiMg),
        Triple("Binder", medicine.excipientSpec("Binder")?.name ?: "Binder", recipe.binderMg),
        Triple("Diluent", medicine.excipientSpec("Diluent")?.name ?: "Diluent", recipe.diluentMg),
        Triple("Disintegrant", medicine.excipientSpec("Disintegrant")?.name ?: "Disintegrant", recipe.disintegrantMg),
        Triple("Lubricant", medicine.excipientSpec("Lubricant")?.name ?: "Lubricant", recipe.lubricantMg)
    )

    val allExact = roles.all { (role, _, target) ->
        FormulationAnalyzer.weighingStatus(state.pouredForRole(role), target) == WeighingState.EXACT
    }

    val stageTitles = listOf(
        "1. Weighing & Sieving",
        "2. Mixing & ${medicine.manufacturingMethod}",
        "3. Drying & Lubrication",
        "4. Tablet Compression",
        "5. Quality Control (QC)"
    )

    val stageDescriptions = listOf(
        "Pass API and excipients separately through Mesh #40/#60 sieve to remove lumps and ensure uniform particle distribution.",
        when (medicine.manufacturingMethod) {
            "Wet Granulation" -> "Mix API + diluent dry, then add binder solution to form a coherent damp mass. Wet-screen through Sieve #10/#12."
            "Dry Granulation" -> "Compact moisture-sensitive blend via slugging or roller compactor, then mill into dense free-flowing granules."
            else -> "Geometrically blend low-dose API with spray-dried diluent and disintegrant for direct punch compaction."
        },
        "Dry granules to 2–3% moisture loss on drying (LOD), size via Sieve #16/#20, and gently tumble with lubricant for 2 minutes.",
        "Feed lubricated granules into hopper and compress on single/rotary punch machine targeting ${medicine.hardnessTargetKgCm2} kg/cm² hardness.",
        "Verify Monsanto Hardness (${medicine.hardnessTargetKgCm2} kg/cm²), Friability (<1%), and Disintegration Time (target < ${medicine.disintegrationTargetMin} min)."
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = medicine.saltName.substringBefore(" ("),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${medicine.brandExample} · ${medicine.manufacturingMethod}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("guided_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = onResetBeaker,
                        modifier = Modifier.testTag("guided_reset_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset weighing beaker")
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                // TOP FIXED TARGET RECIPE CARD
                Surface(
                    shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    tonalElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .testTag("target_recipe_card")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "TARGET RECIPE (${state.selectedStrengthMg} mg)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Total: ${recipe.totalWeightMg} mg",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        // Strength selector chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            medicine.availableStrengths.forEach { strength ->
                                FilterChip(
                                    selected = strength == state.selectedStrengthMg,
                                    onClick = { onSelectStrength(strength) },
                                    label = { Text("${strength}mg", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("strength_chip_$strength")
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            roles.forEach { (role, _, target) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(roleColor(role))
                                    )
                                    Text(
                                        text = role.take(4),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${target.roundToOneDecimal()}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Scrollable Lab Workspace
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Interactive 3D Beaker & Digital Scale
                    item {
                        BeakerWeighingScaleCanvas(
                            targetRecipe = recipe,
                            pouredApiMg = state.pouredApiMg,
                            pouredBinderMg = state.pouredBinderMg,
                            pouredDiluentMg = state.pouredDiluentMg,
                            pouredDisintegrantMg = state.pouredDisintegrantMg,
                            pouredLubricantMg = state.pouredLubricantMg,
                            activePourRole = state.activePourRole,
                            overallStatus = overallStatus
                        )
                    }

                    // Legend for color-coded fill bar
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            FillLegendDot(LabAmber, "Underfilled")
                            FillLegendDot(LabEmerald, "Exact (±3%)")
                            FillLegendDot(LabCrimson, "Overfilled")
                        }
                    }

                    // Interactive Ingredient Pour Jars
                    item {
                        Text(
                            text = "Tap or Hold Ingredient Jars to Pour",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    roles.forEach { (role, name, targetMg) ->
                        item(key = "jar_$role") {
                            val currentMg = state.pouredForRole(role)
                            val wState = FormulationAnalyzer.weighingStatus(currentMg, targetMg)
                            IngredientJarControl(
                                role = role,
                                ingredientName = name,
                                currentMg = currentMg,
                                targetMg = targetMg,
                                status = wState,
                                onPourDelta = { delta -> onPourIngredient(role, delta) },
                                onRelease = onClearActivePour,
                                onAutoFill = { onAutoFillRole(role) }
                            )
                        }
                    }

                    // 5-Step Manufacturing Visuals
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Step-by-Step Manufacturing Visuals",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            stageTitles.forEachIndexed { idx, _ ->
                                FilterChip(
                                    selected = state.currentStep == idx,
                                    onClick = { onSelectStep(idx) },
                                    label = { Text("Step ${idx + 1}") },
                                    modifier = Modifier.testTag("stage_chip_${idx + 1}")
                                )
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = stageTitles[state.currentStep],
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(8.dp))
                                ManufacturingStageDiagram(
                                    stepIndex = state.currentStep,
                                    method = medicine.manufacturingMethod
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = stageDescriptions[state.currentStep],
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    OutlinedButton(
                                        onClick = { onSelectStep((state.currentStep - 1).coerceAtLeast(0)) },
                                        enabled = state.currentStep > 0
                                    ) {
                                        Text("Previous")
                                    }
                                    if (state.currentStep < 4) {
                                        Button(
                                            onClick = { onSelectStep(state.currentStep + 1) },
                                            modifier = Modifier.testTag("next_stage_button")
                                        ) {
                                            Text("Next Stage")
                                        }
                                    } else {
                                        Button(
                                            onClick = onCompletePractical,
                                            enabled = allExact || state.totalPouredMg >= recipe.totalWeightMg * 0.9,
                                            colors = ButtonDefaults.buttonColors(containerColor = LabEmerald),
                                            modifier = Modifier.testTag("complete_practical_button")
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Finish Practical")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Hint if Finish button disabled
                    item {
                        AnimatedVisibility(visible = !allExact && !state.practicalCompleted) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Tip: Hold each ingredient jar (or tap Auto-Fill) to match the exact mg recipe before completing Step 5 QC.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    // Practical Completed Success Banner
                    item {
                        AnimatedVisibility(visible = state.practicalCompleted) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("practical_completed_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "Practical Verified & Logged!",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Sandbox R&D Mode is now unlocked.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = onExportPdf,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("guided_export_pdf_button")
                                        ) {
                                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Lab PDF")
                                        }
                                        OutlinedButton(
                                            onClick = onOpenSandbox,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("guided_open_sandbox_button")
                                        ) {
                                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Sandbox")
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun FillLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun IngredientJarControl(
    role: String,
    ingredientName: String,
    currentMg: Double,
    targetMg: Double,
    status: WeighingState,
    onPourDelta: (Double) -> Unit,
    onRelease: () -> Unit,
    onAutoFill: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val jarColor = roleColor(role)
    val barColor = when (status) {
        WeighingState.UNDERFILLED -> LabAmber
        WeighingState.EXACT -> LabEmerald
        WeighingState.OVERFILLED -> LabCrimson
    }
    val progress = if (targetMg <= 0.0) 0f else (currentMg / targetMg).toFloat().coerceIn(0f, 1f)
    val stepSize = (targetMg / 12.0).coerceAtLeast(0.5).roundToOneDecimal()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (status == WeighingState.EXACT) LabEmerald else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(jarColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            tint = jarColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = role,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = ingredientName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$currentMg / $targetMg mg",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = barColor
                    )
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = barColor
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { progress },
                color = barColor,
                trackColor = barColor.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Tap / Hold Pour Jar button
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = jarColor,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pour_jar_${role.lowercase()}")
                        .pointerInput(role, stepSize) {
                            detectTapGestures(
                                onTap = {
                                    onPourDelta(stepSize)
                                    scope.launch {
                                        delay(220)
                                        onRelease()
                                    }
                                },
                                onPress = {
                                    val pourJob = scope.launch {
                                        delay(140)
                                        while (true) {
                                            onPourDelta(stepSize)
                                            delay(95)
                                        }
                                    }
                                    tryAwaitRelease()
                                    pourJob.cancel()
                                    onRelease()
                                }
                            )
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Hold to Pour (+$stepSize mg)",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Scoop back (-step)
                OutlinedButton(
                    onClick = { onPourDelta(-stepSize); onRelease() },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("scoop_${role.lowercase()}")
                ) {
                    Text("−")
                }

                // Precision auto-target helper
                OutlinedButton(
                    onClick = { onAutoFill(); onRelease() },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("autofill_${role.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = "Fill $role to exact target",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
