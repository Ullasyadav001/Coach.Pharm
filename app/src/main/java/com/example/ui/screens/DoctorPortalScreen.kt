package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ConsultationRequest
import com.example.data.model.ConsultationStatus
import com.example.data.model.PatientDirectoryEntry
import com.example.data.model.Prescription
import com.example.data.model.PrescriptionUpload
import com.example.data.model.UiState
import com.example.data.model.UploadStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.PrescribedMedicineDraft
import com.example.ui.components.ClinicalBannerAlert
import com.example.ui.components.LegalCertificateSealCard
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.BlockedCrimson
import com.example.ui.theme.DoctorCobalt
import com.example.ui.theme.DoctorCobaltContainer
import com.example.ui.theme.OnDoctorCobaltContainer
import com.example.ui.theme.OnPendingAmberContainer
import com.example.ui.theme.PendingAmberContainer
import com.example.ui.viewmodel.CoachPharmViewModel

@Composable
fun DoctorPortalScreen(
  viewModel: CoachPharmViewModel,
  profile: UserProfile,
  doctorPrescriptionsState: UiState<List<Prescription>>,
  pendingUploadsState: UiState<List<PrescriptionUpload>>,
  openConsultationsState: UiState<List<ConsultationRequest>>,
  careTeamPatients: List<PatientDirectoryEntry>,
  lookedUpPatient: PatientDirectoryEntry?,
  errorMessage: String?,
  successMessage: String?,
  isBusy: Boolean,
  onClearMessages: () -> Unit,
  onNavigateToSecurity: () -> Unit,
) {
  val isDoctor = profile.parsedRole() == UserRole.DOCTOR && profile.hasValidLegalCertificate()

  var patientUidInput by remember { mutableStateOf("") }
  var patientNameInput by remember { mutableStateOf("") }
  var diagnosisInput by remember { mutableStateOf("") }
  var notesInput by remember { mutableStateOf("") }
  var refillLimit by remember { mutableIntStateOf(2) }
  var expiryDays by remember { mutableIntStateOf(30) }

  var medNameInput by remember { mutableStateOf("") }
  var medDosageInput by remember { mutableStateOf("") }
  var medFreqInput by remember { mutableStateOf("Twice daily") }
  var medDaysInput by remember { mutableStateOf("10") }
  var medInstrInput by remember { mutableStateOf("") }
  val draftMedicines = remember { mutableStateListOf<PrescribedMedicineDraft>() }

  var reviewingUpload by remember { mutableStateOf<PrescriptionUpload?>(null) }
  var reviewingConsultation by remember { mutableStateOf<ConsultationRequest?>(null) }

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
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_doctor_portal),
            contentDescription = stringResource(R.string.doctor_portal_desc),
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(52.dp)
              .clip(CircleShape),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("Doctor Prescription Portal", style = MaterialTheme.typography.headlineSmall)
            Text(
              text = profile.licenseNumber?.let { "Verified License: $it • Network Triage Active" } ?: "Doctor certificate required",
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

      if (!isDoctor) {
        item {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth().testTag("doctor_role_gate"),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                  text = stringResource(R.string.doctor_required_error),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
              Text(
                text = "Complete your legal Medical Council certificate upload and attestation in Security to review patient tablet inquiries and sign prescriptions.",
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

      // Network-Wide Patient Tablet Suggestion & Consultation Queue
      val openConsultations = (openConsultationsState as? UiState.Success)?.data
        ?.filter { it.parsedStatus() == ConsultationStatus.OPEN_FOR_DOCTOR_REVIEW }
        .orEmpty()

      item {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.MedicalServices, contentDescription = null, tint = DoctorCobalt)
          Text(
            text = "Network Tablet Suggestions & Inquiries (${openConsultations.size})",
            style = MaterialTheme.typography.titleLarge,
          )
        }
      }

      if (openConsultations.isEmpty()) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No open patient tablet suggestions across the network right now.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(openConsultations, key = { it.id }) { req ->
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth().testTag("consultation_card_${req.id}"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "${req.patientName} • Suggested: ${req.suggestedTablet}",
                  style = MaterialTheme.typography.titleMedium,
                  modifier = Modifier.weight(1f),
                )
                StatusPill(
                  text = "OPEN INQUIRY",
                  containerColor = DoctorCobaltContainer,
                  contentColor = OnDoctorCobaltContainer,
                )
              }
              Text("Symptoms: ${req.symptoms}", style = MaterialTheme.typography.bodyMedium)
              req.suggestedDosage?.let {
                Text("Requested strength: $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              req.patientNotes?.let {
                Text("Patient notes: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = {
                    reviewingConsultation = req
                    reviewingUpload = null
                    patientUidInput = req.patientUid
                    patientNameInput = req.patientName
                    diagnosisInput = req.symptoms.take(120)
                    medNameInput = req.suggestedTablet
                    medDosageInput = req.suggestedDosage.orEmpty().ifBlank { "500mg" }
                  },
                  modifier = Modifier.weight(1f).testTag("review_consult_btn_${req.id}"),
                ) {
                  Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Review & Prescribe")
                }
                OutlinedButton(
                  onClick = {
                    viewModel.declineConsultation(
                      requestId = req.id,
                      doctorProfile = profile,
                      reason = "Medication not clinically indicated without in-person exam",
                    )
                  },
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = BlockedCrimson),
                  modifier = Modifier.weight(1f).testTag("decline_consult_btn_${req.id}"),
                ) {
                  Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Decline")
                }
              }
            }
          }
        }
      }

      // Issue New Signed Prescription Form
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
              Icon(Icons.Default.Draw, contentDescription = null, tint = DoctorCobalt)
              Text(
                text = when {
                  reviewingConsultation != null -> "Signing Rx for Inquiry (${reviewingConsultation?.patientName})"
                  reviewingUpload != null -> "Signing Rx for Upload (${reviewingUpload?.patientName})"
                  else -> "Issue Digitally Signed Prescription"
                },
                style = MaterialTheme.typography.titleLarge,
              )
            }

            if (careTeamPatients.isNotEmpty()) {
              Text("Care Team Patients", style = MaterialTheme.typography.labelLarge)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                careTeamPatients.take(3).forEach { pat ->
                  FilterChip(
                    selected = patientUidInput == pat.userId,
                    onClick = {
                      patientUidInput = pat.userId
                      patientNameInput = pat.displayName
                    },
                    label = { Text(pat.displayName) },
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = patientUidInput,
                onValueChange = { patientUidInput = it },
                label = { Text("Patient UID") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("doctor_patient_uid_input"),
              )
              IconButton(
                onClick = { viewModel.lookupPatient(patientUidInput) },
                modifier = Modifier.testTag("doctor_lookup_patient_btn"),
              ) {
                Icon(Icons.Default.Search, contentDescription = "Lookup patient")
              }
            }

            lookedUpPatient?.let { pat ->
              if (pat.userId == patientUidInput.trim()) {
                patientNameInput = pat.displayName
                StatusPill(
                  text = "Matched: ${pat.displayName} (Face ${if (pat.faceEnrolled) "Enrolled" else "Pending"})",
                  containerColor = DoctorCobaltContainer,
                  contentColor = OnDoctorCobaltContainer,
                  icon = Icons.Default.VerifiedUser,
                )
              }
            }

            OutlinedTextField(
              value = patientNameInput,
              onValueChange = { patientNameInput = it },
              label = { Text("Patient Full Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
              value = diagnosisInput,
              onValueChange = { diagnosisInput = it },
              label = { Text("Clinical Diagnosis / Indication") },
              placeholder = { Text("e.g. Acute Bacterial Sinusitis") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("doctor_diagnosis_input"),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = refillLimit.toString(),
                onValueChange = { refillLimit = it.toIntOrNull()?.coerceIn(1, 12) ?: 1 },
                label = { Text("Refills (1-12)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = expiryDays.toString(),
                onValueChange = { expiryDays = it.toIntOrNull()?.coerceIn(1, 365) ?: 30 },
                label = { Text("Valid Days") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }

            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text("Prescribed Medicines", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
              value = medNameInput,
              onValueChange = { medNameInput = it },
              label = { Text("Medicine Name") },
              placeholder = { Text("e.g. Amoxicillin") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("doctor_med_name_input"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = medDosageInput,
                onValueChange = { medDosageInput = it },
                label = { Text("Dosage") },
                placeholder = { Text("500mg") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("doctor_med_dosage_input"),
              )
              OutlinedTextField(
                value = medFreqInput,
                onValueChange = { medFreqInput = it },
                label = { Text("Frequency") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = medDaysInput,
                onValueChange = { medDaysInput = it },
                label = { Text("Days") },
                singleLine = true,
                modifier = Modifier.weight(0.4f),
              )
              OutlinedTextField(
                value = medInstrInput,
                onValueChange = { medInstrInput = it },
                label = { Text("Instructions") },
                singleLine = true,
                modifier = Modifier.weight(0.6f),
              )
            }

            OutlinedButton(
              onClick = {
                if (medNameInput.isNotBlank() && medDosageInput.isNotBlank()) {
                  draftMedicines.add(
                    PrescribedMedicineDraft(
                      medicineName = medNameInput.trim(),
                      dosage = medDosageInput.trim(),
                      frequency = medFreqInput.trim().ifEmpty { "Daily" },
                      durationDays = medDaysInput.toIntOrNull()?.coerceIn(1, 365) ?: 7,
                      instructions = medInstrInput.trim().takeIf { it.isNotEmpty() },
                    )
                  )
                  medNameInput = ""
                  medDosageInput = ""
                  medInstrInput = ""
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("doctor_add_med_item_btn"),
            ) {
              Icon(Icons.Default.Add, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Add Medicine to Prescription")
            }

            draftMedicines.forEachIndexed { idx, draft ->
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${draft.medicineName} • ${draft.dosage}", style = MaterialTheme.typography.labelLarge)
                    Text("${draft.frequency} • ${draft.durationDays} days", style = MaterialTheme.typography.bodyMedium)
                  }
                  IconButton(onClick = { draftMedicines.removeAt(idx) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove item")
                  }
                }
              }
            }

            OutlinedTextField(
              value = notesInput,
              onValueChange = { notesInput = it },
              label = { Text("Doctor Clinical Notes (optional)") },
              modifier = Modifier.fillMaxWidth(),
            )

            Button(
              onClick = {
                val itemsToIssue = if (draftMedicines.isNotEmpty()) {
                  draftMedicines.toList()
                } else if (medNameInput.isNotBlank() && medDosageInput.isNotBlank()) {
                  listOf(
                    PrescribedMedicineDraft(
                      medicineName = medNameInput.trim(),
                      dosage = medDosageInput.trim(),
                      frequency = medFreqInput.trim().ifEmpty { "Daily" },
                      durationDays = medDaysInput.toIntOrNull()?.coerceIn(1, 365) ?: 7,
                      instructions = medInstrInput.trim().takeIf { it.isNotEmpty() },
                    )
                  )
                } else {
                  emptyList()
                }
                viewModel.issueDoctorPrescription(
                  doctorProfile = profile,
                  patientUid = patientUidInput,
                  patientName = patientNameInput,
                  diagnosis = diagnosisInput,
                  notes = notesInput,
                  refillLimit = refillLimit,
                  expiryDays = expiryDays,
                  items = itemsToIssue,
                  approvingUploadId = reviewingUpload?.id,
                  approvingConsultationId = reviewingConsultation?.id,
                  onSuccess = {
                    diagnosisInput = ""
                    notesInput = ""
                    medNameInput = ""
                    medDosageInput = ""
                    draftMedicines.clear()
                    reviewingUpload = null
                    reviewingConsultation = null
                  },
                )
              },
              enabled = !isBusy &&
                patientUidInput.isNotBlank() &&
                patientNameInput.isNotBlank() &&
                diagnosisInput.isNotBlank() &&
                (draftMedicines.isNotEmpty() || (medNameInput.isNotBlank() && medDosageInput.isNotBlank())),
              modifier = Modifier.fillMaxWidth().testTag("doctor_issue_rx_btn"),
            ) {
              Icon(Icons.Default.VerifiedUser, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(
                when {
                  reviewingConsultation != null -> "Prescribe & Resolve Inquiry"
                  reviewingUpload != null -> "Verify Upload & Sign Prescription"
                  else -> "Digitally Sign & Issue Prescription"
                }
              )
            }
          }
        }
      }

      // Network Pending Uploads Queue
      val pendingUploads = (pendingUploadsState as? UiState.Success)?.data
        ?.filter { it.parsedStatus() == UploadStatus.PENDING_DOCTOR_VERIFICATION }
        .orEmpty()

      item {
        Text(
          text = "Pending External Prescription Reviews (${pendingUploads.size})",
          style = MaterialTheme.typography.titleLarge,
        )
      }

      if (pendingUploads.isEmpty()) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No external patient uploads awaiting verification.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(pendingUploads, key = { it.id }) { upload ->
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(upload.documentTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusPill(
                  text = "PENDING REVIEW",
                  containerColor = PendingAmberContainer,
                  contentColor = OnPendingAmberContainer,
                )
              }
              Text(
                text = "Patient: ${upload.patientName} • Type: ${upload.documentMimeType}",
                style = MaterialTheme.typography.bodyMedium,
              )
              upload.patientNote?.let {
                Text("Patient note: $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = {
                    reviewingUpload = upload
                    reviewingConsultation = null
                    patientUidInput = upload.patientUid
                    patientNameInput = upload.patientName
                    if (diagnosisInput.isBlank()) {
                      diagnosisInput = "Verified from ${upload.documentTitle}"
                    }
                  },
                  modifier = Modifier.weight(1f).testTag("doctor_load_upload_btn_${upload.id}"),
                ) {
                  Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Approve & Sign")
                }
                OutlinedButton(
                  onClick = { viewModel.rejectUpload(upload.id, "Requires legible prescriber license") },
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = BlockedCrimson),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Reject")
                }
              }
            }
          }
        }
      }

      // Doctor's Issued Prescriptions
      val issued = (doctorPrescriptionsState as? UiState.Success)?.data.orEmpty()
      if (issued.isNotEmpty()) {
        item {
          Text("Issued Digital Prescriptions (${issued.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(issued, key = { it.id }) { rx ->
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
              Icon(Icons.Default.LocalHospital, contentDescription = null, tint = DoctorCobalt)
              Column(modifier = Modifier.weight(1f)) {
                Text("${rx.patientName} — ${rx.diagnosis}", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Refills left: ${rx.refillsRemaining}/${rx.refillLimit} • Status: ${rx.parsedStatus().label}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}
