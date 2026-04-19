// FILE: app/src/main/java/com/fitai/ui/screen/diet/SavedPlansScreen.kt
package com.fitai.ui.screen.diet

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fitai.domain.model.DietPlan
import com.fitai.ui.component.SavedPlanCard
import com.fitai.ui.screen.profile.ProfileViewModel
import com.fitai.util.DietPlanPdfExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedPlansScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var selectedPlan by remember { mutableStateOf<DietPlan?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val plan = selectedPlan
        selectedPlan = null
        if (uri == null || plan == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                DietPlanPdfExporter.export(listOf(plan), stream)
            } ?: error("Unable to open output stream")
        }.onSuccess {
            Toast.makeText(context, "PDF exported", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Saved Diet Plans") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (uiState.savedPlans.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("No saved plans found.", color = Color.Gray)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(uiState.savedPlans) { plan ->
                    SavedPlanCard(
                        plan = plan,
                        onDelete = { viewModel.deletePlan(plan.id) },
                        onExportPdf = {
                            selectedPlan = plan
                            val safeTitle = plan.title.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')
                            val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            exportLauncher.launch("${safeTitle.ifBlank { "diet_plan" }}_$timestamp.pdf")
                        }
                    )
                }
            }
        }
    }
}
