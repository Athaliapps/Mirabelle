package com.mirabelle.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.auth.ExternalUrlLauncher
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.shared.dto.AuthModeDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_cancel
import mirabelle.composeapp.generated.resources.action_complete_sign_in
import mirabelle.composeapp.generated.resources.action_manage_account
import mirabelle.composeapp.generated.resources.action_open_browser
import mirabelle.composeapp.generated.resources.action_sign_in
import mirabelle.composeapp.generated.resources.auth_basic_hint
import mirabelle.composeapp.generated.resources.auth_error_generic
import mirabelle.composeapp.generated.resources.auth_hosted_hint
import mirabelle.composeapp.generated.resources.auth_oidc_hint
import mirabelle.composeapp.generated.resources.auth_password
import mirabelle.composeapp.generated.resources.auth_title
import mirabelle.composeapp.generated.resources.auth_username
import org.jetbrains.compose.resources.stringResource

@Composable
fun LoginScreen(state: AuthSessionUiState, viewModel: AuthSessionViewModel) {

    Box(
        modifier =
            Modifier.fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            color = CardBackground,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            shape = RoundedCornerShape(28.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderRule),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(Res.string.auth_title),
                    fontSize = 42.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text =
                        if (state.hosted) stringResource(Res.string.auth_hosted_hint)
                        else
                            when (state.mode) {
                                AuthModeDto.Oidc,
                                AuthModeDto.ExternalJwt -> stringResource(Res.string.auth_oidc_hint)
                                else -> stringResource(Res.string.auth_basic_hint)
                            },
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = InkSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                when (state.mode) {
                    AuthModeDto.Oidc -> OidcLoginControls(state = state, viewModel = viewModel)
                    AuthModeDto.Disabled ->
                        Button(onClick = viewModel::refreshSession) {
                            Text(stringResource(Res.string.action_sign_in))
                        }
                    AuthModeDto.ExternalJwt -> {
                        AuthButton(
                            label = stringResource(Res.string.action_sign_in),
                            isBusy = state.isBusy,
                            icon = {
                                Icon(
                                    Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                )
                            },
                            onClick =
                                if (state.hosted) viewModel::startOidc
                                else viewModel::refreshSession,
                        )
                        if (state.hosted) {
                            if (state.pendingOidcState != null) {
                                TextButton(onClick = viewModel::cancelHostedLogin) {
                                    Text(stringResource(Res.string.action_cancel))
                                }
                            }
                            state.accountManagementUrl?.let { url ->
                                TextButton(
                                    onClick = {
                                        runCatching { ExternalUrlLauncher.open(url) }
                                            .onFailure { viewModel.browserLaunchFailed() }
                                    }
                                ) {
                                    Text(stringResource(Res.string.action_manage_account))
                                }
                            }
                        }
                    }
                    else -> BasicLoginControls(state = state, viewModel = viewModel)
                }
                state.error?.let {
                    Text(
                        text = it.ifBlank { stringResource(Res.string.auth_error_generic) },
                        color = Accent,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun AuthLoadingScreen() {
    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Accent)
    }
}

@Composable
private fun BasicLoginControls(state: AuthSessionUiState, viewModel: AuthSessionViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = state.username,
            onValueChange = viewModel::updateUsername,
            modifier = Modifier.fillMaxWidth().testTag("auth-username"),
            label = { Text(stringResource(Res.string.auth_username)) },
            singleLine = true,
        )
        OutlinedTextField(
            value = state.password,
            onValueChange = viewModel::updatePassword,
            modifier = Modifier.fillMaxWidth().testTag("auth-password"),
            label = { Text(stringResource(Res.string.auth_password)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        AuthButton(
            label = stringResource(Res.string.action_sign_in),
            isBusy = state.isBusy,
            icon = { Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null) },
            onClick = viewModel::loginBasic,
            modifier = Modifier.testTag("auth-login"),
        )
    }
}

@Composable
private fun OidcLoginControls(state: AuthSessionUiState, viewModel: AuthSessionViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        AuthButton(
            label = stringResource(Res.string.action_open_browser),
            isBusy = state.isBusy,
            icon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
            onClick = viewModel::startOidc,
        )
        if (!state.pendingOidcState.isNullOrBlank()) {
            AuthButton(
                label = stringResource(Res.string.action_complete_sign_in),
                isBusy = state.isBusy,
                icon = { Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null) },
                onClick = viewModel::completeOidc,
            )
        }
    }
}

@Composable
private fun AuthButton(
    label: String,
    isBusy: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = !isBusy,
        modifier = modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
    ) {
        if (isBusy) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
        } else {
            icon()
        }
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontWeight = FontWeight.Bold)
    }
}
