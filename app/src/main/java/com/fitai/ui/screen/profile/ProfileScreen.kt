// FILE: app/src/main/java/com/fitai/ui/screen/profile/ProfileScreen.kt
package com.fitai.ui.screen.profile

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fitai.domain.model.DietPlan
import com.fitai.domain.model.User
import com.fitai.ui.component.FitCard
import com.fitai.ui.component.SavedPlanCard
import com.fitai.util.DietPlanPdfExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
    onLogout: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var exportAllRequested by remember { mutableStateOf(false) }
    var selectedPlanForExport by remember { mutableStateOf<DietPlan?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        exportPlansToPdf(
            context = context,
            uri = uri,
            plans = selectedPlanForExport?.let { listOf(it) } ?: if (exportAllRequested) uiState.savedPlans else emptyList()
        )
        exportAllRequested = false
        selectedPlanForExport = null
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let {
            if (it == "Profile updated") {
                showEditDialog = false
            }
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text("Profile & Plans", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit profile")
                    }
                    IconButton(onClick = {
                        viewModel.logout()
                        onLogout()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Logout")
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                UserProfileHeader(uiState.user)
            }

            item {
                Text(
                    "Saved Diet Plans",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            if (uiState.savedPlans.isEmpty()) {
                item {
                    Text(
                        "No saved plans yet. Generate one in the Diet tab!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            } else {
                items(uiState.savedPlans) { plan ->
                    SavedPlanCard(
                        plan = plan,
                        onDelete = { viewModel.deletePlan(plan.id) },
                        onExportPdf = {
                            selectedPlanForExport = plan
                            exportLauncher.launch(buildPdfName(plan.title))
                        }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = {
                        if (uiState.savedPlans.isNotEmpty()) {
                            exportAllRequested = true
                            selectedPlanForExport = null
                            exportLauncher.launch(buildPdfName("fitai_saved_diet_plans"))
                        }
                    },
                    enabled = uiState.savedPlans.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Export Saved Diet Plans to PDF")
                }
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            user = uiState.user,
            isSaving = uiState.isSaving,
            onDismiss = { showEditDialog = false },
            onSave = { name, age, weight, height, goal ->
                viewModel.updateProfile(name, age, weight, height, goal)
            }
        )
    }
}

@Composable
private fun EditProfileDialog(
    user: User?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember(user) { mutableStateOf(user?.name.orEmpty()) }
    var age by remember(user) { mutableStateOf(user?.age?.toString().orEmpty()) }
    var weight by remember(user) { mutableStateOf(user?.weightKg?.toString().orEmpty()) }
    var height by remember(user) { mutableStateOf(user?.heightCm?.toString().orEmpty()) }
    var goal by remember(user) { mutableStateOf(user?.goal.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
                OutlinedTextField(value = age, onValueChange = { age = it }, label = { Text("Age") })
                OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Weight (kg)") })
                OutlinedTextField(value = height, onValueChange = { height = it }, label = { Text("Height (cm)") })
                OutlinedTextField(value = goal, onValueChange = { goal = it }, label = { Text("Goal") })
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, age, weight, height, goal) },
                enabled = !isSaving
            ) {
                Text(if (isSaving) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        }
    )
}

private fun buildPdfName(base: String): String {
    val safeBase = base.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
    return "${safeBase.ifBlank { "diet_plans" }}_$timestamp.pdf"
}

private fun exportPlansToPdf(context: Context, uri: Uri?, plans: List<DietPlan>) {
    if (uri == null || plans.isEmpty()) return
    runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            DietPlanPdfExporter.export(plans, stream)
        } ?: error("Unable to open output stream")
    }.onSuccess {
        Toast.makeText(context, "PDF exported", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun UserProfileHeader(user: User?) {
    FitCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(64.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    modifier = Modifier.padding(12.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    user?.name ?: "Loading...",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    user?.email ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
                Text(
                    "Goal: ${user?.goal ?: "N/A"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
