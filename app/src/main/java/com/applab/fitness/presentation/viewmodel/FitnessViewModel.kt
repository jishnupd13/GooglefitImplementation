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
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job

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

    private var liveUpdateJob: Job? = null
    private val updateIntervalMs = 300000L // Update every 5 minutes (reduced frequency)
    private var baselineStepCount = 0 // Steps from initial data load
    private var realtimeDeltaSteps = 0 // Additional steps from real-time tracking
    private var lastUIUpdateTime = 0L // For debouncing UI updates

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
            // Note: Real-time tracking starts after data loads, no need for frequent background updates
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
                    baselineStepCount = result.data.steps
                    realtimeDeltaSteps = 0 // Reset delta steps on fresh data load
                    _uiState.value = FitnessDataState.Success(result.data)
                    
                    // Start real-time step tracking
                    startRealTimeStepTracking()
                    
                    // Start occasional background sync for calories/distance (every 5 minutes)
                    startLiveUpdates()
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

    /**
     * Start live updates for fitness data
     */
    private fun startLiveUpdates() {
        stopLiveUpdates() // Stop any existing updates
        
        liveUpdateJob = viewModelScope.launch {
            while (true) {
                delay(updateIntervalMs)
                
                // Only update if we're in success state (don't interrupt loading/error states)
                if (_uiState.value is FitnessDataState.Success) {
                    Log.d(TAG, "Performing live update")
                    loadFitnessDataSilently()
                }
            }
        }
        
        Log.d(TAG, "Live updates started (every ${updateIntervalMs / 1000} seconds)")
    }

    /**
     * Stop live updates
     */
    private fun stopLiveUpdates() {
        liveUpdateJob?.cancel()
        liveUpdateJob = null
        Log.d(TAG, "Live updates stopped")
    }

    /**
     * Load fitness data without changing to loading state (for live updates)
     */
    private fun loadFitnessDataSilently() {
        viewModelScope.launch {
            when (val result = getTodayFitnessUseCase()) {
                is Result.Success -> {
                    // Update baseline but preserve real-time delta steps
                    val newBaseline = result.data.steps
                    val totalSteps = newBaseline + realtimeDeltaSteps
                    
                    Log.d(TAG, "Silent update: New baseline: $newBaseline, " +
                            "Delta: $realtimeDeltaSteps, Total: $totalSteps, Calories: ${result.data.caloriesBurned}")
                    
                    baselineStepCount = newBaseline
                    
                    val updatedData = result.data.copy(
                        steps = totalSteps,
                        timestamp = System.currentTimeMillis()
                    )
                    _uiState.value = FitnessDataState.Success(updatedData)
                }
                is Result.Error -> {
                    Log.d(TAG, "Silent update failed: ${result.exception.message}")
                    // Don't change state on silent update failure, keep showing last good data
                }
                is Result.Loading -> {
                    // Ignore loading state for silent updates
                }
            }
        }
    }

    /**
     * Start real-time step tracking
     */
    private fun startRealTimeStepTracking() {
        viewModelScope.launch {
            val repositoryImpl = repository as? com.applab.fitness.data.repository.FitnessRepositoryImpl
            repositoryImpl?.let { repo ->
                val success = repo.startRealTimeStepTracking { newSteps ->
                    // Add delta steps to our running count
                    realtimeDeltaSteps += newSteps
                    val totalSteps = baselineStepCount + realtimeDeltaSteps
                    
                    Log.d(TAG, "Real-time step update: +$newSteps delta, " +
                            "Baseline: $baselineStepCount, Delta: $realtimeDeltaSteps, Total: $totalSteps")
                    
                    // Debounce UI updates to prevent excessive recomposition
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - lastUIUpdateTime > 2000) { // Update UI max every 2 seconds
                        lastUIUpdateTime = currentTime
                        
                        val currentState = _uiState.value
                        if (currentState is FitnessDataState.Success) {
                            val updatedData = currentState.data.copy(
                                steps = totalSteps,
                                timestamp = currentTime
                            )
                            _uiState.value = FitnessDataState.Success(updatedData)
                        }
                    }
                }
                
                if (success) {
                    Log.d(TAG, "Real-time step tracking started successfully")
                } else {
                    Log.e(TAG, "Failed to start real-time step tracking")
                }
            }
        }
    }

    /**
     * Stop real-time step tracking
     */
    private fun stopRealTimeStepTracking() {
        viewModelScope.launch {
            val repositoryImpl = repository as? com.applab.fitness.data.repository.FitnessRepositoryImpl
            repositoryImpl?.stopRealTimeStepTracking()
            Log.d(TAG, "Real-time step tracking stopped")
        }
    }

    /**
     * Reset real-time step tracking (useful when permissions change)
     */
    fun resetRealTimeTracking() {
        realtimeDeltaSteps = 0
        baselineStepCount = 0
        Log.d(TAG, "Real-time tracking reset")
    }

    /**
     * Called when ViewModel is cleared
     */
    override fun onCleared() {
        super.onCleared()
        stopLiveUpdates()
        stopRealTimeStepTracking()
        Log.d(TAG, "FitnessViewModel cleared")
    }
}
