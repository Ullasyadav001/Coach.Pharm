package com.example

import android.annotation.SuppressLint
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.LocalPharmacy
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AuditLog
import com.example.data.model.ConsultationRequest
import com.example.data.model.DoctorProfile
import com.example.data.model.FaceEmbedding
import com.example.data.model.PatientDirectoryEntry
import com.example.data.model.PharmacyPass
import com.example.data.model.PharmacyProfile
import com.example.data.model.PharmacyVerificationBundle
import com.example.data.model.Prescription
import com.example.data.model.PrescriptionItem
import com.example.data.model.PrescriptionUpload
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.CoachPharmRepository
import com.example.data.repository.authStateFlow
import com.example.data.repository.signOut
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DoctorPortalScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PatientDashboardScreen
import com.example.ui.screens.PharmacyVerificationScreen
import com.example.ui.screens.SecurityAuditScreen
import com.example.ui.theme.CoachPharmTheme
import com.example.ui.viewmodel.CoachPharmViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.serialization.Serializable

@Serializable
object PatientDashboardRoute

@Serializable
object DoctorPortalRoute

@Serializable
object PharmacyVerificationRoute

@Serializable
object SecurityAuditRoute

private data class NavTabItem(
  val route: Any,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      CoachPharmTheme {
        AppNavigation()
      }
    }
  }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  if (user == null) {
    AuthScreen(onAuthSuccess = {})
  } else {
    val uid = user.uid
    val email = user.email.orEmpty()
    val displayName = user.displayName.orEmpty()
    key(uid) {
      AuthenticatedAppShell(
        currentUserId = uid,
        currentUserEmail = email,
        currentUserDisplayName = displayName,
      )
    }
  }
}

@SuppressLint("HardwareIds")
@Composable
private fun AuthenticatedAppShell(
  currentUserId: String,
  currentUserEmail: String,
  currentUserDisplayName: String,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val deviceTrustId = remember(context) {
    val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
      ?: "android-device"
    "dev-${raw.take(12)}"
  }

  val viewModel: CoachPharmViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        CoachPharmViewModel(
          repository = CoachPharmRepository(db),
          currentUserId = currentUserId,
          currentUserEmail = currentUserEmail,
          currentUserDisplayName = currentUserDisplayName,
          deviceTrustId = deviceTrustId,
        )
      }
    },
  )

  val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
  val faceEmbeddingState by viewModel.faceEmbeddingState.collectAsStateWithLifecycle()
  val doctorsState by viewModel.verifiedDoctorsState.collectAsStateWithLifecycle()
  val pharmaciesState by viewModel.verifiedPharmaciesState.collectAsStateWithLifecycle()
  val patientPrescriptionsState by viewModel.patientPrescriptionsState.collectAsStateWithLifecycle()
  val patientItemsState by viewModel.patientItemsState.collectAsStateWithLifecycle()
  val patientUploadsState by viewModel.patientUploadsState.collectAsStateWithLifecycle()
  val patientConsultationsState by viewModel.patientConsultationsState.collectAsStateWithLifecycle()
  val openConsultationsState by viewModel.openConsultationsState.collectAsStateWithLifecycle()
  val patientPassesState by viewModel.patientPassesState.collectAsStateWithLifecycle()
  val doctorPrescriptionsState by viewModel.doctorPrescriptionsState.collectAsStateWithLifecycle()
  val doctorPendingUploadsState by viewModel.doctorPendingUploadsState.collectAsStateWithLifecycle()
  val pharmacistDispensedState by viewModel.pharmacistDispensedState.collectAsStateWithLifecycle()
  val careTeamPatientsState by viewModel.careTeamPatientsState.collectAsStateWithLifecycle()
  val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()

  val faceVerified by viewModel.faceVerifiedForSession.collectAsStateWithLifecycle()
  val lastReauthMs by viewModel.lastReauthenticatedMs.collectAsStateWithLifecycle()
  val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
  val blockedErrorMessage by viewModel.blockedErrorMessage.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val lookedUpPatient by viewModel.lookedUpPatient.collectAsStateWithLifecycle()
  val pharmacyBundle by viewModel.pharmacyBundle.collectAsStateWithLifecycle()
  val counterFaceMatchScore by viewModel.counterFaceMatchScore.collectAsStateWithLifecycle()

  var skipFacePromptOnce by rememberSaveable(currentUserId) { mutableStateOf(false) }

  val handleSignOut: () -> Unit = {
    signOut(credentialManager = credentialManager, scope = scope)
  }

  when (val pState = profileState) {
    is UiState.Loading -> {
      Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { inner ->
        Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
    }
    is UiState.Error -> {
      OnboardingScreen(
        viewModel = viewModel,
        existingProfile = null,
        errorMessage = pState.message,
        successMessage = actionMessage,
        isBusy = isBusy,
        onClearMessages = viewModel::clearMessages,
        onSkipFacePrompt = { skipFacePromptOnce = true },
        onSignOut = handleSignOut,
      )
    }
    is UiState.Success -> {
      val profile = pState.data
      if (profile == null || (!profile.faceEnrolled && !skipFacePromptOnce)) {
        OnboardingScreen(
          viewModel = viewModel,
          existingProfile = profile,
          errorMessage = blockedErrorMessage,
          successMessage = actionMessage,
          isBusy = isBusy,
          onClearMessages = viewModel::clearMessages,
          onSkipFacePrompt = { skipFacePromptOnce = true },
          onSignOut = handleSignOut,
        )
      } else {
        key(profile.role) {
          MainPortalScaffold(
            profile = profile,
            viewModel = viewModel,
            faceEmbeddingState = faceEmbeddingState,
            doctorsState = doctorsState,
            pharmaciesState = pharmaciesState,
            patientPrescriptionsState = patientPrescriptionsState,
            patientItemsState = patientItemsState,
            patientUploadsState = patientUploadsState,
            patientConsultationsState = patientConsultationsState,
            openConsultationsState = openConsultationsState,
            patientPassesState = patientPassesState,
            doctorPrescriptionsState = doctorPrescriptionsState,
            doctorPendingUploadsState = doctorPendingUploadsState,
            pharmacistDispensedState = pharmacistDispensedState,
            careTeamPatientsState = careTeamPatientsState,
            auditLogsState = auditLogsState,
            faceVerified = faceVerified,
            lastReauthMs = lastReauthMs,
            actionMessage = actionMessage,
            blockedErrorMessage = blockedErrorMessage,
            isBusy = isBusy,
            lookedUpPatient = lookedUpPatient,
            pharmacyBundle = pharmacyBundle,
            counterFaceMatchScore = counterFaceMatchScore,
            onSignOut = handleSignOut,
          )
        }
      }
    }
  }
}

