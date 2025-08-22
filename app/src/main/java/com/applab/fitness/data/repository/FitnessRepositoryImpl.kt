package com.applab.fitness.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.applab.fitness.data.model.FitnessData
import com.applab.fitness.data.model.Result
import com.applab.fitness.domain.repository.FitnessRepository
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.fitness.Fitness
import com.google.android.gms.fitness.FitnessOptions
import com.google.android.gms.fitness.data.DataType
import com.google.android.gms.fitness.data.Field
import com.google.android.gms.fitness.request.DataReadRequest
import kotlinx.coroutines.tasks.await
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * Implementation of FitnessRepository using Google Fit API
 * This class handles all Google Fit API interactions and data mapping
 */
class FitnessRepositoryImpl(private val context: Context) : FitnessRepository {

    companion object {
        private const val TAG = "FitnessRepositoryImpl"
    }

    private val fitnessOptions = FitnessOptions.builder()
        .addDataType(DataType.TYPE_STEP_COUNT_DELTA, FitnessOptions.ACCESS_READ)
        .addDataType(DataType.TYPE_CALORIES_EXPENDED, FitnessOptions.ACCESS_READ)
        .addDataType(DataType.TYPE_DISTANCE_DELTA, FitnessOptions.ACCESS_READ)
        .addDataType(DataType.AGGREGATE_STEP_COUNT_DELTA, FitnessOptions.ACCESS_READ)
        .addDataType(DataType.AGGREGATE_CALORIES_EXPENDED, FitnessOptions.ACCESS_READ)
        .addDataType(DataType.AGGREGATE_DISTANCE_DELTA, FitnessOptions.ACCESS_READ)
        .build()

    override suspend fun hasPermissions(): Boolean {
        return try {
            val account = GoogleSignIn.getAccountForExtension(context, fitnessOptions)
            if (account == null) {
                Log.d(TAG, "No Google account found")
                return false
            }
            val hasPermissions = GoogleSignIn.hasPermissions(account, fitnessOptions)
            Log.d(TAG, "Google Fit permissions check - Account: ${account.email}, HasPermissions: $hasPermissions")
            hasPermissions
        } catch (e: Exception) {
            Log.e(TAG, "Error checking Google Fit permissions", e)
            false
        }
    }

    override suspend fun hasRuntimePermissions(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
    }

    override suspend fun getTodayFitnessData(): Result<FitnessData> {
        return try {
            Log.d(TAG, "Fetching today's fitness data")
            
            val account = GoogleSignIn.getAccountForExtension(context, fitnessOptions)
                ?: return Result.Error(IllegalStateException("No Google account available"))

            if (!GoogleSignIn.hasPermissions(account, fitnessOptions)) {
                return Result.Error(SecurityException("No Google Fit permissions"))
            }

            // Get today's start and end time
            val calendar = Calendar.getInstance()
            val endTime = calendar.timeInMillis
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val startTime = calendar.timeInMillis

            Log.d(TAG, "Fetching data from $startTime to $endTime")

            // Create data read request
            val readRequest = DataReadRequest.Builder()
                .aggregate(DataType.TYPE_STEP_COUNT_DELTA)
                .aggregate(DataType.TYPE_CALORIES_EXPENDED)
                .aggregate(DataType.TYPE_DISTANCE_DELTA)
                .bucketByTime(1, TimeUnit.DAYS)
                .setTimeRange(startTime, endTime, TimeUnit.MILLISECONDS)
                .build()

            // Read data from Google Fit
            val response = Fitness.getHistoryClient(context, account)
                .readData(readRequest)
                .await()

            var steps = 0
            var calories = 0f
            var distance = 0f

            // Process the response
            response.buckets.forEach { bucket ->
                bucket.dataSets.forEach { dataSet ->
                    dataSet.dataPoints.forEach { dataPoint ->
                        when (dataPoint.dataType) {
                            DataType.TYPE_STEP_COUNT_DELTA -> {
                                steps += dataPoint.getValue(Field.FIELD_STEPS).asInt()
                            }
                            DataType.TYPE_CALORIES_EXPENDED -> {
                                calories += dataPoint.getValue(Field.FIELD_CALORIES).asFloat()
                            }
                            DataType.TYPE_DISTANCE_DELTA -> {
                                distance += dataPoint.getValue(Field.FIELD_DISTANCE).asFloat()
                            }
                        }
                    }
                }
            }

            val fitnessData = FitnessData(
                steps = steps,
                caloriesBurned = calories,
                distanceKm = distance / 1000f, // Convert meters to kilometers
                timestamp = System.currentTimeMillis()
            )

            Log.d(TAG, "Fitness data retrieved: $fitnessData")
            Result.Success(fitnessData)

        } catch (e: Exception) {
            Log.e(TAG, "Error fetching fitness data", e)
            Result.Error(e)
        }
    }

    override suspend fun requestPermissions(): Boolean {
        return try {
            val account = GoogleSignIn.getAccountForExtension(context, fitnessOptions)
            account != null
        } catch (e: Exception) {
            Log.e(TAG, "Error requesting permissions", e)
            false
        }
    }

    /**
     * Sign in to Google Fit and request permissions
     * This should be called from an Activity context
     */
    fun signInToGoogleFit(activity: android.app.Activity, requestCode: Int = 1001) {
        try {
            Log.d(TAG, "Attempting to sign in to Google Fit")
            val account = GoogleSignIn.getAccountForExtension(activity, fitnessOptions)
            
            if (account == null || !GoogleSignIn.hasPermissions(account, fitnessOptions)) {
                Log.d(TAG, "Requesting Google Fit permissions")
                // Request OAuth permission from the user
                GoogleSignIn.requestPermissions(
                    activity,
                    requestCode,
                    account,
                    fitnessOptions
                )
            } else {
                Log.d(TAG, "Google Fit permissions already granted")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error signing in to Google Fit", e)
        }
    }

    /**
     * Handle activity result for Google Fit permissions
     */
    fun handlePermissionResult(requestCode: Int, resultCode: Int): Boolean {
        return try {
            Log.d(TAG, "Handling permission result - RequestCode: $requestCode, ResultCode: $resultCode")
            if (resultCode == android.app.Activity.RESULT_OK) {
                val account = GoogleSignIn.getAccountForExtension(context, fitnessOptions)
                val hasPermissions = account != null && GoogleSignIn.hasPermissions(account, fitnessOptions)
                Log.d(TAG, "Permission result - Account: ${account?.email}, HasPermissions: $hasPermissions")
                hasPermissions
            } else {
                Log.d(TAG, "Permission request denied by user")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error handling permission result", e)
            false
        }
    }

    /**
     * Get fitness options for permission requests
     */
    fun getFitnessOptions() = fitnessOptions
}
