package com.applab.fitness.domain.usecase

import com.applab.fitness.data.model.FitnessData
import com.applab.fitness.data.model.Result
import com.applab.fitness.domain.repository.FitnessRepository

/**
 * Use case for getting today's fitness data
 * This encapsulates the business logic for retrieving fitness data
 */
class GetTodayFitnessUseCase(private val repository: FitnessRepository) {

    suspend operator fun invoke(): Result<FitnessData> {
        // Check permissions first
        if (!repository.hasRuntimePermissions()) {
            return Result.Error(SecurityException("Runtime permissions not granted"))
        }

        if (!repository.hasPermissions()) {
            return Result.Error(SecurityException("Google Fit permissions not granted"))
        }

        // Fetch the data
        return repository.getTodayFitnessData()
    }
}
