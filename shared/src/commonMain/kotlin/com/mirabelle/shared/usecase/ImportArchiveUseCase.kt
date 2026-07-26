package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.ArchiveImportSummaryDto
import com.mirabelle.shared.dto.ImportModeDto
import com.mirabelle.shared.repository.ArchiveRepository

class ImportArchiveUseCase(private val repository: ArchiveRepository) {
    suspend operator fun invoke(
        fileName: String,
        bytes: ByteArray,
        mode: ImportModeDto = ImportModeDto.Merge,
    ): ArchiveImportSummaryDto = repository.importArchive(fileName, bytes, mode)
}
