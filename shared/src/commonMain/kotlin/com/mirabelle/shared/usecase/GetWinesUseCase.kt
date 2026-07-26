package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.WineDto
import com.mirabelle.shared.repository.WineRepository

/**
 * Use case: Fetch all wines with a sort option.
 *
 * Currently just a pass-through to the repository. In the future, you might add caching or data
 * transformation here.
 */
class GetWinesUseCase(private val repository: WineRepository) {
    suspend operator fun invoke(sort: String? = null): List<WineDto> =
        repository.getWines(sort = sort)
}
