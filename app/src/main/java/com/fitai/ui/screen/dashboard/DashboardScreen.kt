package com.fitai.ui.screen.dashboard

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.fitai.ui.theme.Accent
import com.fitai.ui.theme.CardDark
import com.fitai.ui.theme.CardStroke
import com.fitai.ui.theme.Primary
import com.fitai.ui.theme.Secondary
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    onNavigateToDiet: (String) -> Unit,
    onNavigateToSavedPlans: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var pendingHealthPermissionRequest by remember { mutableStateOf(false) }
    var hasTriggeredInitialHealthPermissionRequest by rememberSaveable { mutableStateOf(false) }

    val permissionsLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { grantedPermissions ->
        Log.d("FitAI-Health", "Dashboard permission callback granted=$grantedPermissions")
        viewModel.onPermissionResult(grantedPermissions)
        if (grantedPermissions.isEmpty()) {
            Log.w("FitAI-Health", "Permission callback empty. Opening settings fallback.")
            openHealthPermissionSettings(context)
        }
    }

    fun requestHealthPermissions() {
        Log.d("FitAI-Health", "Launching Health Connect permission contract")
        permissionsLauncher.launch(viewModel.requiredPermissions)
    }

    val activityRecognitionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        Log.d("FitAI-Health", "Activity recognition permission granted=$granted")
        viewModel.onActivityRecognitionPermissionResult(granted)
        if (pendingHealthPermissionRequest) {
            pendingHealthPermissionRequest = false
            requestHealthPermissions()
        }
    }

    fun requestAllFitnessPermissions() {
        if (viewModel.needsActivityRecognitionPermission()) {
            pendingHealthPermissionRequest = true
            activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        } else {
            viewModel.startStepTracking()
            requestHealthPermissions()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshPermissionState()
        if (viewModel.needsActivityRecognitionPermission()) {
            activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        } else {
            viewModel.startStepTracking()
        }
    }

    LaunchedEffect(state.hasPermission) {
        if (!state.hasPermission && !hasTriggeredInitialHealthPermissionRequest) {
            hasTriggeredInitialHealthPermissionRequest = true
            requestAllFitnessPermissions()
        }
        viewModel.loadFitnessData()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionState()
                if (!viewModel.needsActivityRecognitionPermission()) {
                    viewModel.startStepTracking()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Welcome, pratham",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Your daily health snapshot",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = CardDark)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!state.hasPermission) {
                                Log.d("FitAI-Health", "Dashboard access row tapped")
                                requestAllFitnessPermissions()
                            }
                        }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Health Data Access",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (state.hasPermission) "Connected - Data sync is ON" else "OFF - Tap the toggle to grant permissions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Start
                        )
                    }

                    Switch(
                        checked = state.hasPermission,
                        onCheckedChange = {
                            Log.d("FitAI-Health", "Dashboard toggle changed=$it")
                            if (it) {
                                requestAllFitnessPermissions()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = Secondary,
                            checkedBorderColor = Secondary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurface,
                            uncheckedTrackColor = CardStroke,
                            uncheckedBorderColor = CardStroke
                        )
                    )
                }

                TextButton(
                    onClick = { openHealthPermissionSettings(context) },
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(end = 12.dp, bottom = 8.dp)
                ) {
                    Text("Manage Health Connect Permissions")
                }
            }
        }

        item {
            if (state.isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        item {
            state.error?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = CardDark)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = "Steps",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${state.steps}",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = Primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Calories",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${state.calories.toInt()}",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = Accent
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = CardDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Distance (Today)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = String.format("%.2f km", state.distance),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = CardDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Quick Actions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                val prompt = viewModel.buildDietPromptForCurrentUser()
                                onNavigateToDiet(prompt)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Diet Plan")
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = onNavigateToSavedPlans,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent)
                    ) {
                        Icon(Icons.Default.Bookmark, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Saved Plans")
                    }
                }
            }
        }
    }
}

private fun openHealthPermissionSettings(context: Context) {
    val packageManager = context.packageManager
    val manageDataIntent = runCatching {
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
        if (manageDataIntent.resolveActivity(packageManager) != null) {
            context.startActivity(manageDataIntent)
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
                            .onFailure {
                                runCatching { context.startActivity(webIntent) }
                                    .onFailure { error ->
                                        Log.e("FitAI-Health", "Failed to open Health Connect surfaces", error)
                                    }
                            }
                    }
                }
        }
}
