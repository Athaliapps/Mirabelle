package com.mirabelle.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.MirabelleRadius
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_add
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_default
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_empty
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_hint
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_label
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun MeasurementTokensScreen(
    onBack: () -> Unit,
    viewModel: MeasurementTokensViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()

    SettingsSubpageLayout(
        title = stringResource(Res.string.settings_measurement_tokens_title),
        hint = stringResource(Res.string.settings_measurement_tokens_hint),
        onBack = onBack,
    ) {
        SettingsPanel(compact = it) {
            SettingsSectionTitle(stringResource(Res.string.settings_measurement_tokens_label))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (it) {
                    OutlinedTextField(
                        value = state.draft,
                        onValueChange = viewModel::updateDraft,
                        label = {
                            Text(stringResource(Res.string.settings_measurement_tokens_label))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = SettingsTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("unit-input"),
                    )
                    Button(
                        onClick = viewModel::addToken,
                        enabled = !state.isSaving,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = Accent,
                                contentColor = Color.White,
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(Res.string.action_add), color = Color.White)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = state.draft,
                            onValueChange = viewModel::updateDraft,
                            label = {
                                Text(stringResource(Res.string.settings_measurement_tokens_label))
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = SettingsTextFieldColors(),
                            modifier = Modifier.weight(1f).testTag("unit-input"),
                        )
                        Button(
                            onClick = viewModel::addToken,
                            enabled = !state.isSaving,
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = Accent,
                                    contentColor = Color.White,
                                ),
                        ) {
                            Text(stringResource(Res.string.action_add), color = Color.White)
                        }
                    }
                }
            }

            SettingsStatusMessage(text = state.error, isError = true)
            SettingsStatusMessage(text = state.message, isError = false)

            if (state.isLoading) {
                CircularProgressIndicator(color = Accent)
            } else if (state.tokens.isEmpty()) {
                Text(
                    stringResource(Res.string.settings_measurement_tokens_empty),
                    fontSize = 13.sp,
                    color = InkTertiary,
                )
            } else {
                state.tokens.forEach { token ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, BorderRule),
                    ) {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                token.token,
                                modifier = Modifier.weight(1f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                            )
                            if (token.isDefault) {
                                Surface(
                                    shape = RoundedCornerShape(MirabelleRadius.pill),
                                    color = CreamBackground,
                                    border = BorderStroke(1.dp, BorderRule),
                                ) {
                                    Text(
                                        stringResource(
                                            Res.string.settings_measurement_tokens_default
                                        ),
                                        modifier =
                                            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        fontSize = 12.sp,
                                        color = InkTertiary,
                                    )
                                }
                            } else {
                                TextButton(
                                    onClick = { viewModel.deleteToken(token.token) },
                                    modifier = Modifier.testTag("unit-delete-${token.token}"),
                                    enabled = !state.isSaving,
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = null,
                                        tint = Accent,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
