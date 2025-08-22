package com.applab.fitness.domain.repository

import com.applab.fitness.data.model.FitnessData
import com.applab.fitness.data.model.Result

/**
 * Repository interface for fitness data operations
 * This follows the Repository pattern and provides clean abstraction for data access
 */
interface FitnessRepository {
    
    /**
     * Check if the app has necessary permissions for Google Fit
     */
    suspend fun hasPermissions(): Boolean
    
    /**
     * Check if runtime permissions are granted
     */
    suspend fun hasRuntimePermissions(): Boolean
    
    /**
     * Get today's fitness data from Google Fit
     */
    suspend fun getTodayFitnessData(): Result<FitnessData>
    
    /**
     * Request Google Fit permissions
     */
    suspend fun requestPermissions(): Boolean
}
