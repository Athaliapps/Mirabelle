package com.mirabelle.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.files.PickedArchiveFile
import com.mirabelle.app.files.rememberArchiveFilePicker
import com.mirabelle.app.files.rememberArchiveFileSaver
import com.mirabelle.app.i18n.AppLanguage
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.AccentLight
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.WineRed
import com.mirabelle.app.ui.components.MirabelleResponsiveSurface
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_cancel
import mirabelle.composeapp.generated.resources.action_export_archive
import mirabelle.composeapp.generated.resources.action_import_archive
import mirabelle.composeapp.generated.resources.action_logout
import mirabelle.composeapp.generated.resources.action_manage_account
import mirabelle.composeapp.generated.resources.app_tagline
import mirabelle.composeapp.generated.resources.app_version
import mirabelle.composeapp.generated.resources.nav_settings
import mirabelle.composeapp.generated.resources.recipe_images_action
import mirabelle.composeapp.generated.resources.recipe_images_title
import mirabelle.composeapp.generated.resources.settings_import_export_hint
import mirabelle.composeapp.generated.resources.settings_import_export_imported
import mirabelle.composeapp.generated.resources.settings_import_export_title
import mirabelle.composeapp.generated.resources.settings_import_mode_body
import mirabelle.composeapp.generated.resources.settings_import_mode_merge
import mirabelle.composeapp.generated.resources.settings_import_mode_replace
import mirabelle.composeapp.generated.resources.settings_import_mode_title
import mirabelle.composeapp.generated.resources.settings_ingredients_hint
import mirabelle.composeapp.generated.resources.settings_ingredients_title
import mirabelle.composeapp.generated.resources.settings_language_title
import mirabelle.composeapp.generated.resources.settings_manage_account_hint
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_hint
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_title
import mirabelle.composeapp.generated.resources.settings_recipe_images_hint
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsScreen(
    onIngredientsClick: () -> Unit,
    onFindImages: () -> Unit,
    onMeasurementTokensClick: () -> Unit,
    onLogout: () -> Unit,
    onManageAccount: (() -> Unit)? = null,
    onDataChanged: () -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var importCandidate by remember { mutableStateOf<PickedArchiveFile?>(null) }
    val archivePicker =
        rememberArchiveFilePicker(
            onPicked = { picked -> importCandidate = picked },
            onError = viewModel::archiveFileFailed,
        )
    val archiveSaver = rememberArchiveFileSaver(viewModel::archiveFileFailed)

    LaunchedEffect(state.exportedArchive) {
        state.exportedArchive?.let { archive ->
            archiveSaver.save(fileName = "mirabelle-archive.zip", bytes = archive)
            viewModel.markExportHandled()
        }
    }

    LaunchedEffect(state.dataRevision) {
        viewModel.refreshMissingImageCount()
        if (state.dataRevision > 0) onDataChanged()
    }

    importCandidate?.let { picked ->
        ArchiveImportModeDialog(
            fileName = picked.fileName,
            onMerge = {
                importCandidate = null
                viewModel.importArchive(picked.fileName, picked.bytes)
            },
            onReplace = {
                importCandidate = null
                viewModel.replaceWithArchive(picked.fileName, picked.bytes)
            },
            onDismiss = { importCandidate = null },
        )
    }

    MirabelleResponsiveSurface(maxContentWidth = 1040.dp) { compact ->
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = if (compact) 18.dp else 28.dp,
                        vertical = if (compact) 20.dp else 26.dp,
                    ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp),
        ) {
            SettingsHeader(compact = compact)
            onManageAccount?.let { openAccount ->
                SettingsSection(compact = compact, tonal = false) {
                    SettingsNavigationRow(
                        title = stringResource(Res.string.action_manage_account),
                        hint = stringResource(Res.string.settings_manage_account_hint),
                        onClick = openAccount,
                    )
                }
            }
            LanguageSection(
                selectedLanguage = state.selectedLanguage,
                onLanguageSelected = viewModel::selectLanguage,
                error = state.languageError?.asString(),
                compact = compact,
            )
            SettingsSection(compact = compact, tonal = false) {
                SettingsNavigationRow(
                    title =
                        state.missingImageCount?.let {
                            stringResource(Res.string.recipe_images_action, it.toString())
                        } ?: stringResource(Res.string.recipe_images_title),
                    hint = stringResource(Res.string.settings_recipe_images_hint),
                    onClick = onFindImages,
                )
            }
            ImportExportSection(
                state = state,
                compact = compact,
                onExport = viewModel::exportArchive,
                onImport = archivePicker::pickArchive,
            )
            SettingsSection(compact = compact, tonal = false) {
                PortabilityButton(
                    label = stringResource(Res.string.action_logout),
                    isLoading = false,
                    icon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
                    onClick = onLogout,
                    modifier = Modifier.testTag("settings-logout"),
                )
            }
            SettingsSection(compact = compact, tonal = false) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.settings_ingredients_title),
                    hint = stringResource(Res.string.settings_ingredients_hint),
                    onClick = onIngredientsClick,
                )
                Spacer(Modifier.height(10.dp))
                SettingsNavigationRow(
                    title = stringResource(Res.string.settings_measurement_tokens_title),
                    hint = stringResource(Res.string.settings_measurement_tokens_hint),
                    onClick = onMeasurementTokensClick,
                )
            }
            SettingsFooter()
        }
    }
}

