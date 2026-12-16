package com.example.myvoronesh.features.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myvoronesh.core.ui.components.AmbientGlowBackground
import com.example.myvoronesh.core.ui.components.BackIconButton
import com.example.myvoronesh.core.ui.components.DesignInputField
import com.example.myvoronesh.core.ui.components.HighlightPillText
import com.example.myvoronesh.core.ui.components.PasswordInputField
import com.example.myvoronesh.core.ui.components.PrimaryPillButton
import com.example.myvoronesh.core.ui.components.SectionEyebrow
import com.example.myvoronesh.core.ui.components.TonedImage
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.app_name
import myvoronesh.shared.generated.resources.auth_hide_password
import myvoronesh.shared.generated.resources.auth_show_password
import myvoronesh.shared.generated.resources.back
import myvoronesh.shared.generated.resources.common_back
import myvoronesh.shared.generated.resources.forgot_password_back_to_login
import myvoronesh.shared.generated.resources.forgot_password_eyebrow
import myvoronesh.shared.generated.resources.forgot_password_have_token
import myvoronesh.shared.generated.resources.forgot_password_hero
import myvoronesh.shared.generated.resources.forgot_password_identifier_label
import myvoronesh.shared.generated.resources.forgot_password_identifier_placeholder
import myvoronesh.shared.generated.resources.forgot_password_new_password_label
import myvoronesh.shared.generated.resources.forgot_password_reset_cta
import myvoronesh.shared.generated.resources.forgot_password_send
import myvoronesh.shared.generated.resources.forgot_password_sent_message
import myvoronesh.shared.generated.resources.forgot_password_subtitle
import myvoronesh.shared.generated.resources.forgot_password_token_label
import myvoronesh.shared.generated.resources.forgot_password_token_placeholder
import myvoronesh.shared.generated.resources.login_button
import myvoronesh.shared.generated.resources.login_eyebrow
import myvoronesh.shared.generated.resources.login_forgot_password
import myvoronesh.shared.generated.resources.login_hero
import myvoronesh.shared.generated.resources.login_label_login
import myvoronesh.shared.generated.resources.login_label_password
import myvoronesh.shared.generated.resources.login_placeholder_login
import myvoronesh.shared.generated.resources.login_placeholder_password
import myvoronesh.shared.generated.resources.onboarding_login
import myvoronesh.shared.generated.resources.onboarding_register
import myvoronesh.shared.generated.resources.onboarding_subhead
import myvoronesh.shared.generated.resources.onboarding_tagline
import myvoronesh.shared.generated.resources.register_already_have_account
import myvoronesh.shared.generated.resources.register_button
import myvoronesh.shared.generated.resources.register_eyebrow
import myvoronesh.shared.generated.resources.register_hero
import myvoronesh.shared.generated.resources.register_label_login
import myvoronesh.shared.generated.resources.register_label_password
import myvoronesh.shared.generated.resources.register_placeholder_login
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun OnboardingScreen(
    onNavigateToLogin: () -> Unit,
    onNavigateToRegister: () -> Unit
) {
    val tokens = MyVoroneshTheme.colors

    AmbientGlowBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = tokens.card,
                    border = BorderStroke(1.dp, tokens.lineStrong)
                ) {
                    Text(
                        text = stringResource(Res.string.app_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.text,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .border(1.dp, tokens.lineStrong, RoundedCornerShape(32.dp))
                ) {
                    TonedImage(
                        painter = painterResource(Res.drawable.back),
                        contentDescription = stringResource(Res.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        tokens.bg.copy(alpha = 0.86f)
                                    )
                                )
                            )
                    )
                    HighlightPillText(
                        markupText = stringResource(Res.string.onboarding_tagline),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 36.sp,
                            lineHeight = 40.sp
                        ),
                        uppercase = true,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(20.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = stringResource(Res.string.onboarding_subhead),
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.muted
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PrimaryPillButton(
                    text = stringResource(Res.string.onboarding_register),
                    onClick = onNavigateToRegister,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable(onClick = onNavigateToLogin)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(Res.string.onboarding_login),
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.text,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onLoginSuccess: () -> Unit,
    onForgotPassword: () -> Unit,
    onNavigateToRegister: () -> Unit,
    viewModel: LoginViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val tokens = MyVoroneshTheme.colors

    AmbientGlowBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            BackIconButton(
                onClick = onBack,
                contentDescription = stringResource(Res.string.common_back)
            )

            Spacer(modifier = Modifier.height(24.dp))

            SectionEyebrow(text = stringResource(Res.string.login_eyebrow))
            Spacer(modifier = Modifier.height(8.dp))
            HighlightPillText(
                markupText = stringResource(Res.string.login_hero),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 36.sp,
                    lineHeight = 40.sp
                ),
                uppercase = true
            )

            Spacer(modifier = Modifier.height(28.dp))

            DesignInputField(
                value = state.login,
                onValueChange = viewModel::updateLogin,
                label = stringResource(Res.string.login_label_login),
                placeholder = stringResource(Res.string.login_placeholder_login),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            Spacer(modifier = Modifier.height(16.dp))

            PasswordInputField(
                value = state.password,
                onValueChange = viewModel::updatePassword,
                label = stringResource(Res.string.login_label_password),
                placeholder = stringResource(Res.string.login_placeholder_password),
                showPassword = state.showPassword,
                onToggleShowPassword = viewModel::togglePasswordVisibility,
                showPasswordDesc = stringResource(Res.string.auth_show_password),
                hidePasswordDesc = stringResource(Res.string.auth_hide_password),
                keyboardActions = KeyboardActions(onDone = { viewModel.login(onLoginSuccess) })
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = stringResource(Res.string.login_forgot_password),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.muted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onForgotPassword)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            if (!state.error.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                AuthErrorBanner(message = state.error!!)
            }

            Spacer(modifier = Modifier.height(24.dp))

            PrimaryPillButton(
                text = stringResource(Res.string.login_button),
                isLoading = state.isLoading,
                onClick = { viewModel.login(onLoginSuccess) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .clickable(onClick = onNavigateToRegister)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.onboarding_register),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.muted,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun RegistrationScreen(
    onBack: () -> Unit,
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: RegistrationViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val tokens = MyVoroneshTheme.colors

    AmbientGlowBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            BackIconButton(
                onClick = onBack,
                contentDescription = stringResource(Res.string.common_back)
            )

            Spacer(modifier = Modifier.height(24.dp))

            SectionEyebrow(text = stringResource(Res.string.register_eyebrow))
            Spacer(modifier = Modifier.height(8.dp))
            HighlightPillText(
                markupText = stringResource(Res.string.register_hero),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 36.sp,
                    lineHeight = 40.sp
                ),
                uppercase = true
            )

            Spacer(modifier = Modifier.height(28.dp))

            DesignInputField(
                value = state.login,
                onValueChange = viewModel::updateLogin,
                label = stringResource(Res.string.register_label_login),
                placeholder = stringResource(Res.string.register_placeholder_login),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            Spacer(modifier = Modifier.height(16.dp))

            PasswordInputField(
                value = state.password,
                onValueChange = viewModel::updatePassword,
                label = stringResource(Res.string.register_label_password),
                placeholder = stringResource(Res.string.login_placeholder_password),
                showPassword = state.showPassword,
                onToggleShowPassword = viewModel::togglePasswordVisibility,
                showPasswordDesc = stringResource(Res.string.auth_show_password),
                hidePasswordDesc = stringResource(Res.string.auth_hide_password),
                keyboardActions = KeyboardActions(onDone = { viewModel.register(onRegisterSuccess) })
            )

            if (!state.error.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                AuthErrorBanner(message = state.error!!)
            }

            Spacer(modifier = Modifier.height(28.dp))

            PrimaryPillButton(
                text = stringResource(Res.string.register_button),
                isLoading = state.isLoading,
                onClick = { viewModel.register(onRegisterSuccess) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .clickable(onClick = onNavigateToLogin)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.register_already_have_account),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.muted,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit,
    viewModel: ForgotPasswordViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val tokens = MyVoroneshTheme.colors

    AmbientGlowBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            BackIconButton(
                onClick = onBack,
                contentDescription = stringResource(Res.string.common_back)
            )

            Spacer(modifier = Modifier.height(24.dp))

            SectionEyebrow(text = stringResource(Res.string.forgot_password_eyebrow))
            Spacer(modifier = Modifier.height(8.dp))
            HighlightPillText(
                markupText = stringResource(Res.string.forgot_password_hero),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 36.sp,
                    lineHeight = 40.sp
                ),
                uppercase = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(Res.string.forgot_password_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.muted
            )

            Spacer(modifier = Modifier.height(24.dp))

            DesignInputField(
                value = state.identifier,
                onValueChange = viewModel::updateIdentifier,
                label = stringResource(Res.string.forgot_password_identifier_label),
                placeholder = stringResource(Res.string.forgot_password_identifier_placeholder),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            PrimaryPillButton(
                text = stringResource(Res.string.forgot_password_send),
                isLoading = state.isLoading && !state.stepReset,
                onClick = viewModel::requestReset,
                modifier = Modifier.fillMaxWidth()
            )

            if (!state.stepReset) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable(onClick = viewModel::switchToTokenStep)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(Res.string.forgot_password_have_token),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (state.submittedIdentifier != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = tokens.card,
                    border = BorderStroke(1.dp, tokens.success.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = tokens.success,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(
                                Res.string.forgot_password_sent_message,
                                state.submittedIdentifier!!
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.text
                        )
                    }
                }
            }

            if (state.stepReset) {
                Spacer(modifier = Modifier.height(18.dp))
                DesignInputField(
                    value = state.token,
                    onValueChange = viewModel::updateToken,
                    label = stringResource(Res.string.forgot_password_token_label),
                    placeholder = stringResource(Res.string.forgot_password_token_placeholder),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )

                Spacer(modifier = Modifier.height(14.dp))

                PasswordInputField(
                    value = state.newPassword,
                    onValueChange = viewModel::updateNewPassword,
                    label = stringResource(Res.string.forgot_password_new_password_label),
                    placeholder = stringResource(Res.string.login_placeholder_password),
                    showPassword = state.showPassword,
                    onToggleShowPassword = viewModel::togglePasswordVisibility,
                    showPasswordDesc = stringResource(Res.string.auth_show_password),
                    hidePasswordDesc = stringResource(Res.string.auth_hide_password),
                    keyboardActions = KeyboardActions(onDone = { viewModel.submitNewPassword() })
                )

                Spacer(modifier = Modifier.height(16.dp))

                PrimaryPillButton(
                    text = stringResource(Res.string.forgot_password_reset_cta),
                    isLoading = state.isLoading,
                    onClick = viewModel::submitNewPassword,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!state.error.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                AuthErrorBanner(message = state.error!!)
            }

            if (!state.successMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.success.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, tokens.success.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.successMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.success,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = tokens.card2,
                border = BorderStroke(1.dp, tokens.line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = tokens.yellow,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(Res.string.forgot_password_back_to_login),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.text,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.clickable(onClick = onBack)
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    val tokens = MyVoroneshTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tokens.danger.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tokens.danger.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.danger,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}
