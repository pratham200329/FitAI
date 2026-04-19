// FILE: app/src/main/java/com/fitai/ui/screen/fitness/FitnessScreen.kt
package com.fitai.ui.screen.fitness

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.fitai.ui.component.LoadingIndicator
import com.fitai.ui.theme.PurpleTealGradient

@Composable
fun FitnessScreen(
    viewModel: FitnessViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    
    val permissionsLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { grantedPermissions ->
        val grantedAll = viewModel.requiredPermissions.all { permission ->
            permission in grantedPermissions
        }
        Log.d(
            "FitAI-Health",
            "permission callback granted=$grantedPermissions grantedAll=$grantedAll"
        )
        viewModel.onPermissionsResult(grantedPermissions)
        if (!grantedAll) {
            openHealthConnectSettings(context)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkPermissionsAndLoadData()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Fitness Activity",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(24.dp))

        if (!uiState.isHealthConnectAvailable) {
            HealthConnectUnavailableCard(updateRequired = uiState.isProviderUpdateRequired)
        } else if (!uiState.hasPermissions) {
            RequestPermissionsCard(
                onRequest = {
                    Log.d("FitAI-Health", "launchPermissions required=${viewModel.requiredPermissions}")
                    permissionsLauncher.launch(viewModel.requiredPermissions)
                },
                onOpenSettings = {
                    Log.d("FitAI-Health", "openManageHealthConnect from card")
                    openHealthConnectSettings(context)
                }
            )
        } else {
            if (uiState.isLoading) {
                LoadingIndicator()
            } else {
                FitnessContent(
                    uiState = uiState,
                    onSync = { viewModel.loadFitnessData() },
                    onManageHealthConnectPermissions = {
                        Log.d("FitAI-Health", "openManageHealthConnect from content")
                        openHealthConnectSettings(context)
                    }
                )
            }
        }
    }
}

@Composable
fun FitnessContent(
    uiState: FitnessUiState,
    onSync: () -> Unit,
    onManageHealthConnectPermissions: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        StepProgressCircle(
            steps = uiState.fitnessData.steps,
            goal = 10000
        )

        Spacer(modifier = Modifier.height(32.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f)
        ) {
            item {
                StatGridItem(Icons.Default.DirectionsWalk, "Steps", "${uiState.fitnessData.steps}", "steps")
            }
            item {
                StatGridItem(Icons.Default.LocalFireDepartment, "Calories", "${uiState.fitnessData.calories.toInt()}", "kcal")
            }
            item {
                StatGridItem(Icons.Default.Timer, "Active", "${uiState.fitnessData.activeMinutes}", "min")
            }
            item {
                StatGridItem(Icons.Default.Route, "Distance", String.format("%.2f", uiState.fitnessData.distanceKm), "km")
            }
            item {
                StatGridItem(Icons.Default.Favorite, "Heart Rate", "${uiState.fitnessData.heartRate.toInt()}", "bpm")
            }
            item {
                StatGridItem(Icons.Default.NightsStay, "Sleep", String.format("%.1f", uiState.fitnessData.sleepHours), "hours")
            }
        }

        Button(
            onClick = onSync,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Icon(Icons.Default.Sync, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sync Health Connect")
        }

        TextButton(onClick = onManageHealthConnectPermissions) {
            Text("Manage Health Connect Permissions")
        }

        uiState.error?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
fun StepProgressCircle(steps: Int, goal: Int) {
    val progress = (steps.toFloat() / goal.toFloat()).coerceAtMost(1f)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = Color.LightGray.copy(alpha = 0.3f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                brush = PurpleTealGradient,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "$steps", fontSize = 36.sp, fontWeight = FontWeight.Black)
            Text(text = "of $goal steps", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun StatGridItem(icon: ImageVector, label: String, value: String, unit: String) {
    ElevatedCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(text = value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = unit, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun HealthConnectUnavailableCard(updateRequired: Boolean) {
    val context = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                if (updateRequired) "Health Connect needs an update" else "Health Connect is not installed",
                fontWeight = FontWeight.Bold
            )
            Text(
                if (updateRequired) {
                    "Please update Health Connect to continue syncing fitness data."
                } else {
                    "Please install Health Connect from Play Store to sync your fitness data."
                }
            )
            Button(onClick = {
                val marketIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=com.google.android.apps.healthdata")
                )
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")
                )

                runCatching { context.startActivity(marketIntent) }
                    .onFailure { context.startActivity(webIntent) }
            }, modifier = Modifier.padding(top = 8.dp)) {
                Text(if (updateRequired) "Update Health Connect" else "Install Health Connect")
            }
        }
    }
}

@Composable
fun RequestPermissionsCard(
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Card {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Lock, modifier = Modifier.size(48.dp), contentDescription = null)
            Text("Permissions Required", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("FitAI needs access to your Health Connect data to track your progress.", modifier = Modifier.padding(vertical = 8.dp))
            Button(onClick = onRequest) {
                Text("Grant Permissions")
            }
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Text("Manage Health Connect Permissions")
            }
        }
    }
}

private fun openHealthConnectSettings(context: android.content.Context) {
    val packageManager = context.packageManager
    val manageIntent = runCatching {
        HealthConnectClient.getHealthConnectManageDataIntent(context)
    }.getOrElse {
        Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
    }

    val healthConnectLaunchIntent = packageManager.getLaunchIntentForPackage(
        "com.google.android.apps.healthdata"
    )

    val playStoreIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("market://details?id=com.google.android.apps.healthdata")
    )

    val webIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")
    )

    runCatching {
        if (manageIntent.resolveActivity(packageManager) != null) {
            context.startActivity(manageIntent)
        } else {
            error("Manage intent not resolvable")
        }
    }
        .onFailure {
            runCatching {
                val settingsIntent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
                if (settingsIntent.resolveActivity(packageManager) != null) {
                    context.startActivity(settingsIntent)
                } else {
                    error("Settings intent not resolvable")
                }
            }
                .onFailure {
                    runCatching {
                        if (healthConnectLaunchIntent != null) {
                            context.startActivity(healthConnectLaunchIntent)
                        } else {
                            error("Health Connect app launch intent missing")
                        }
                    }.onFailure {
                        runCatching { context.startActivity(playStoreIntent) }
                            .onFailure { context.startActivity(webIntent) }
                    }
                }
        }
}