@Composable
private fun MainPortalScaffold(
  profile: UserProfile,
  viewModel: CoachPharmViewModel,
  faceEmbeddingState: UiState<FaceEmbedding?>,
  doctorsState: UiState<List<DoctorProfile>>,
  pharmaciesState: UiState<List<PharmacyProfile>>,
  patientPrescriptionsState: UiState<List<Prescription>>,
  patientItemsState: UiState<List<PrescriptionItem>>,
  patientUploadsState: UiState<List<PrescriptionUpload>>,
  patientConsultationsState: UiState<List<ConsultationRequest>>,
  openConsultationsState: UiState<List<ConsultationRequest>>,
  patientPassesState: UiState<List<PharmacyPass>>,
  doctorPrescriptionsState: UiState<List<Prescription>>,
  doctorPendingUploadsState: UiState<List<PrescriptionUpload>>,
  pharmacistDispensedState: UiState<List<Prescription>>,
  careTeamPatientsState: UiState<List<PatientDirectoryEntry>>,
  auditLogsState: UiState<List<AuditLog>>,
  faceVerified: Boolean,
  lastReauthMs: Long,
  actionMessage: String?,
  blockedErrorMessage: String?,
  isBusy: Boolean,
  lookedUpPatient: PatientDirectoryEntry?,
  pharmacyBundle: PharmacyVerificationBundle?,
  counterFaceMatchScore: Double?,
  onSignOut: () -> Unit,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val activeRole = profile.parsedRole()

  val startRoute: Any = remember(activeRole) {
    when (activeRole) {
      UserRole.PATIENT -> PatientDashboardRoute
      UserRole.DOCTOR -> DoctorPortalRoute
      UserRole.PHARMACIST -> PharmacyVerificationRoute
    }
  }

  val navItems = remember(activeRole) {
    val primaryTab = when (activeRole) {
      UserRole.PATIENT -> NavTabItem(
        route = PatientDashboardRoute,
        label = "Patient",
        selectedIcon = Icons.Filled.Medication,
        unselectedIcon = Icons.Outlined.Medication,
        testTag = "nav_tab_patient",
      )
      UserRole.DOCTOR -> NavTabItem(
        route = DoctorPortalRoute,
        label = "Doctor",
        selectedIcon = Icons.Filled.LocalHospital,
        unselectedIcon = Icons.Outlined.LocalHospital,
        testTag = "nav_tab_doctor",
      )
      UserRole.PHARMACIST -> NavTabItem(
        route = PharmacyVerificationRoute,
        label = "Pharmacy",
        selectedIcon = Icons.Filled.LocalPharmacy,
        unselectedIcon = Icons.Outlined.LocalPharmacy,
        testTag = "nav_tab_pharmacy",
      )
    }
    listOf(
      primaryTab,
      NavTabItem(
        route = SecurityAuditRoute,
        label = "Security",
        selectedIcon = Icons.Filled.Security,
        unselectedIcon = Icons.Outlined.Security,
        testTag = "nav_tab_security",
      ),
    )
  }

  val navigateToTab: (Any) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      bottomBar = {
        if (!useNavRail) {
          NavigationBar {
            navItems.forEach { item ->
              val selected = currentDestination?.hasRoute(item.route::class) == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(item.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavRail) {
          NavigationRail {
            navItems.forEach { item ->
              val selected = currentDestination?.hasRoute(item.route::class) == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(item.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = startRoute,
          modifier = Modifier.weight(1f).fillMaxSize(),
        ) {
          when (activeRole) {
            UserRole.PATIENT -> {
              composable<PatientDashboardRoute> {
                PatientDashboardScreen(
                  viewModel = viewModel,
                  profile = profile,
                  faceEmbedding = (faceEmbeddingState as? UiState.Success)?.data,
                  prescriptionsState = patientPrescriptionsState,
                  itemsState = patientItemsState,
                  uploadsState = patientUploadsState,
                  consultationsState = patientConsultationsState,
                  passesState = patientPassesState,
                  doctors = (doctorsState as? UiState.Success)?.data.orEmpty(),
                  pharmacies = (pharmaciesState as? UiState.Success)?.data.orEmpty(),
                  faceVerifiedForSession = faceVerified,
                  errorMessage = blockedErrorMessage,
                  successMessage = actionMessage,
                  isBusy = isBusy,
                  onClearMessages = viewModel::clearMessages,
                )
              }
            }
            UserRole.DOCTOR -> {
              composable<DoctorPortalRoute> {
                DoctorPortalScreen(
                  viewModel = viewModel,
                  profile = profile,
                  doctorPrescriptionsState = doctorPrescriptionsState,
                  pendingUploadsState = doctorPendingUploadsState,
                  openConsultationsState = openConsultationsState,
                  careTeamPatients = (careTeamPatientsState as? UiState.Success)?.data.orEmpty(),
                  lookedUpPatient = lookedUpPatient,
                  errorMessage = blockedErrorMessage,
                  successMessage = actionMessage,
                  isBusy = isBusy,
                  onClearMessages = viewModel::clearMessages,
                  onNavigateToSecurity = { navigateToTab(SecurityAuditRoute) },
                )
              }
            }
            UserRole.PHARMACIST -> {
              composable<PharmacyVerificationRoute> {
                PharmacyVerificationScreen(
                  viewModel = viewModel,
                  profile = profile,
                  bundle = pharmacyBundle,
                  dispensedHistoryState = pharmacistDispensedState,
                  counterFaceMatchScore = counterFaceMatchScore,
                  errorMessage = blockedErrorMessage,
                  successMessage = actionMessage,
                  isBusy = isBusy,
                  onClearMessages = viewModel::clearMessages,
                  onNavigateToSecurity = { navigateToTab(SecurityAuditRoute) },
                )
              }
            }
          }
          composable<SecurityAuditRoute> {
            SecurityAuditScreen(
              viewModel = viewModel,
              profile = profile,
              faceEmbedding = (faceEmbeddingState as? UiState.Success)?.data,
              auditLogsState = auditLogsState,
              lastReauthMs = lastReauthMs,
              errorMessage = blockedErrorMessage,
              successMessage = actionMessage,
              isBusy = isBusy,
              onClearMessages = viewModel::clearMessages,
              onSignOut = onSignOut,
            )
          }
        }
      }
    }
  }
}
