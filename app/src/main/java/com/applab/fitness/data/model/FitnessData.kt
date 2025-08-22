package com.applab.fitness.data.model

/**
 * Data class representing fitness data from Google Fit
 */
data class FitnessData(
    val steps: Int = 0,
    val caloriesBurned: Float = 0f,
    val distanceKm: Float = 0f,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Sealed class representing different states of fitness data
 */
sealed class FitnessDataState {
    object Loading : FitnessDataState()
    object PermissionRequired : FitnessDataState()
    data class Success(val data: FitnessData) : FitnessDataState()
    data class Error(val message: String) : FitnessDataState()
}

/**
 * Result wrapper for operations
 */
sealed class Result<out T> {
    data class Success<out T>(val data: T) : Result<T>()
    data class Error(val exception: Throwable) : Result<Nothing>()
    object Loading : Result<Nothing>()
}
