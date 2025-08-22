package com.applab.fitness.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.applab.fitness.data.model.FitnessDataState
import com.applab.fitness.data.model.Result
import com.applab.fitness.domain.repository.FitnessRepository
import com.applab.fitness.domain.usecase.GetTodayFitnessUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for the fitness screen following MVVM pattern
 * Manages UI state and coordinates between UI and domain layer
 */
class FitnessViewModel(
    private val getTodayFitnessUseCase: GetTodayFitnessUseCase,
    private val repository: FitnessRepository
) : ViewModel() {

    companion object {
        private const val TAG = "FitnessViewModel"
    }

    private val _uiState = MutableStateFlow<FitnessDataState>(FitnessDataState.Loading)
    val uiState: StateFlow<FitnessDataState> = _uiState.asStateFlow()

    init {
        Log.d(TAG, "FitnessViewModel initialized")
        checkPermissionsAndLoadData()
    }

    /**
     * Check permissions and load fitness data
     */
    fun checkPermissionsAndLoadData() {
        viewModelScope.launch {
            Log.d(TAG, "Checking permissions and loading data")
            
            _uiState.value = FitnessDataState.Loading
            
            val hasRuntimePermissions = repository.hasRuntimePermissions()
            val hasGoogleFitPermissions = repository.hasPermissions()
            
            Log.d(TAG, "Runtime permissions: $hasRuntimePermissions")
            Log.d(TAG, "Google Fit permissions: $hasGoogleFitPermissions")

            if (!hasRuntimePermissions || !hasGoogleFitPermissions) {
                _uiState.value = FitnessDataState.PermissionRequired
                return@launch
            }

            loadFitnessData()
        }
    }

    /**
     * Load fitness data using the use case
     */
    fun loadFitnessData() {
        viewModelScope.launch {
            Log.d(TAG, "Loading fitness data")
            _uiState.value = FitnessDataState.Loading

            when (val result = getTodayFitnessUseCase()) {
                is Result.Success -> {
                    Log.d(TAG, "Fitness data loaded successfully: ${result.data}")
                    _uiState.value = FitnessDataState.Success(result.data)
                }
                is Result.Error -> {
                    val errorMessage = result.exception.message ?: "Unknown error occurred"
                    Log.e(TAG, "Error loading fitness data: $errorMessage", result.exception)
                    
                    // Check if it's a permission error
                    if (result.exception is SecurityException) {
                        _uiState.value = FitnessDataState.PermissionRequired
                    } else {
                        _uiState.value = FitnessDataState.Error(errorMessage)
                    }
                }
                is Result.Loading -> {
                    _uiState.value = FitnessDataState.Loading
                }
            }
        }
    }

    /**
     * Retry loading data
     */
    fun retry() {
        Log.d(TAG, "Retrying data load")
        checkPermissionsAndLoadData()
    }

    /**
     * Handle permission result
     */
    fun onPermissionResult(granted: Boolean) {
        Log.d(TAG, "Permission result: $granted")
        if (granted) {
            checkPermissionsAndLoadData()
        } else {
            _uiState.value = FitnessDataState.PermissionRequired
        }
    }

    /**
     * Get fitness options for permission requests
     */
    fun getFitnessOptions() = (repository as? com.applab.fitness.data.repository.FitnessRepositoryImpl)?.getFitnessOptions()
}