@Composable
private fun ImportExportSection(
    state: SettingsUiState,
    compact: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    SettingsSection(compact = compact) {
        SectionTitle(
            text = stringResource(Res.string.settings_import_export_title),
            compact = compact,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(Res.string.settings_import_export_hint),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = InkSecondary,
        )
        Spacer(Modifier.height(14.dp))
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PortabilityButton(
                    label = stringResource(Res.string.action_export_archive),
                    isLoading = state.isExporting,
                    icon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                    onClick = onExport,
                    modifier = Modifier.testTag("settings-export"),
                )
                PortabilityButton(
                    label = stringResource(Res.string.action_import_archive),
                    isLoading = state.isImporting || state.isReplacing,
                    icon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                    onClick = onImport,
                    modifier = Modifier.testTag("settings-import"),
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PortabilityButton(
                    label = stringResource(Res.string.action_export_archive),
                    isLoading = state.isExporting,
                    icon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                    onClick = onExport,
                    modifier = Modifier.weight(1f).testTag("settings-export"),
                )
                PortabilityButton(
                    label = stringResource(Res.string.action_import_archive),
                    isLoading = state.isImporting || state.isReplacing,
                    icon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                    onClick = onImport,
                    modifier = Modifier.weight(1f).testTag("settings-import"),
                )
            }
        }
        state.archiveMessage?.let {
            Spacer(Modifier.height(12.dp))
            Text(it.asString(), fontSize = 13.sp, color = Accent, fontWeight = FontWeight.Bold)
        }
        state.archiveError?.let {
            Spacer(Modifier.height(12.dp))
            Text(it.asString(), fontSize = 13.sp, color = Accent, fontWeight = FontWeight.Bold)
        }
        state.importSummary
            ?.takeIf { it.skippedItems.isNotEmpty() }
            ?.let { summary ->
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(
                        Res.string.settings_import_export_imported,
                        "${summary.skippedItems.size}",
                    ),
                    fontSize = 12.sp,
                    color = InkSecondary,
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    summary.skippedItems.take(5).forEach { skipped ->
                        Text(
                            "${skipped.type}: ${skipped.name} - ${skipped.reason}",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = InkSecondary,
                        )
                    }
                }
            }
    }
}

@Composable
private fun ArchiveImportModeDialog(
    fileName: String,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.settings_import_mode_title)) },
        text = { Text(stringResource(Res.string.settings_import_mode_body, fileName)) },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onReplace) {
                    Text(
                        text = stringResource(Res.string.settings_import_mode_replace),
                        color = WineRed,
                    )
                }
                TextButton(onClick = onMerge) {
                    Text(stringResource(Res.string.settings_import_mode_merge), color = Accent)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

@Composable
private fun PortabilityButton(
    label: String,
    isLoading: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.width(18.dp).height(18.dp),
                strokeWidth = 2.dp,
                color = Color.White,
            )
        } else {
            icon()
        }
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun SettingsHeader(compact: Boolean) {
    Text(
        text = stringResource(Res.string.nav_settings),
        fontSize = if (compact) 38.sp else 46.sp,
        lineHeight = if (compact) 42.sp else 50.sp,
        fontWeight = FontWeight.Bold,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun LanguageSection(
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    error: String?,
    compact: Boolean,
) {
    SettingsSection(compact = compact) {
        SectionTitle(text = stringResource(Res.string.settings_language_title), compact = compact)
        Spacer(Modifier.height(12.dp))
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { language ->
                    LanguageOption(
                        language = language,
                        selected = language == selectedLanguage,
                        onClick = { onLanguageSelected(language) },
                    )
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppLanguage.entries.forEach { language ->
                    LanguageOption(
                        language = language,
                        selected = language == selectedLanguage,
                        onClick = { onLanguageSelected(language) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        error?.let {
            Spacer(Modifier.height(10.dp))
            Text(text = it, fontSize = 13.sp, lineHeight = 18.sp, color = Accent)
        }
    }
}

@Composable
private fun LanguageOption(
    language: AppLanguage,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) Accent else CreamBackground,
        border = BorderStroke(1.dp, if (selected) Accent else BorderRule),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.width(12.dp).height(12.dp),
                shape = CircleShape,
                color = if (selected) Color.White else AccentLight,
                border = BorderStroke(1.dp, if (selected) Color.White else BorderRule),
            ) {}
            Text(
                text = stringResource(language.label),
                modifier = Modifier.weight(1f),
                color = if (selected) Color.White else InkPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SettingsSection(
    compact: Boolean,
    tonal: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 22.dp else 26.dp),
        color = if (tonal) CreamBackground else CardBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(if (compact) 16.dp else 20.dp)) {
            content()
        }
    }
}

@Composable
private fun SectionTitle(text: String, compact: Boolean) {
    Text(
        text = text,
        fontSize = if (compact) 19.sp else 21.sp,
        lineHeight = if (compact) 24.sp else 26.sp,
        fontWeight = FontWeight.Bold,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun SettingsNavigationRow(title: String, hint: String, onClick: () -> Unit) {
    Surface(
        modifier =
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                Spacer(Modifier.height(4.dp))
                Text(hint, fontSize = 13.sp, lineHeight = 18.sp, color = InkSecondary)
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Accent,
            )
        }
    }
}

@Composable
private fun SettingsFooter() {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            platformBuildDescription() ?: stringResource(Res.string.app_version),
            fontSize = 12.sp,
            color = InkTertiary,
        )
        Text(stringResource(Res.string.app_tagline), fontSize = 12.sp, color = InkTertiary)
    }
}
