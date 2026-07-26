package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.ArchiveRepository

class ExportArchiveUseCase(private val repository: ArchiveRepository) {
    suspend operator fun invoke(): ByteArray = repository.exportArchive()
}
