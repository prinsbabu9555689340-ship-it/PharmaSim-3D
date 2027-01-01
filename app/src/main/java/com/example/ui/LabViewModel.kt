package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FirebaseLabRepository
import com.example.data.FormulationAnalysis
import com.example.data.FormulationRecord
import com.example.data.Medicine
import com.example.data.MedicineRepository
import com.example.data.PharmacyCourse
import com.example.data.ProfileDataStore
import com.example.data.SafetyStatus
import com.example.data.StudentProfile
import com.example.data.roundToOneDecimal
import com.example.domain.FormulationAnalyzer
import com.example.pdf.GeneratedPdfResult
import com.example.pdf.PdfGeneratorHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LabScreen {
    data object Dashboard : LabScreen
    data object GuidedCatalog : LabScreen
    data class GuidedPractical(val medicineId: String) : LabScreen
    data class Sandbox(val medicineId: String? = null) : LabScreen
    data object History : LabScreen
    data object ProfileEdit : LabScreen
}

sealed interface ProfileGateState {
    data object Loading : ProfileGateState
    data object NeedsOnboarding : ProfileGateState
    data class Ready(val profile: StudentProfile) : ProfileGateState
}

sealed interface FormulationsUiState {
    data object Loading : FormulationsUiState
    data class Success(val items: List<FormulationRecord>) : FormulationsUiState
    data class Error(val message: String) : FormulationsUiState
}

data class GuidedWeighingState(
    val selectedStrengthMg: Int = 500,
    val pouredApiMg: Double = 0.0,
    val pouredBinderMg: Double = 0.0,
    val pouredDiluentMg: Double = 0.0,
    val pouredDisintegrantMg: Double = 0.0,
    val pouredLubricantMg: Double = 0.0,
    val activePourRole: String? = null,
    val currentStep: Int = 0, // 0=Weigh&Sieve, 1=Mix&Granulate, 2=Dry&Lubricate, 3=Compression, 4=QC
    val practicalCompleted: Boolean = false
) {
    fun pouredForRole(role: String): Double = when (role.lowercase()) {
        "api" -> pouredApiMg
        "binder" -> pouredBinderMg
        "diluent" -> pouredDiluentMg
        "disintegrant" -> pouredDisintegrantMg
        "lubricant" -> pouredLubricantMg
        else -> 0.0
    }

    val totalPouredMg: Double
        get() = (pouredApiMg + pouredBinderMg + pouredDiluentMg + pouredDisintegrantMg + pouredLubricantMg)
            .roundToOneDecimal()
}

data class SandboxInputState(
    val selectedMedicineId: String = "paracetamol",
    val apiMg: Double = 500.0,
    val binderMg: Double = 25.0,
    val diluentMg: Double = 62.0,
    val disintegrantMg: Double = 25.0,
    val lubricantMg: Double = 6.0,
    val analysis: FormulationAnalysis? = null
)

