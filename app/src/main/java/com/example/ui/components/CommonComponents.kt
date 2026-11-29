package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.theme.DoctorCobalt
import com.example.ui.theme.DoctorCobaltContainer
import com.example.ui.theme.OnDoctorCobaltContainer
import com.example.ui.theme.OnPendingAmberContainer
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.PendingAmberContainer
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldContainer
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun inspectPickedFile(
  context: Context,
  uri: Uri,
  fallbackName: String,
): Pair<String, String> {
  var displayName = fallbackName
  context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
    if (idx >= 0 && cursor.moveToFirst()) {
      displayName = cursor.getString(idx) ?: fallbackName
    }
  }
  val digest = MessageDigest.getInstance("SHA-256")
  context.contentResolver.openInputStream(uri)?.use { stream ->
    val buf = ByteArray(4096)
    var read = stream.read(buf)
    var total = 0
    while (read > 0 && total < 262_144) {
      digest.update(buf, 0, read)
      total += read
      read = stream.read(buf)
    }
  } ?: digest.update(uri.toString().toByteArray())
  val hash = digest.digest().joinToString("") { "%02x".format(it) }.take(32)
  return displayName to hash
}

@Composable
fun RoleBadge(role: UserRole, modifier: Modifier = Modifier) {
  val (bg, fg, icon) = when (role) {
    UserRole.PATIENT -> Triple(
      MaterialTheme.colorScheme.primaryContainer,
      MaterialTheme.colorScheme.onPrimaryContainer,
      Icons.Default.Person,
    )
    UserRole.DOCTOR -> Triple(
      DoctorCobaltContainer,
      OnDoctorCobaltContainer,
      Icons.Default.LocalHospital,
    )
    UserRole.PHARMACIST -> Triple(
      VerifiedEmeraldContainer,
      OnVerifiedEmeraldContainer,
      Icons.Default.LocalPharmacy,
    )
  }
  StatusPill(
    text = role.label.uppercase(),
    containerColor = bg,
    contentColor = fg,
    icon = icon,
    modifier = modifier,
  )
}

@Composable
fun StatusPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  icon: ImageVector? = null,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(50))
      .background(containerColor)
      .padding(horizontal = 10.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(14.dp),
      )
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = contentColor,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

@Composable
fun ClinicalBannerAlert(
  errorMessage: String?,
  successMessage: String?,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 8.dp)
          .testTag("error_banner"),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Default.Block,
            contentDescription = "Blocked action",
            tint = MaterialTheme.colorScheme.error,
          )
          Spacer(Modifier.width(10.dp))
          Text(
            text = errorMessage.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Dismiss error",
              tint = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }
    }

    AnimatedVisibility(visible = !successMessage.isNullOrBlank()) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 8.dp)
          .testTag("success_banner"),
        color = VerifiedEmeraldContainer,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = "Success",
            tint = VerifiedEmerald,
          )
          Spacer(Modifier.width(10.dp))
          Text(
            text = successMessage.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = OnVerifiedEmeraldContainer,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Dismiss notification",
              tint = OnVerifiedEmeraldContainer,
            )
          }
        }
      }
    }
  }
}

@Composable
fun QrCodeMatrixCanvas(
  matrix: Array<BooleanArray>,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .background(Color.White)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
      .padding(10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(168.dp)) {
      val rows = matrix.size
      if (rows == 0) return@Canvas
      val cols = matrix[0].size
      val cellW = size.width / cols
      val cellH = size.height / rows
      for (y in 0 until rows) {
        for (x in 0 until cols) {
          if (matrix[y][x]) {
            drawRect(
              color = Color(0xFF0B131E),
              topLeft = Offset(x * cellW, y * cellH),
              size = Size(cellW + 0.5f, cellH + 0.5f),
            )
          }
        }
      }
    }
  }
}

@Composable
fun ZeroTrustSealCard(
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    shape = MaterialTheme.shapes.medium,
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Default.VerifiedUser,
        contentDescription = null,
        tint = DoctorCobalt,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Icon(
        imageVector = Icons.Default.Shield,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
fun LegalCertificateSealCard(
  profile: UserProfile,
  modifier: Modifier = Modifier,
) {
  val isVerified = profile.hasValidLegalCertificate()
  val expiryText = remember(profile.certificateExpiryMs) {
    profile.certificateExpiryMs?.let {
      SimpleDateFormat("MMM yyyy", Locale.US).format(Date(it))
    } ?: "Not set"
  }
  Surface(
    shape = MaterialTheme.shapes.large,
    color = if (isVerified) VerifiedEmeraldContainer else PendingAmberContainer,
    tonalElevation = 1.dp,
    modifier = modifier.fillMaxWidth().testTag("legal_cert_seal_card"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Default.Badge,
        contentDescription = null,
        tint = if (isVerified) VerifiedEmerald else OnPendingAmberContainer,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (isVerified) {
            "Legally Certified ${profile.parsedRole().label} • ${profile.licenseNumber}"
          } else {
            "Legal Certificate Verification Incomplete"
          },
          style = MaterialTheme.typography.titleSmall,
          color = if (isVerified) OnVerifiedEmeraldContainer else OnPendingAmberContainer,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = if (isVerified) {
            "Authority: ${profile.certificateAuthority} • File: ${profile.certificateFileName} • SHA-256 ${profile.certificateHash?.take(12)}… • Valid thru $expiryText"
          } else {
            "Upload your medical/pharmacy council certificate in Security settings to unlock signing/dispensing."
          },
          style = MaterialTheme.typography.bodySmall,
          color = if (isVerified) OnVerifiedEmeraldContainer else OnPendingAmberContainer,
        )
      }
    }
  }
}

