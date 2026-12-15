package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.PublicVideoRepository
import com.mirabelle.shared.repository.VideoDownload

class FetchPublicVideoUseCase(private val repository: PublicVideoRepository) {
    suspend operator fun invoke(
        url: String,
        language: String,
        store: suspend (VideoDownload) -> Unit,
    ) = repository.read(url, language, store)
}
