package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.model.AuditLog
import com.example.data.model.FaceEmbedding
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.reauthenticateWithGoogle
import com.example.ui.components.ClinicalBannerAlert
import com.example.ui.components.FaceScannerModal
import com.example.ui.components.LegalCertificateFormSection
import com.example.ui.components.LegalCertificateSealCard
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.BlockedCrimson
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.VerifiedEmeraldContainer
import com.example.ui.viewmodel.CoachPharmViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityAuditScreen(
  viewModel: CoachPharmViewModel,
  profile: UserProfile,
  faceEmbedding: FaceEmbedding?,
  auditLogsState: UiState<List<AuditLog>>,
  lastReauthMs: Long,
  errorMessage: String?,
  successMessage: String?,
  isBusy: Boolean,
  onClearMessages: () -> Unit,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val reauthValid = remember(lastReauthMs) { viewModel.hasRecentReauth() }
  var reauthStatusError by remember { mutableStateOf<String?>(null) }
  var showFaceReenrollModal by remember { mutableStateOf(false) }

  var editName by remember(profile) { mutableStateOf(profile.displayName) }
  var editRole by remember(profile) { mutableStateOf(profile.parsedRole()) }
  var editLicense by remember(profile) { mutableStateOf(profile.licenseNumber.orEmpty()) }
  var editClinic by remember(profile) { mutableStateOf(profile.clinicName.orEmpty()) }
  var editSpecialty by remember(profile) { mutableStateOf("Telemedicine & Primary Care") }
  var editAuthority by remember(profile) { mutableStateOf(profile.certificateAuthority.orEmpty()) }
  var editCertFileName by remember(profile) { mutableStateOf(profile.certificateFileName.orEmpty()) }
  var editCertHash by remember(profile) { mutableStateOf(profile.certificateHash.orEmpty()) }
  var editExpiryDays by remember(profile) {
    val days = profile.certificateExpiryMs?.let {
      ((it - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(1L)
    } ?: 365L
    mutableStateOf(days.toString())
  }
  var editAttestation by remember(profile) { mutableStateOf(profile.legalAttestationAccepted) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = 680.dp)
        .fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Security & Audit", style = MaterialTheme.typography.headlineSmall)
            Text(
              text = "Device Trust: ${profile.deviceTrustId} • Isolated ${profile.parsedRole().label} Session",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          RoleBadge(role = profile.parsedRole())
        }
      }

      item {
        ClinicalBannerAlert(
          errorMessage = reauthStatusError ?: errorMessage,
          successMessage = successMessage,
          onDismiss = {
            reauthStatusError = null
            onClearMessages()
          },
        )
      }

      if (profile.parsedRole() != UserRole.PATIENT) {
        item {
          LegalCertificateSealCard(profile = profile)
        }
      }

      // Re-authentication Gate Card
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Credential Re-Authentication", style = MaterialTheme.typography.titleMedium)
              }
              if (reauthValid) {
                StatusPill(
                  text = "VERIFIED (5M)",
                  containerColor = VerifiedEmeraldContainer,
                  contentColor = OnVerifiedEmeraldContainer,
                  icon = Icons.Default.VerifiedUser,
                )
              }
            }
            Text(
              text = "Role switching (which changes your isolated portal), legal certificate updates, or re-enrolling face vectors require fresh Google Credential Manager verification.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
              onClick = {
                reauthStatusError = null
                scope.launch {
                  val res = reauthenticateWithGoogle(context, credentialManager)
                  res.onSuccess {
                    viewModel.markReauthenticated(profile.parsedRole())
                  }.onFailure { err ->
                    reauthStatusError = err.message ?: "Re-authentication failed"
                  }
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("reauth_google_btn"),
            ) {
              Icon(Icons.Default.LockReset, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(if (reauthValid) "Refresh Re-Authentication" else "Re-Authenticate with Google")
            }
          }
        }
      }

      // Face Biometric Vector Card
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Face, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text("Biometric Vector Storage", style = MaterialTheme.typography.titleMedium)
            }
            Text(
              text = if (faceEmbedding != null) {
                "Enrolled: ${faceEmbedding.embeddingVector.size}-dim numerical vector across ${faceEmbedding.anglesCaptured.joinToString(", ")}. Consent granted: ${faceEmbedding.consentGranted}. Raw images stored: 0."
              } else {
                "No face embedding vector enrolled yet."
              },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = {
                if (faceEmbedding != null && !viewModel.hasRecentReauth()) {
                  reauthStatusError = "Re-authentication required before re-enrolling face data"
                } else {
                  showFaceReenrollModal = true
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("reenroll_face_btn"),
            ) {
              Text(if (faceEmbedding != null) "Re-Enroll Face Vector (Requires Re-Auth)" else "Enroll Face Vector")
            }
          }
        }
      }

      // Profile & Role Management (Protected by Re-Auth)
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text("Profile, Role & Legal Certificate (Requires Re-Auth)", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              UserRole.entries.forEach { role ->
                FilterChip(
                  selected = editRole == role,
                  onClick = {
                    editRole = role
                    if (role == UserRole.DOCTOR) {
                      if (!editLicense.startsWith("MD-")) editLicense = "MD-448210"
                      if (editAuthority.isBlank()) editAuthority = "National Medical Commission"
                    } else if (role == UserRole.PHARMACIST) {
                      if (!editLicense.startsWith("RX-")) editLicense = "RX-901234"
                      if (editAuthority.isBlank()) editAuthority = "State Pharmacy Council"
                    }
                  },
                  label = { Text(role.label) },
                  modifier = Modifier.testTag("switch_role_chip_${role.name.lowercase()}"),
                )
              }
            }
            OutlinedTextField(
              value = editName,
              onValueChange = { editName = it },
              label = { Text("Display Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            if (editRole != UserRole.PATIENT) {
              LegalCertificateFormSection(
                role = editRole,
                licenseNumber = editLicense,
                onLicenseChange = { editLicense = it },
                clinicName = editClinic,
                onClinicChange = { editClinic = it },
                specialty = editSpecialty,
                onSpecialtyChange = { editSpecialty = it },
                certificateAuthority = editAuthority,
                onAuthorityChange = { editAuthority = it },
                certificateFileName = editCertFileName,
                certificateHash = editCertHash,
                onCertificatePicked = { name, hash ->
                  editCertFileName = name
                  editCertHash = hash
                },
                expiryDaysValid = editExpiryDays,
                onExpiryDaysChange = { editExpiryDays = it },
                legalAttestationAccepted = editAttestation,
                onAttestationChange = { editAttestation = it },
              )
            }
            Button(
              onClick = {
                if (!viewModel.hasRecentReauth()) {
                  reauthStatusError = "Re-authentication with Google required before changing role or profile"
                } else {
                  val days = editExpiryDays.toLongOrNull()?.coerceAtLeast(1L) ?: 365L
                  val expiryMs = System.currentTimeMillis() + days * 86_400_000L
                  viewModel.saveUserProfile(
                    displayName = editName,
                    role = editRole,
                    licenseNumber = if (editRole == UserRole.PATIENT) null else editLicense,
                    clinicName = if (editRole == UserRole.PATIENT) null else editClinic.ifBlank {
                      if (editRole == UserRole.DOCTOR) "Coach Pharm Telehealth" else "Coach Pharm Dispensary"
                    },
                    specialty = editSpecialty,
                    certificateAuthority = if (editRole == UserRole.PATIENT) null else editAuthority,
                    certificateFileName = if (editRole == UserRole.PATIENT) null else editCertFileName,
                    certificateHash = if (editRole == UserRole.PATIENT) null else editCertHash,
                    certificateExpiryMs = if (editRole == UserRole.PATIENT) null else expiryMs,
                    legalAttestationAccepted = if (editRole == UserRole.PATIENT) false else editAttestation,
                    isExistingUser = true,
                    faceEnrolled = profile.faceEnrolled,
                    faceConsentGranted = profile.faceConsentGranted,
                  )
                }
              },
              enabled = !isBusy,
              modifier = Modifier.fillMaxWidth().testTag("save_role_update_btn"),
            ) {
              Text("Update Role & Legal Credentials")
            }
          }
        }
      }

      item {
        OutlinedButton(
          onClick = onSignOut,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = BlockedCrimson),
          modifier = Modifier.fillMaxWidth().testTag("sign_out_btn"),
        ) {
          Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text("Sign Out")
        }
      }

      item {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text("Immutable Security Audit Log", style = MaterialTheme.typography.titleLarge)
        }
      }

      val logs = (auditLogsState as? UiState.Success)?.data.orEmpty()
      if (logs.isEmpty()) {
        item {
          Text(
            text = "No audit events recorded yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        items(logs, key = { it.id }) { log ->
          val timeLabel = remember(log.createdAt) {
            val d = log.createdAt?.toDate() ?: Date()
            SimpleDateFormat("MMM dd HH:mm", Locale.US).format(d)
          }
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(log.action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("$timeLabel • ${log.actorRole}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Text(log.details, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      }
    }
  }

  if (showFaceReenrollModal) {
    FaceScannerModal(
      isEnrollment = true,
      onDismiss = { showFaceReenrollModal = false },
      onEnrolled = { vector, angles, consent ->
        showFaceReenrollModal = false
        viewModel.saveFaceEnrollment(vector, angles, consent, profile.parsedRole())
      },
    )
  }
}
