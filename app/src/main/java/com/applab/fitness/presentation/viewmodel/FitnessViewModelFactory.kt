package com.applab.fitness.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.applab.fitness.domain.repository.FitnessRepository
import com.applab.fitness.domain.usecase.GetTodayFitnessUseCase

/**
 * Factory for creating FitnessViewModel with dependencies
 */
class FitnessViewModelFactory(
    private val getTodayFitnessUseCase: GetTodayFitnessUseCase,
    private val repository: FitnessRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FitnessViewModel::class.java)) {
            return FitnessViewModel(getTodayFitnessUseCase, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