class LabViewModel(
    private val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String,
    private val medicineRepository: MedicineRepository,
    private val profileDataStore: ProfileDataStore,
    private val firebaseRepository: FirebaseLabRepository
) : ViewModel() {

    val medicines: List<Medicine> = medicineRepository.loadMedicines()

    private val _profileGateState = MutableStateFlow<ProfileGateState>(ProfileGateState.Loading)
    val profileGateState: StateFlow<ProfileGateState> = _profileGateState.asStateFlow()

    private val _currentScreen = MutableStateFlow<LabScreen>(LabScreen.Dashboard)
    val currentScreen: StateFlow<LabScreen> = _currentScreen.asStateFlow()

    private val _guidedState = MutableStateFlow(GuidedWeighingState())
    val guidedState: StateFlow<GuidedWeighingState> = _guidedState.asStateFlow()

    private val _sandboxState = MutableStateFlow(SandboxInputState())
    val sandboxState: StateFlow<SandboxInputState> = _sandboxState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _lastGeneratedPdf = MutableStateFlow<GeneratedPdfResult?>(null)
    val lastGeneratedPdf: StateFlow<GeneratedPdfResult?> = _lastGeneratedPdf.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val formulationsState: StateFlow<FormulationsUiState> =
        firebaseRepository.observeFormulations(currentUserId)
            .map<List<FormulationRecord>, FormulationsUiState> { FormulationsUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Failed observing formulations", root)
                emit(FormulationsUiState.Error(root.localizedMessage ?: "Unable to sync lab history."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = FormulationsUiState.Loading
            )

    init {
        loadStudentProfile()
        medicines.firstOrNull()?.let { first ->
            loadSandboxMedicine(first.id)
        }
    }

    private fun loadStudentProfile() {
        viewModelScope.launch {
            var localResolved = false
            launch {
                profileDataStore.observeProfile(currentUserId).collect { localProfile ->
                    if (localProfile != null) {
                        localResolved = true
                        _profileGateState.value = ProfileGateState.Ready(localProfile)
                    } else if (!localResolved) {
                        // Wait briefly for cloud profile before showing onboarding
                    }
                }
            }
            launch {
                firebaseRepository.observeProfile(currentUserId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Cloud profile observe failed: ${error.message}")
                        if (_profileGateState.value is ProfileGateState.Loading) {
                            _profileGateState.value = ProfileGateState.NeedsOnboarding
                        }
                    }
                    .collect { cloudProfile ->
                        if (cloudProfile != null) {
                            profileDataStore.saveProfile(cloudProfile)
                            _profileGateState.value = ProfileGateState.Ready(cloudProfile)
                        } else if (!localResolved) {
                            _profileGateState.value = ProfileGateState.NeedsOnboarding
                        }
                    }
            }
        }
    }

    fun defaultStudentName(): String = userDisplayName.ifBlank {
        (_profileGateState.value as? ProfileGateState.Ready)?.profile?.studentName.orEmpty()
    }

    fun defaultEmail(): String = userEmail.ifBlank {
        (_profileGateState.value as? ProfileGateState.Ready)?.profile?.email.orEmpty()
    }

    fun saveOnboardingProfile(
        studentName: String,
        collegeName: String,
        rollNumber: String,
        course: PharmacyCourse,
        year: String
    ) {
        val cleanName = studentName.trim()
        val cleanCollege = collegeName.trim()
        val cleanRoll = rollNumber.trim()
        if (cleanName.isBlank()) {
            _messages.tryEmit("Please enter your full name.")
            return
        }
        if (cleanCollege.length < 2) {
            _messages.tryEmit("Please enter your pharmacy college name.")
            return
        }

        val existingProfile = (_profileGateState.value as? ProfileGateState.Ready)?.profile
        val newProfile = StudentProfile(
            userId = currentUserId,
            studentName = cleanName.take(80),
            email = defaultEmail().take(120),
            collegeName = cleanCollege.take(120),
            rollNumber = cleanRoll.take(40),
            course = course.label,
            year = if (year in course.years) year else course.years.first(),
            completedPracticals = existingProfile?.completedPracticals ?: emptyList(),
            sandboxUnlocked = existingProfile?.sandboxUnlocked ?: false
        )

        viewModelScope.launch {
            _isSaving.value = true
            try {
                profileDataStore.saveProfile(newProfile)
                val cloudResult = firebaseRepository.saveProfile(newProfile)
                _profileGateState.value = ProfileGateState.Ready(newProfile)
                _currentScreen.value = LabScreen.Dashboard
                if (cloudResult.isFailure) {
                    _messages.tryEmit("Profile saved offline. Cloud sync will retry when connected.")
                } else {
                    _messages.tryEmit("Lab profile saved! Welcome to PharmaSim 3D.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.localizedMessage ?: "Failed to save profile.")
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun navigateTo(screen: LabScreen) {
        when (screen) {
            is LabScreen.GuidedPractical -> {
                val med = medicineRepository.findById(screen.medicineId) ?: return
                _guidedState.value = GuidedWeighingState(
                    selectedStrengthMg = med.availableStrengths.firstOrNull() ?: 500
                )
            }
            is LabScreen.Sandbox -> {
                val ready = _profileGateState.value as? ProfileGateState.Ready
                if (ready == null || !ready.profile.sandboxUnlocked) {
                    _messages.tryEmit("Complete 1 Guided Practical first to unlock Sandbox R&D Mode.")
                    return
                }
                val medId = screen.medicineId ?: _sandboxState.value.selectedMedicineId
                loadSandboxMedicine(medId)
            }
            else -> Unit
        }
        _currentScreen.value = screen
    }

    fun navigateBack() {
        _currentScreen.value = when (_currentScreen.value) {
            is LabScreen.GuidedPractical -> LabScreen.GuidedCatalog
            LabScreen.GuidedCatalog,
            is LabScreen.Sandbox,
            LabScreen.History,
            LabScreen.ProfileEdit -> LabScreen.Dashboard
            LabScreen.Dashboard -> LabScreen.Dashboard
        }
    }

    fun selectGuidedStrength(strengthMg: Int) {
        _guidedState.value = GuidedWeighingState(selectedStrengthMg = strengthMg)
    }

    fun pourIngredient(role: String, deltaMg: Double) {
        _guidedState.update { state ->
            val updated = when (role.lowercase()) {
                "api" -> state.copy(pouredApiMg = (state.pouredApiMg + deltaMg).coerceAtLeast(0.0).roundToOneDecimal())
                "binder" -> state.copy(pouredBinderMg = (state.pouredBinderMg + deltaMg).coerceAtLeast(0.0).roundToOneDecimal())
                "diluent" -> state.copy(pouredDiluentMg = (state.pouredDiluentMg + deltaMg).coerceAtLeast(0.0).roundToOneDecimal())
                "disintegrant" -> state.copy(pouredDisintegrantMg = (state.pouredDisintegrantMg + deltaMg).coerceAtLeast(0.0).roundToOneDecimal())
                "lubricant" -> state.copy(pouredLubricantMg = (state.pouredLubricantMg + deltaMg).coerceAtLeast(0.0).roundToOneDecimal())
                else -> state
            }
            updated.copy(activePourRole = role)
        }
    }

    fun autoFillRoleToTarget(medicine: Medicine, role: String) {
        val recipe = medicine.calculateTargetRecipe(_guidedState.value.selectedStrengthMg)
        _guidedState.update { state ->
            when (role.lowercase()) {
                "api" -> state.copy(pouredApiMg = recipe.apiMg)
                "binder" -> state.copy(pouredBinderMg = recipe.binderMg)
                "diluent" -> state.copy(pouredDiluentMg = recipe.diluentMg)
                "disintegrant" -> state.copy(pouredDisintegrantMg = recipe.disintegrantMg)
                "lubricant" -> state.copy(pouredLubricantMg = recipe.lubricantMg)
                else -> state
            }.copy(activePourRole = role)
        }
    }

    fun clearActivePour() {
        _guidedState.update { it.copy(activePourRole = null) }
    }

    fun resetGuidedBeaker() {
        _guidedState.update {
            GuidedWeighingState(selectedStrengthMg = it.selectedStrengthMg)
        }
    }

    fun advanceGuidedStep(step: Int) {
        _guidedState.update { it.copy(currentStep = step.coerceIn(0, 4)) }
    }

    fun completeGuidedPractical(medicine: Medicine) {
        val state = _guidedState.value
        val analysis = FormulationAnalyzer.analyze(
            medicine = medicine,
            apiMg = state.pouredApiMg,
            binderMg = state.pouredBinderMg,
            diluentMg = state.pouredDiluentMg,
            disintegrantMg = state.pouredDisintegrantMg,
            lubricantMg = state.pouredLubricantMg
        )

        _guidedState.update { it.copy(practicalCompleted = true) }

        val ready = _profileGateState.value as? ProfileGateState.Ready ?: return
        val updatedCompleted = (ready.profile.completedPracticals + medicine.id).distinct()
        val updatedProfile = ready.profile.copy(
            completedPracticals = updatedCompleted,
            sandboxUnlocked = true
        )

        viewModelScope.launch {
            profileDataStore.saveProfile(updatedProfile)
            _profileGateState.value = ProfileGateState.Ready(updatedProfile)
            firebaseRepository.markPracticalCompleted(
                userId = currentUserId,
                medicineId = medicine.id,
                currentCompleted = ready.profile.completedPracticals
            )
            firebaseRepository.saveFormulation(
                FormulationRecord(
                    userId = currentUserId,
                    medicineId = medicine.id,
                    saltName = medicine.saltName,
                    brandExample = medicine.brandExample,
                    strengthMg = state.selectedStrengthMg.toDouble(),
                    manufacturingMethod = medicine.manufacturingMethod,
                    mode = "GUIDED",
                    status = analysis.status.name,
                    totalWeightMg = analysis.totalWeightMg,
                    apiMg = analysis.apiMg,
                    binderMg = analysis.binderMg,
                    diluentMg = analysis.diluentMg,
                    disintegrantMg = analysis.disintegrantMg,
                    lubricantMg = analysis.lubricantMg
                )
            )
            _messages.tryEmit("Practical complete! Sandbox R&D Mode is now unlocked.")
        }
    }

    fun loadSandboxMedicine(medicineId: String) {
        val med = medicineRepository.findById(medicineId) ?: medicines.first()
        val defaultStrength = med.availableStrengths.firstOrNull() ?: 500
        val recipe = med.calculateTargetRecipe(defaultStrength)
        _sandboxState.value = SandboxInputState(
            selectedMedicineId = med.id,
            apiMg = recipe.apiMg,
            binderMg = recipe.binderMg,
            diluentMg = recipe.diluentMg,
            disintegrantMg = recipe.disintegrantMg,
            lubricantMg = recipe.lubricantMg,
            analysis = null
        )
    }

    fun updateSandboxValues(
        apiMg: Double? = null,
        binderMg: Double? = null,
        diluentMg: Double? = null,
        disintegrantMg: Double? = null,
        lubricantMg: Double? = null
    ) {
        _sandboxState.update { s ->
            s.copy(
                apiMg = (apiMg ?: s.apiMg).coerceAtLeast(0.0).roundToOneDecimal(),
                binderMg = (binderMg ?: s.binderMg).coerceAtLeast(0.0).roundToOneDecimal(),
                diluentMg = (diluentMg ?: s.diluentMg).coerceAtLeast(0.0).roundToOneDecimal(),
                disintegrantMg = (disintegrantMg ?: s.disintegrantMg).coerceAtLeast(0.0).roundToOneDecimal(),
                lubricantMg = (lubricantMg ?: s.lubricantMg).coerceAtLeast(0.0).roundToOneDecimal(),
                analysis = null
            )
        }
    }

    fun runSandboxAnalysis() {
        val state = _sandboxState.value
        val med = medicineRepository.findById(state.selectedMedicineId) ?: return
        val result = FormulationAnalyzer.analyze(
            medicine = med,
            apiMg = state.apiMg,
            binderMg = state.binderMg,
            diluentMg = state.diluentMg,
            disintegrantMg = state.disintegrantMg,
            lubricantMg = state.lubricantMg
        )
        _sandboxState.update { it.copy(analysis = result) }

        viewModelScope.launch {
            firebaseRepository.saveFormulation(
                FormulationRecord(
                    userId = currentUserId,
                    medicineId = med.id,
                    saltName = med.saltName,
                    brandExample = med.brandExample,
                    strengthMg = result.apiMg.coerceAtLeast(0.1),
                    manufacturingMethod = med.manufacturingMethod,
                    mode = "SANDBOX",
                    status = result.status.name,
                    totalWeightMg = result.totalWeightMg.coerceAtLeast(0.1),
                    apiMg = result.apiMg,
                    binderMg = result.binderMg,
                    diluentMg = result.diluentMg,
                    disintegrantMg = result.disintegrantMg,
                    lubricantMg = result.lubricantMg
                )
            )
        }
    }

    fun resetSandboxToSafeTarget() {
        loadSandboxMedicine(_sandboxState.value.selectedMedicineId)
    }

    fun exportPdfReport(
        context: Context,
        medicine: Medicine,
        analysis: FormulationAnalysis,
        modeLabel: String
    ) {
        val ready = _profileGateState.value as? ProfileGateState.Ready ?: run {
            _messages.tryEmit("Student profile is required before generating PDF approval sheets.")
            return
        }
        if (!analysis.pdfAllowed || analysis.status != SafetyStatus.SAFE) {
            _messages.tryEmit("Only Safe & Effective formulations can generate an official Lab Approval PDF.")
            return
        }

        viewModelScope.launch {
            val result = PdfGeneratorHelper.generateApprovalSheet(
                context = context,
                profile = ready.profile,
                medicine = medicine,
                analysis = analysis,
                modeLabel = modeLabel
            )
            result.onSuccess { pdf ->
                _lastGeneratedPdf.value = pdf
                _messages.tryEmit("PDF saved to ${pdf.displayLocation}")
                PdfGeneratorHelper.openPdfIntent(context, pdf.uri).onFailure {
                    _messages.tryEmit("PDF saved! Install a PDF viewer app to open it.")
                }
            }.onFailure { err ->
                _messages.tryEmit("Could not generate PDF: ${err.localizedMessage}")
            }
        }
    }

    fun exportPdfFromRecord(context: Context, record: FormulationRecord) {
        val med = medicineRepository.findById(record.medicineId) ?: return
        val analysis = FormulationAnalyzer.analyze(
            medicine = med,
            apiMg = record.apiMg,
            binderMg = record.binderMg,
            diluentMg = record.diluentMg,
            disintegrantMg = record.disintegrantMg,
            lubricantMg = record.lubricantMg
        )
        exportPdfReport(context, med, analysis, record.mode)
    }

    fun clearLocalProfileOnSignOut(onDone: () -> Unit) {
        viewModelScope.launch {
            profileDataStore.clear()
            onDone()
        }
    }

    fun medicineById(id: String): Medicine? = medicineRepository.findById(id)

    companion object {
        private const val TAG = "LabViewModel"
    }
}
