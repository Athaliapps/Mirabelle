package com.mirabelle.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.files.ArchiveFileError
import com.mirabelle.app.i18n.AppLanguage
import com.mirabelle.app.i18n.LanguageState
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.ArchiveImportSummaryDto
import com.mirabelle.shared.dto.ImportModeDto
import com.mirabelle.shared.usecase.ExportArchiveUseCase
import com.mirabelle.shared.usecase.GetRecipesUseCase
import com.mirabelle.shared.usecase.GetUserSettingsUseCase
import com.mirabelle.shared.usecase.ImportArchiveUseCase
import com.mirabelle.shared.usecase.UpdateUserSettingsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.settings_archive_file_error
import mirabelle.composeapp.generated.resources.settings_archive_too_large
import mirabelle.composeapp.generated.resources.settings_archive_unavailable
import mirabelle.composeapp.generated.resources.settings_export_error
import mirabelle.composeapp.generated.resources.settings_import_error
import mirabelle.composeapp.generated.resources.settings_import_success
import mirabelle.composeapp.generated.resources.settings_language_save_error
import mirabelle.composeapp.generated.resources.settings_replace_success

data class SettingsUiState(
    val selectedLanguage: AppLanguage = LanguageState.current,
    val isExporting: Boolean = false,
    val isImporting: Boolean = false,
    val isReplacing: Boolean = false,
    val languageError: UiText? = null,
    val exportedArchive: ByteArray? = null,
    val importSummary: ArchiveImportSummaryDto? = null,
    val archiveMessage: UiText? = null,
    val archiveError: UiText? = null,
    val dataRevision: Int = 0,
    val missingImageCount: Int? = null,
)

class SettingsViewModel(
    private val exportArchiveUseCase: ExportArchiveUseCase,
    private val importArchiveUseCase: ImportArchiveUseCase,
    private val getUserSettings: GetUserSettingsUseCase,
    private val updateUserSettings: UpdateUserSettingsUseCase,
    private val getRecipes: GetRecipesUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()
    private var languageSaveJob: Job? = null
    private var languageRequestVersion = 0

    init {
        loadUserSettings()
    }

    fun refreshMissingImageCount() {
        viewModelScope.launch {
            try {
                val count = getRecipes().count { it.image == null }
                _state.update { it.copy(missingImageCount = count) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(missingImageCount = null) }
            }
        }
    }

    fun selectLanguage(language: AppLanguage) {
        val previous = LanguageState.current
        val requestVersion = ++languageRequestVersion
        languageSaveJob?.cancel()
        _state.update { it.copy(selectedLanguage = language, languageError = null) }
        languageSaveJob =
            viewModelScope.launch {
                try {
                    val saved = updateUserSettings(language.code)
                    if (requestVersion == languageRequestVersion) {
                        val savedLanguage = AppLanguage.fromCode(saved.language)
                        LanguageState.select(savedLanguage)
                        _state.update {
                            it.copy(selectedLanguage = savedLanguage, languageError = null)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (requestVersion == languageRequestVersion) {
                        LanguageState.select(previous)
                        _state.update {
                            it.copy(
                                selectedLanguage = previous,
                                languageError =
                                    UiText(
                                        Res.string.settings_language_save_error,
                                        e.message.orEmpty(),
                                    ),
                            )
                        }
                    }
                }
            }
    }

    private fun loadUserSettings() {
        val requestVersion = languageRequestVersion
        viewModelScope.launch {
            runCatching { getUserSettings() }
                .onSuccess { settings ->
                    if (requestVersion == languageRequestVersion) {
                        val language = AppLanguage.fromCode(settings.language)
                        LanguageState.select(language)
                        _state.update { it.copy(selectedLanguage = language, languageError = null) }
                    }
                }
        }
    }

    fun exportArchive() {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isExporting = true,
                    exportedArchive = null,
                    archiveError = null,
                    archiveMessage = null,
                )
            }
            try {
                val archive = exportArchiveUseCase()
                _state.update { it.copy(isExporting = false, exportedArchive = archive) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isExporting = false,
                        archiveError = UiText(Res.string.settings_export_error, e.message),
                    )
                }
            }
        }
    }

    fun archiveFileFailed(error: ArchiveFileError) {
        _state.update {
            it.copy(
                archiveError =
                    UiText(
                        when (error) {
                            ArchiveFileError.TooLarge -> Res.string.settings_archive_too_large
                            ArchiveFileError.Unavailable -> Res.string.settings_archive_unavailable
                            else -> Res.string.settings_archive_file_error
                        }
                    )
            )
        }
    }

    fun markExportHandled() {
        _state.update { it.copy(exportedArchive = null) }
    }

    fun importArchive(fileName: String, bytes: ByteArray) {
        importArchive(fileName, bytes, ImportModeDto.Merge)
    }

    fun replaceWithArchive(fileName: String, bytes: ByteArray) {
        importArchive(fileName, bytes, ImportModeDto.Replace)
    }

    private fun importArchive(fileName: String, bytes: ByteArray, mode: ImportModeDto) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isImporting = mode == ImportModeDto.Merge,
                    isReplacing = mode == ImportModeDto.Replace,
                    importSummary = null,
                    archiveError = null,
                    archiveMessage = null,
                )
            }
            try {
                val summary = importArchiveUseCase(fileName, bytes, mode)
                _state.update {
                    it.copy(
                        isImporting = false,
                        isReplacing = false,
                        importSummary = summary,
                        archiveMessage =
                            UiText(
                                if (mode == ImportModeDto.Replace)
                                    Res.string.settings_replace_success
                                else Res.string.settings_import_success,
                                "${summary.createdRecipes}",
                                "${summary.createdWines}",
                                "${summary.createdDrinks}",
                                "${summary.createdCocktails}",
                                "${summary.createdDinners}",
                            ),
                        dataRevision = it.dataRevision + 1,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isImporting = false,
                        isReplacing = false,
                        archiveError = UiText(Res.string.settings_import_error, e.message),
                    )
                }
            }
        }
    }
}
