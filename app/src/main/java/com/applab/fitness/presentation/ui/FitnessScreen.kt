package com.applab.fitness.presentation.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.applab.fitness.R
import com.applab.fitness.data.model.FitnessData
import com.applab.fitness.data.model.FitnessDataState
import com.applab.fitness.data.repository.FitnessRepositoryImpl
import com.applab.fitness.domain.usecase.GetTodayFitnessUseCase
import com.applab.fitness.presentation.viewmodel.FitnessViewModel
import com.applab.fitness.presentation.viewmodel.FitnessViewModelFactory
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.*

/**
 * Main fitness screen composable following MVVM pattern
 */
@Composable
fun FitnessScreen() {
    val context = LocalContext.current
    
    // Create dependencies manually (in a real app, use DI like Hilt)
    val repository = remember { FitnessRepositoryImpl(context) }
    val useCase = remember { GetTodayFitnessUseCase(repository) }
    val viewModelFactory = remember { FitnessViewModelFactory(useCase, repository) }
    
    val viewModel: FitnessViewModel = viewModel(factory = viewModelFactory)
    val uiState by viewModel.uiState.collectAsState()

    // Runtime permission launcher
    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.checkPermissionsAndLoadData()
        }
    }

    // Google Fit permission launcher  
    val googleFitPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // Handle the result in repository and notify ViewModel
        val success = repository.handlePermissionResult(1001, result.resultCode)
        viewModel.onPermissionResult(success)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF6200EA).copy(alpha = 0.1f),
                        Color(0xFF03DAC6).copy(alpha = 0.05f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        when (val state = uiState) {
            is FitnessDataState.Loading -> {
                LoadingContent()
            }
            is FitnessDataState.Success -> {
                FitnessContent(
                    data = state.data
                )
            }
            is FitnessDataState.Error -> {
                ErrorContent(
                    message = state.message,
                    onRetry = { viewModel.retry() }
                )
            }
            is FitnessDataState.PermissionRequired -> {
                PermissionContent(
                    onGrantPermission = {
                        // Check which permission is needed
                        if (context.checkSelfPermission(android.Manifest.permission.ACTIVITY_RECOGNITION) 
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            // Request runtime permission first
                            runtimePermissionLauncher.launch(android.Manifest.permission.ACTIVITY_RECOGNITION)
                        } else {
                            // Request Google Fit permissions
                            repository.signInToGoogleFit(context as Activity, 1001)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun FitnessContent(
    data: FitnessData
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 32.dp, bottom = 48.dp)
        ) {
            Text(
                text = stringResource(R.string.today_stats),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp
                ),
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "Last updated: ${formatTimestamp(data.timestamp)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                textAlign = TextAlign.Center
            )
        }

        // Stats Cards
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            FitnessCard(
                icon = Icons.Default.Person,
                title = stringResource(R.string.steps),
                value = data.steps.toString(),
                unit = "",
                color = Color(0xFF4CAF50),
                isRealTime = true
            )

            FitnessCard(
                icon = Icons.Default.Favorite,
                title = stringResource(R.string.calories),
                value = data.caloriesBurned.roundToInt().toString(),
                unit = stringResource(R.string.cal),
                color = Color(0xFFFF9800)
            )

            FitnessCard(
                icon = Icons.Default.LocationOn,
                title = stringResource(R.string.distance),
                value = String.format("%.2f", data.distanceKm),
                unit = stringResource(R.string.km),
                color = Color(0xFF2196F3)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Live Update Indicator
        LiveUpdateIndicator()
    }
}

@Composable
private fun FitnessCard(
    icon: ImageVector,
    title: String,
    value: String,
    unit: String,
    color: Color,
    isRealTime: Boolean = false
) {
    // Animation for real-time updates
    val scale by if (isRealTime) {
        val infiniteTransition = rememberInfiniteTransition(label = "step_pulse")
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.01f,
            animationSpec = infiniteRepeatable(
                animation = tween(3000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale_animation"
        )
    } else {
        remember { mutableStateOf(1f) }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .graphicsLayer(scaleX = scale, scaleY = scale),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(color.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = color,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.width(24.dp))

            // Text
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    if (isRealTime) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    Color(0xFF4CAF50),
                                    shape = RoundedCornerShape(50)
                                )
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (unit.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = unit,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(64.dp),
                strokeWidth = 6.dp
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun PermissionContent(onGrantPermission: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = stringResource(R.string.permission_required),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.google_fit_not_available),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )

        Spacer(modifier = Modifier.height(48.dp))

        Button(
            onClick = onGrantPermission,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(stringResource(R.string.grant_permission), fontSize = 18.sp)
        }
    }
}

@Composable
private fun ErrorContent(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.error_occurred),
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.error
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onRetry,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(stringResource(R.string.retry), fontSize = 18.sp)
        }
    }
}

@Composable
private fun LiveUpdateIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "live_update")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha_animation"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(
                    Color(0xFF4CAF50).copy(alpha = alpha),
                    shape = RoundedCornerShape(50)
                )
        )
        Spacer(modifier = Modifier.width(8.dp))
                    Text(
                text = "Real-time Steps • 5min Sync",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
    }
}

/**
 * Format timestamp to readable time format
 */
private fun formatTimestamp(timestamp: Long): String {
    val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    return formatter.format(Date(timestamp))
}
