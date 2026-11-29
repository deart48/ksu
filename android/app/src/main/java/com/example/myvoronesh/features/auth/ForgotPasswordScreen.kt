package com.example.myvoronesh.features.auth

import android.util.Patterns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myvoronesh.R
import com.example.myvoronesh.core.ui.components.ShadowButton
import com.example.myvoronesh.core.ui.components.ShadowTextField
import com.example.myvoronesh.core.ui.theme.DarkError
import com.example.myvoronesh.core.ui.theme.Yelloww

@Composable
fun ForgotPasswordScreen(
    onBackClick: () -> Unit,
    onSendReset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var email by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var submittedEmail by remember { mutableStateOf<String?>(null) }
    val invalidEmailMessage = stringResource(R.string.forgot_password_invalid_email)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Image(
            painter = painterResource(id = R.drawable.back),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.8f),
            contentScale = ContentScale.Crop
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.forgot_password_title),
                color = Yelloww,
                fontSize = 24.sp,
                fontFamily = FontFamily(Font(R.font.first)),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            Text(
                text = stringResource(R.string.forgot_password_subtitle),
                color = Color.White,
                fontSize = 14.sp,
                fontFamily = FontFamily(Font(R.font.first)),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            )

            ShadowTextField(
                value = email,
                onValueChange = {
                    email = it
                    emailError = null
                    submittedEmail = null
                },
                label = { Text(stringResource(R.string.forgot_password_email_label)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )

            if (emailError != null) {
                Text(
                    text = emailError!!,
                    color = DarkError,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .padding(start = 8.dp, top = 4.dp)
                )
            }

            if (submittedEmail != null) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.forgot_password_sent_message, submittedEmail!!),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            ShadowButton(
                text = stringResource(
                    if (submittedEmail == null) {
                        R.string.forgot_password_send
                    } else {
                        R.string.forgot_password_back_to_login
                    }
                ),
                onClick = {
                    if (submittedEmail != null) {
                        onBackClick()
                    } else {
                        val trimmed = email.trim()
                        if (trimmed.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
                            emailError = invalidEmailMessage
                        } else {
                            onSendReset(trimmed)
                            submittedEmail = trimmed
                        }
                    }
                },
                containerColor = Yelloww,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(onClick = onBackClick) {
                Text(
                    text = stringResource(R.string.common_back_arrow),
                    color = Color.White,
                    fontFamily = FontFamily(Font(R.font.first))
                )
            }
        }
    }
}
