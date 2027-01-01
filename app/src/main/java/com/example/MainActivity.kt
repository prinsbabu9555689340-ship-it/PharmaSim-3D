package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.FirebaseLabRepository
import com.example.data.MedicineRepository
import com.example.data.ProfileDataStore
import com.example.domain.FormulationAnalyzer
import com.example.ui.FormulationsUiState
import com.example.ui.LabScreen
import com.example.ui.LabViewModel
import com.example.ui.ProfileGateState
import com.example.ui.screens.CourseOnboardingScreen
import com.example.ui.screens.GoogleAuthScreen
import com.example.ui.screens.GuidedCatalogScreen
import com.example.ui.screens.GuidedPracticalScreen
import com.example.ui.screens.LabDashboardScreen
import com.example.ui.screens.LabHistoryScreen
import com.example.ui.screens.SandboxModeScreen
import com.example.ui.theme.PharmaSimTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PharmaSimTheme {
                PharmaSimRoot()
            }
        }
    }
}

@Composable
private fun PharmaSimRoot() {
    val auth = remember {
        if (PharmaSimApp.isFirebaseReady) {
            try { Firebase.auth } catch (_: Exception) { null }
        } else null
    }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth?.currentUser) }

    DisposableEffect(auth) {
        if (auth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                currentUser = firebaseAuth.currentUser
            }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    if (user == null) {
        // Strict Auth Gate: lab modules & Firestore ViewModels are NOT composed until Google Sign-In succeeds
        GoogleAuthScreen(
            onAuthSuccess = {
                currentUser = auth?.currentUser
            }
        )
    } else {
        // Key by authenticated UID so signing out / switching accounts tears down and recreates state cleanly
        key(user.uid) {
            AuthenticatedLabShell(
                userId = user.uid,
                userEmail = user.email.orEmpty(),
                userDisplayName = user.displayName.orEmpty(),
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedLabShell(
    userId: String,
    userEmail: String,
    userDisplayName: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: LabViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val firestore = if (PharmaSimApp.isFirebaseReady) {
                    try {
                        val dbId = app.getString(R.string.firestore_database_id)
                        FirebaseFirestore.getInstance(dbId)
                    } catch (_: Exception) {
                        null
                    }
                } else null

                LabViewModel(
                    currentUserId = userId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName,
                    medicineRepository = MedicineRepository(app),
                    profileDataStore = ProfileDataStore(app),
                    firebaseRepository = FirebaseLabRepository(firestore)
                )
            }
        }
    )

    val gateState by viewModel.profileGateState.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val guidedState by viewModel.guidedState.collectAsStateWithLifecycle()
    val sandboxState by viewModel.sandboxState.collectAsStateWithLifecycle()
    val formulationsState by viewModel.formulationsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { outerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding)
        ) {
            when (val gate = gateState) {
                ProfileGateState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                ProfileGateState.NeedsOnboarding -> {
                    CourseOnboardingScreen(
                        initialName = viewModel.defaultStudentName(),
                        email = viewModel.defaultEmail(),
                        isSaving = isSaving,
                        onSave = { name, college, roll, course, year ->
                            viewModel.saveOnboardingProfile(name, college, roll, course, year)
                        }
                    )
                }
                is ProfileGateState.Ready -> {
                    val profile = gate.profile
                    val reportCount = (formulationsState as? FormulationsUiState.Success)?.items?.size ?: 0

                    when (val screen = currentScreen) {
                        LabScreen.Dashboard -> {
                            LabDashboardScreen(
                                profile = profile,
                                medicines = viewModel.medicines,
                                savedReportsCount = reportCount,
                                onOpenGuidedCatalog = { viewModel.navigateTo(LabScreen.GuidedCatalog) },
                                onOpenGuidedMedicine = { id -> viewModel.navigateTo(LabScreen.GuidedPractical(id)) },
                                onOpenSandbox = { viewModel.navigateTo(LabScreen.Sandbox()) },
                                onOpenHistory = { viewModel.navigateTo(LabScreen.History) },
                                onEditProfile = { viewModel.navigateTo(LabScreen.ProfileEdit) },
                                onSignOut = {
                                    viewModel.clearLocalProfileOnSignOut {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onSignOutComplete = onSignedOut
                                        )
                                    }
                                }
                            )
                        }
                        LabScreen.GuidedCatalog -> {
                            GuidedCatalogScreen(
                                medicines = viewModel.medicines,
                                completedIds = profile.completedPracticals,
                                onSelectMedicine = { id -> viewModel.navigateTo(LabScreen.GuidedPractical(id)) },
                                onBack = viewModel::navigateBack
                            )
                        }
                        is LabScreen.GuidedPractical -> {
                            val medicine = viewModel.medicineById(screen.medicineId) ?: viewModel.medicines.first()
                            GuidedPracticalScreen(
                                medicine = medicine,
                                state = guidedState,
                                onSelectStrength = viewModel::selectGuidedStrength,
                                onPourIngredient = viewModel::pourIngredient,
                                onAutoFillRole = { role -> viewModel.autoFillRoleToTarget(medicine, role) },
                                onClearActivePour = viewModel::clearActivePour,
                                onResetBeaker = viewModel::resetGuidedBeaker,
                                onSelectStep = viewModel::advanceGuidedStep,
                                onCompletePractical = { viewModel.completeGuidedPractical(medicine) },
                                onExportPdf = {
                                    val analysis = FormulationAnalyzer.analyze(
                                        medicine = medicine,
                                        apiMg = guidedState.pouredApiMg,
                                        binderMg = guidedState.pouredBinderMg,
                                        diluentMg = guidedState.pouredDiluentMg,
                                        disintegrantMg = guidedState.pouredDisintegrantMg,
                                        lubricantMg = guidedState.pouredLubricantMg
                                    )
                                    viewModel.exportPdfReport(context, medicine, analysis, "Guided Practical")
                                },
                                onOpenSandbox = { viewModel.navigateTo(LabScreen.Sandbox(medicine.id)) },
                                onBack = viewModel::navigateBack
                            )
                        }
                        is LabScreen.Sandbox -> {
                            SandboxModeScreen(
                                medicines = viewModel.medicines,
                                state = sandboxState,
                                onSelectMedicine = viewModel::loadSandboxMedicine,
                                onUpdateValues = viewModel::updateSandboxValues,
                                onAnalyze = viewModel::runSandboxAnalysis,
                                onResetToSafe = viewModel::resetSandboxToSafeTarget,
                                onExportPdf = { med, analysis ->
                                    viewModel.exportPdfReport(context, med, analysis, "Sandbox R&D")
                                },
                                onBack = viewModel::navigateBack
                            )
                        }
                        LabScreen.History -> {
                            LabHistoryScreen(
                                state = formulationsState,
                                onExportRecordPdf = { record -> viewModel.exportPdfFromRecord(context, record) },
                                onBack = viewModel::navigateBack
                            )
                        }
                        LabScreen.ProfileEdit -> {
                            CourseOnboardingScreen(
                                initialName = profile.studentName,
                                email = profile.email,
                                existingProfile = profile,
                                isEditing = true,
                                isSaving = isSaving,
                                onSave = { name, college, roll, course, year ->
                                    viewModel.saveOnboardingProfile(name, college, roll, course, year)
                                },
                                onBack = viewModel::navigateBack
                            )
                        }
                    }
                }
            }
        }
    }
}
