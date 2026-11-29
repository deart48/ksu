package com.example.myvoronesh.features.profile

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myvoronesh.R
import com.example.myvoronesh.core.ui.theme.OnYellow
import com.example.myvoronesh.core.ui.theme.Yelloww
import com.example.myvoronesh.features.profile.models.Profile
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun EditProfileDialog(
    currentProfile: Profile,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
    isSaving: Boolean
) {
    var name by rememberSaveable(currentProfile.name) {
        mutableStateOf(currentProfile.name)
    }

    var birthDate by remember(currentProfile.birthDate) {
        mutableStateOf(
            TextFieldValue(
                text = currentProfile.birthDate,
                selection = TextRange(currentProfile.birthDate.length)
            )
        )
    }

    var email by rememberSaveable(currentProfile.email) {
        mutableStateOf(currentProfile.email)
    }

    var nameError by remember { mutableStateOf<String?>(null) }
    var birthDateError by remember { mutableStateOf<String?>(null) }

    val nameRequiredMsg = stringResource(R.string.edit_profile_name_required)
    val incompleteDateMsg = stringResource(R.string.edit_profile_birth_date_incomplete)
    val invalidDateMsg = stringResource(R.string.edit_profile_birth_date_invalid)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        cursorColor = MaterialTheme.colorScheme.primary
    )

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(4.dp, Yelloww),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.edit_profile_title),
                    fontFamily = FontFamily(Font(R.font.first)),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = null
                    },
                    label = { Text(stringResource(R.string.edit_profile_name_label)) },
                    placeholder = { Text(stringResource(R.string.edit_profile_name_placeholder)) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSaving,
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    colors = fieldColors,
                    singleLine = true
                )

                OutlinedTextField(
                    value = birthDate,
                    onValueChange = { newValue ->
                        val digits = newValue.text.filter { it.isDigit() }.take(8)
                        val formatted = formatDateInput(digits)
                        val cursorPosition = when {
                            digits.length <= 2 -> digits.length
                            digits.length <= 4 -> digits.length + 1
                            else -> digits.length + 2
                        }.coerceAtMost(formatted.length)

                        birthDate = TextFieldValue(
                            text = formatted,
                            selection = TextRange(cursorPosition)
                        )

                        birthDateError = when {
                            formatted.isBlank() -> null
                            formatted.length < 10 -> incompleteDateMsg
                            !isValidBirthDate(formatted) -> invalidDateMsg
                            else -> null
                        }
                    },
                    label = { Text(stringResource(R.string.edit_profile_birth_date_label)) },
                    placeholder = { Text(stringResource(R.string.edit_profile_birth_date_placeholder)) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSaving,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    isError = birthDateError != null,
                    supportingText = birthDateError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    colors = fieldColors
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.edit_profile_email_label)) },
                    placeholder = { Text(stringResource(R.string.edit_profile_email_placeholder)) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSaving,
                    colors = fieldColors,
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        enabled = !isSaving,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.common_cancel),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = {
                            if (name.trim().isEmpty()) {
                                nameError = nameRequiredMsg
                                return@Button
                            }

                            onSave(
                                name.trim(),
                                birthDate.text.trim(),
                                email.trim()
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        enabled = !isSaving && birthDateError == null,
                        colors = ButtonDefaults.buttonColors(containerColor = Yelloww),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = OnYellow,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.common_save),
                                fontFamily = FontFamily(Font(R.font.first)),
                                color = OnYellow
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatDateInput(digits: String): String {
    return when {
        digits.length <= 2 -> digits
        digits.length <= 4 -> "${digits.substring(0, 2)}.${digits.substring(2)}"
        else -> "${digits.substring(0, 2)}.${digits.substring(2, 4)}.${digits.substring(4)}"
    }
}

@RequiresApi(Build.VERSION_CODES.O)
fun isValidBirthDate(value: String): Boolean {
    return try {
        if (!Regex("""\d{2}\.\d{2}\.\d{4}""").matches(value)) return false

        val formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        val date = LocalDate.parse(value, formatter)

        date.isBefore(LocalDate.now()) &&
            date.isAfter(LocalDate.of(1900, 1, 1))
    } catch (_: Exception) {
        false
    }
}
