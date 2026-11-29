package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.ClinicalBannerAlert
import com.example.ui.components.FaceScannerModal
import com.example.ui.components.LegalCertificateFormSection
import com.example.ui.components.ZeroTrustSealCard
import com.example.ui.viewmodel.CoachPharmViewModel

@Composable
fun OnboardingScreen(
  viewModel: CoachPharmViewModel,
  existingProfile: UserProfile?,
  errorMessage: String?,
  successMessage: String?,
  isBusy: Boolean,
  onClearMessages: () -> Unit,
  onSkipFacePrompt: () -> Unit,
  onSignOut: () -> Unit,
) {
  var displayName by remember(existingProfile) {
    mutableStateOf(
      existingProfile?.displayName?.ifBlank { viewModel.currentUserDisplayName }
        ?: viewModel.currentUserDisplayName.ifBlank { "Coach Pharm User" }
    )
  }
  var selectedRole by remember(existingProfile) {
    mutableStateOf(existingProfile?.parsedRole() ?: UserRole.PATIENT)
  }
  var licenseNumber by remember(existingProfile) {
    mutableStateOf(existingProfile?.licenseNumber.orEmpty())
  }
  var clinicName by remember(existingProfile) {
    mutableStateOf(existingProfile?.clinicName.orEmpty())
  }
  var specialty by remember { mutableStateOf("Telemedicine & Primary Care") }
  var certificateAuthority by remember(existingProfile) {
    mutableStateOf(existingProfile?.certificateAuthority.orEmpty())
  }
  var certificateFileName by remember(existingProfile) {
    mutableStateOf(existingProfile?.certificateFileName.orEmpty())
  }
  var certificateHash by remember(existingProfile) {
    mutableStateOf(existingProfile?.certificateHash.orEmpty())
  }
  var expiryDaysValid by remember { mutableStateOf("365") }
  var legalAttestationAccepted by remember(existingProfile) {
    mutableStateOf(existingProfile?.legalAttestationAccepted ?: false)
  }
  var showFaceEnrollModal by remember { mutableStateOf(false) }

  Scaffold { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 580.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          text = if (existingProfile == null) "Complete Your Clinical Profile" else "Enroll Face ID",
          style = MaterialTheme.typography.headlineMedium,
        )
        Text(
          text = if (existingProfile == null) {
            "Choose your Coach Pharm role. Each role unlocks only its dedicated workspace plus Security (strict RBAC isolation). Doctors and Pharmacists must verify a legal council certificate."
          } else {
            "First-login biometric setup: capture 3 angles to store a numerical face embedding vector for fast check-ins and Pharmacy Pass unlocks."
          },
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ClinicalBannerAlert(
          errorMessage = errorMessage,
          successMessage = successMessage,
          onDismiss = onClearMessages,
        )

        if (existingProfile == null) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text("Account Role (Strict RBAC Workspace)", style = MaterialTheme.typography.titleMedium)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                UserRole.entries.forEach { role ->
                  FilterChip(
                    selected = selectedRole == role,
                    onClick = {
                      selectedRole = role
                      if (role == UserRole.DOCTOR) {
                        if (!licenseNumber.startsWith("MD-")) licenseNumber = "MD-448210"
                        if (certificateAuthority.isBlank()) certificateAuthority = "National Medical Commission"
                      } else if (role == UserRole.PHARMACIST) {
                        if (!licenseNumber.startsWith("RX-")) licenseNumber = "RX-901234"
                        if (certificateAuthority.isBlank()) certificateAuthority = "State Pharmacy Council"
                      }
                    },
                    label = { Text(role.label) },
                    modifier = Modifier.testTag("role_chip_${role.name.lowercase()}"),
                  )
                }
              }

              Text(
                text = when (selectedRole) {
                  UserRole.PATIENT -> "Opens Patient Dashboard + Security only. Can consult doctors & view verified networks."
                  UserRole.DOCTOR -> "Opens Doctor Portal + Security only. Can review tablet suggestions & sign prescriptions."
                  UserRole.PHARMACIST -> "Opens Pharmacy Verification + Security only. Can verify QR passes & dispense refills."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("onboarding_name_input"),
              )

              if (selectedRole != UserRole.PATIENT) {
                LegalCertificateFormSection(
                  role = selectedRole,
                  licenseNumber = licenseNumber,
                  onLicenseChange = { licenseNumber = it },
                  clinicName = clinicName,
                  onClinicChange = { clinicName = it },
                  specialty = specialty,
                  onSpecialtyChange = { specialty = it },
                  certificateAuthority = certificateAuthority,
                  onAuthorityChange = { certificateAuthority = it },
                  certificateFileName = certificateFileName,
                  certificateHash = certificateHash,
                  onCertificatePicked = { name, hash ->
                    certificateFileName = name
                    certificateHash = hash
                  },
                  expiryDaysValid = expiryDaysValid,
                  onExpiryDaysChange = { expiryDaysValid = it },
                  legalAttestationAccepted = legalAttestationAccepted,
                  onAttestationChange = { legalAttestationAccepted = it },
                )
              }

              Button(
                onClick = {
                  val days = expiryDaysValid.toLongOrNull()?.coerceAtLeast(1L) ?: 365L
                  val expiryMs = System.currentTimeMillis() + days * 86_400_000L
                  viewModel.saveUserProfile(
                    displayName = displayName,
                    role = selectedRole,
                    licenseNumber = if (selectedRole == UserRole.PATIENT) null else licenseNumber,
                    clinicName = if (selectedRole == UserRole.PATIENT) null else clinicName.ifBlank {
                      if (selectedRole == UserRole.DOCTOR) "Coach Pharm Telehealth" else "Coach Pharm Dispensary"
                    },
                    specialty = specialty,
                    certificateAuthority = if (selectedRole == UserRole.PATIENT) null else certificateAuthority,
                    certificateFileName = if (selectedRole == UserRole.PATIENT) null else certificateFileName,
                    certificateHash = if (selectedRole == UserRole.PATIENT) null else certificateHash,
                    certificateExpiryMs = if (selectedRole == UserRole.PATIENT) null else expiryMs,
                    legalAttestationAccepted = if (selectedRole == UserRole.PATIENT) false else legalAttestationAccepted,
                    isExistingUser = false,
                    faceEnrolled = false,
                    faceConsentGranted = false,
                  )
                },
                enabled = !isBusy,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("save_profile_button"),
              ) {
                Text(if (isBusy) "Verifying Profile…" else "Continue to Face Enrollment")
              }
            }
          }
        } else {
          ZeroTrustSealCard(
            title = "Signed in as ${existingProfile.displayName} (${existingProfile.parsedRole().label})",
            subtitle = "Zero raw face images are stored. Only an encrypted-at-rest 16-dim geometric vector + consent flag are saved.",
          )

          Button(
            onClick = { showFaceEnrollModal = true },
            enabled = !isBusy,
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("start_face_enrollment_button"),
          ) {
            Icon(Icons.Default.Face, contentDescription = null)
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text("Scan Face (3 Angles)")
          }

          OutlinedButton(
            onClick = onSkipFacePrompt,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("skip_face_prompt_button"),
          ) {
            Text("Skip for Now (Enroll Later)")
          }
        }

        OutlinedButton(
          onClick = onSignOut,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.VerifiedUser, contentDescription = null)
          Spacer(Modifier.padding(horizontal = 4.dp))
          Text("Sign Out & Switch Account")
        }
      }
    }
  }

  if (showFaceEnrollModal && existingProfile != null) {
    FaceScannerModal(
      isEnrollment = true,
      onDismiss = { showFaceEnrollModal = false },
      onEnrolled = { vector, angles, consent ->
        showFaceEnrollModal = false
        viewModel.saveFaceEnrollment(
          embeddingVector = vector,
          anglesCaptured = angles,
          consentGranted = consent,
          role = existingProfile.parsedRole(),
        )
      },
    )
  }
}