@Composable
fun LegalCertificateFormSection(
  role: UserRole,
  licenseNumber: String,
  onLicenseChange: (String) -> Unit,
  clinicName: String,
  onClinicChange: (String) -> Unit,
  specialty: String,
  onSpecialtyChange: (String) -> Unit,
  certificateAuthority: String,
  onAuthorityChange: (String) -> Unit,
  certificateFileName: String,
  certificateHash: String,
  onCertificatePicked: (fileName: String, fileHash: String) -> Unit,
  expiryDaysValid: String,
  onExpiryDaysChange: (String) -> Unit,
  legalAttestationAccepted: Boolean,
  onAttestationChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  val photoLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    uri?.let { selected ->
      val (name, hash) = inspectPickedFile(context, selected, "${role.name}_Certificate.jpg")
      onCertificatePicked(name, hash)
    }
  }

  val pdfLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    uri?.let { selected ->
      val (name, hash) = inspectPickedFile(context, selected, "${role.name}_Certificate.pdf")
      onCertificatePicked(name, hash)
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Legal Certificate & Council Verification",
      style = MaterialTheme.typography.titleSmall,
      color = DoctorCobalt,
      fontWeight = FontWeight.SemiBold,
    )

    OutlinedTextField(
      value = licenseNumber,
      onValueChange = { onLicenseChange(it.uppercase()) },
      label = {
        Text(
          if (role == UserRole.DOCTOR) "Medical License (e.g. MD-448210)"
          else "Pharmacy License (e.g. RX-901234)"
        )
      },
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("cert_license_input"),
    )

    OutlinedTextField(
      value = clinicName,
      onValueChange = onClinicChange,
      label = {
        Text(
          if (role == UserRole.DOCTOR) "Clinic / Hospital Name"
          else "Registered Pharmacy Name"
        )
      },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )

    if (role == UserRole.DOCTOR) {
      OutlinedTextField(
        value = specialty,
        onValueChange = onSpecialtyChange,
        label = { Text("Clinical Specialty") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    OutlinedTextField(
      value = certificateAuthority,
      onValueChange = onAuthorityChange,
      label = { Text("Issuing Council / Regulatory Authority") },
      placeholder = {
        Text(
          if (role == UserRole.DOCTOR) "e.g. National Medical Commission"
          else "e.g. State Pharmacy Council"
        )
      },
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("cert_authority_input"),
    )

    OutlinedTextField(
      value = expiryDaysValid,
      onValueChange = { input -> onExpiryDaysChange(input.filter { it.isDigit() }.take(4)) },
      label = { Text("Certificate Validity (Days Remaining)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(
        onClick = {
          photoLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        modifier = Modifier
          .weight(1f)
          .testTag("pick_cert_image_btn"),
      ) {
        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Cert Photo")
      }
      OutlinedButton(
        onClick = { pdfLauncher.launch(arrayOf("application/pdf", "image/*")) },
        modifier = Modifier
          .weight(1f)
          .testTag("pick_cert_pdf_btn"),
      ) {
        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Cert PDF")
      }
    }

    if (certificateFileName.isNotBlank() && certificateHash.isNotBlank()) {
      StatusPill(
        text = "Attached: $certificateFileName (SHA-256 ${certificateHash.take(10)}…)",
        containerColor = VerifiedEmeraldContainer,
        contentColor = OnVerifiedEmeraldContainer,
        icon = Icons.Default.CheckCircle,
      )
    } else {
      Text(
        text = "Upload an official license photo or PDF to generate a tamper-evident SHA-256 certificate digest.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Checkbox(
        checked = legalAttestationAccepted,
        onCheckedChange = onAttestationChange,
        modifier = Modifier.testTag("legal_attestation_checkbox"),
      )
      Text(
        text = if (role == UserRole.DOCTOR) {
          "I legally attest that I hold an active medical license and accept clinical liability for every prescription I digitally sign."
        } else {
          "I legally attest that I hold an active pharmacy registration and will dispense only authorized doctor-signed refills."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
    }
  }
}
