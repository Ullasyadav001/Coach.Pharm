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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.PassStatus
import com.example.data.model.PharmacyVerificationBundle
import com.example.data.model.Prescription
import com.example.data.model.PrescriptionStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.ClinicalBannerAlert
import com.example.ui.components.FaceScannerModal
import com.example.ui.components.LegalCertificateSealCard
import com.example.ui.components.QrScannerModal
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.BlockedCrimsonContainer
import com.example.ui.theme.DoctorCobalt
import com.example.ui.theme.OnBlockedCrimsonContainer
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldContainer
import com.example.ui.viewmodel.CoachPharmViewModel

@Composable
fun PharmacyVerificationScreen(
  viewModel: CoachPharmViewModel,
  profile: UserProfile,
  bundle: PharmacyVerificationBundle?,
  dispensedHistoryState: UiState<List<Prescription>>,
  counterFaceMatchScore: Double?,
  errorMessage: String?,
  successMessage: String?,
  isBusy: Boolean,
  onClearMessages: () -> Unit,
  onNavigateToSecurity: () -> Unit,
) {
  val isPharmacist = profile.parsedRole() == UserRole.PHARMACIST && profile.hasValidLegalCertificate()
  var passCodeInput by remember { mutableStateOf("") }
  var showQrScanner by remember { mutableStateOf(false) }
  var showCounterFaceScan by remember { mutableStateOf(false) }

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
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Pharmacy Verification", style = MaterialTheme.typography.headlineSmall)
            Text(
              text = profile.licenseNumber?.let { "Pharmacist License: $it • Isolated Dispensary" } ?: "Pharmacist certificate required",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          RoleBadge(role = profile.parsedRole())
        }
      }

      item {
        ClinicalBannerAlert(
          errorMessage = errorMessage,
          successMessage = successMessage,
          onDismiss = onClearMessages,
        )
      }

      item {
        LegalCertificateSealCard(profile = profile)
      }

      if (!isPharmacist) {
        item {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth().testTag("pharmacist_role_gate"),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                  text = "Legally Certified Pharmacist Required",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
              Text(
                text = "Upload your Pharmacy Council certificate and accept the legal attestation in Security to verify patient QR passes and dispense authorized refills.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
              Button(onClick = onNavigateToSecurity) {
                Text("Verify Certificate in Security")
              }
            }
          }
        }
        return@LazyColumn
      }

      // Scan or Enter Patient Pickup Pass
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("Verify Patient Pickup Pass", style = MaterialTheme.typography.titleLarge)
            Button(
              onClick = { showQrScanner = true },
              modifier = Modifier.fillMaxWidth().testTag("scan_qr_pass_btn"),
            ) {
              Icon(Icons.Default.QrCodeScanner, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("Scan Patient QR Pass")
            }
            OutlinedTextField(
              value = passCodeInput,
              onValueChange = { passCodeInput = it },
              label = { Text("Or Enter Pass Code (e.g. RXPASS_A1B2C3D4)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("manual_pass_code_input"),
            )
            OutlinedButton(
              onClick = { viewModel.verifyPharmacyPass(passCodeInput) },
              enabled = !isBusy && passCodeInput.isNotBlank(),
              modifier = Modifier.fillMaxWidth().testTag("lookup_pass_btn"),
            ) {
              Icon(Icons.Default.Search, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Verify Pass & Doctor Signature")
            }
          }
        }
      }

      if (bundle != null) {
        item {
          val rx = bundle.prescription
          val pass = bundle.pass
          val canDispense = rx.doctorSigned &&
            rx.parsedStatus() == PrescriptionStatus.ACTIVE &&
            rx.refillsRemaining > 0L &&
            pass.parsedStatus() == PassStatus.ACTIVE &&
            System.currentTimeMillis() <= pass.expiresAtEpochMs

          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth().testTag("verified_bundle_card"),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(rx.patientName, style = MaterialTheme.typography.titleLarge)
                  Text(
                    text = "Pass ${pass.passCode} • ${pass.parsedStatus().label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                StatusPill(
                  text = if (canDispense) "READY TO DISPENSE" else pass.parsedStatus().label.uppercase(),
                  containerColor = if (canDispense) VerifiedEmeraldContainer else BlockedCrimsonContainer,
                  contentColor = if (canDispense) OnVerifiedEmeraldContainer else OnBlockedCrimsonContainer,
                  icon = if (canDispense) Icons.Default.VerifiedUser else Icons.Default.Lock,
                )
              }

              Text(
                text = "Doctor Seal: ${rx.doctorName} (${rx.doctorLicense}) • Sig ${rx.signatureHash.take(14)}…",
                style = MaterialTheme.typography.bodyMedium,
                color = DoctorCobalt,
              )
              Text(
                text = "Authorized Refills Remaining: ${rx.refillsRemaining} of ${rx.refillLimit} (Dispensed: ${rx.dispensedCount})",
                style = MaterialTheme.typography.titleMedium,
              )

              HorizontalDivider()

              bundle.items.forEach { item ->
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(Icons.Default.Medication, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                  Column {
                    Text("${item.medicineName} • ${item.dosage}", style = MaterialTheme.typography.labelLarge)
                    Text("${item.frequency} • ${item.durationDays} days", style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }

              HorizontalDivider()

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Pass Face Score: ${(pass.faceMatchScore * 100).toInt()}%",
                  style = MaterialTheme.typography.labelLarge,
                )
                counterFaceMatchScore?.let { score ->
                  StatusPill(
                    text = "COUNTER MATCH ${(score * 100).toInt()}%",
                    containerColor = VerifiedEmeraldContainer,
                    contentColor = OnVerifiedEmeraldContainer,
                    icon = Icons.Default.CheckCircle,
                  )
                }
              }

              if (bundle.patientFaceEmbedding != null && canDispense) {
                OutlinedButton(
                  onClick = { showCounterFaceScan = true },
                  modifier = Modifier.fillMaxWidth().testTag("counter_face_match_btn"),
                ) {
                  Icon(Icons.Default.Face, contentDescription = null)
                  Spacer(Modifier.width(6.dp))
                  Text("Run Live Counter Face Verification")
                }
              }

              Button(
                onClick = { viewModel.dispenseRefill(profile) },
                enabled = !isBusy && canDispense,
                modifier = Modifier.fillMaxWidth().testTag("dispense_refill_btn"),
              ) {
                Icon(Icons.Default.LocalPharmacy, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                  if (rx.refillsRemaining <= 0L) "No Refills Remaining"
                  else "Dispense 1 Authorized Refill"
                )
              }
            }
          }
        }
      }

      val dispensed = (dispensedHistoryState as? UiState.Success)?.data.orEmpty()
      if (dispensed.isNotEmpty()) {
        item {
          Text("Dispensed Refill History (${dispensed.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(dispensed, key = { it.id }) { rx ->
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Default.LocalPharmacy, contentDescription = null, tint = VerifiedEmerald)
              Column(modifier = Modifier.weight(1f)) {
                Text("${rx.patientName} — ${rx.diagnosis}", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Signed by ${rx.doctorName} (${rx.doctorLicense}) • Dispensed ${rx.dispensedCount}/${rx.refillLimit}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showQrScanner) {
    QrScannerModal(
      onDismiss = { showQrScanner = false },
      onQrScanned = { rawQr ->
        showQrScanner = false
        passCodeInput = rawQr
        viewModel.verifyPharmacyPass(rawQr)
      },
    )
  }

  val emb = bundle?.patientFaceEmbedding
  if (showCounterFaceScan && emb != null) {
    FaceScannerModal(
      isEnrollment = false,
      targetEmbedding = emb.embeddingVector,
      onDismiss = { showCounterFaceScan = false },
      onVerified = { score ->
        showCounterFaceScan = false
        viewModel.recordCounterFaceMatch(score)
      },
    )
  }
}
