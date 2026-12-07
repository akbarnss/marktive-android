package com.aqzey.marktive.ui.screens.projects

import android.app.Application
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.aqzey.marktive.MarktiveApp
import com.aqzey.marktive.R
import com.aqzey.marktive.data.model.AppSettings
import com.aqzey.marktive.data.model.ProjectEntity
import com.aqzey.marktive.data.model.WatermarkTemplate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class ProjectsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MarktiveApp
    private val db = app.database
    private val settingsStore = app.settingsDataStore

    val projects: StateFlow<List<ProjectEntity>> = db.projectDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val templates: StateFlow<List<WatermarkTemplate>> = db.templateDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun upsertProject(project: ProjectEntity) {
        viewModelScope.launch {
            db.projectDao().upsert(project)
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            db.projectDao().delete(project)
            if (settings.value.activeProjectId == project.id) {
                settingsStore.update { it.copy(activeProjectId = null) }
            }
        }
    }

    fun setActiveProject(projectId: String?) {
        viewModelScope.launch {
            settingsStore.update { it.copy(activeProjectId = projectId) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(viewModel: ProjectsViewModel) {
    val context = LocalContext.current
    val projects by viewModel.projects.collectAsState()
    val templates by viewModel.templates.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var deletingProject by remember { mutableStateOf<ProjectEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.nav_projects)) })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editingProject = ProjectEntity(
                    id = UUID.randomUUID().toString(),
                    name = "",
                    defaultTemplateId = settings.defaultTemplateId
                )
            }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_project))
            }
        }
    ) { padding ->
        if (projects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.projects_empty_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.projects_empty_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(projects, key = { it.id }) { proj ->
                    val isActive = proj.id == settings.activeProjectId
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    if (!proj.logoUri.isNullOrBlank()) {
                                        AsyncImage(
                                            model = proj.logoUri,
                                            contentDescription = proj.name,
                                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp))
                                        )
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Text(proj.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Row {
                                    IconButton(onClick = { editingProject = proj }) {
                                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                    }
                                    IconButton(onClick = { deletingProject = proj }) {
                                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                    }
                                }
                            }
                            if (proj.organization.isNotBlank()) {
                                Text("${stringResource(R.string.organization_name)}: ${proj.organization}", style = MaterialTheme.typography.bodyMedium)
                            }
                            if (proj.activityName.isNotBlank()) {
                                Text("${stringResource(R.string.activity_title)}: ${proj.activityName}", style = MaterialTheme.typography.bodyMedium)
                            }
                            if (proj.officerName.isNotBlank()) {
                                Text("${stringResource(R.string.officer_name)}: ${proj.officerName}", style = MaterialTheme.typography.bodyMedium)
                            }
                            if (proj.contextLocation.isNotBlank()) {
                                Text("${stringResource(R.string.context_location)}: ${proj.contextLocation}", style = MaterialTheme.typography.labelMedium)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                if (isActive) {
                                    OutlinedButton(onClick = { viewModel.setActiveProject(null) }) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.active_project))
                                    }
                                } else {
                                    Button(onClick = { viewModel.setActiveProject(proj.id) }) {
                                        Text(stringResource(R.string.set_active))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingProject?.let { initial ->
        var name by remember(initial.id) { mutableStateOf(initial.name) }
        var org by remember(initial.id) { mutableStateOf(initial.organization) }
        var activity by remember(initial.id) { mutableStateOf(initial.activityName) }
        var officer by remember(initial.id) { mutableStateOf(initial.officerName) }
        var desc by remember(initial.id) { mutableStateOf(initial.description) }
        var ctxLoc by remember(initial.id) { mutableStateOf(initial.contextLocation) }
        var logoUri by remember(initial.id) { mutableStateOf(initial.logoUri) }
        var tplId by remember(initial.id) { mutableStateOf(initial.defaultTemplateId) }

        val logoPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                logoUri = uri.toString()
            }
        }

        AlertDialog(
            onDismissRequest = { editingProject = null },
            title = { Text(stringResource(R.string.project_details)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.project_name)) }, singleLine = true)
                    OutlinedTextField(value = org, onValueChange = { org = it }, label = { Text(stringResource(R.string.organization_name)) }, singleLine = true)
                    OutlinedTextField(value = activity, onValueChange = { activity = it }, label = { Text(stringResource(R.string.activity_title)) }, singleLine = true)
                    OutlinedTextField(value = officer, onValueChange = { officer = it }, label = { Text(stringResource(R.string.officer_name)) }, singleLine = true)
                    OutlinedTextField(value = ctxLoc, onValueChange = { ctxLoc = it }, label = { Text(stringResource(R.string.context_location)) }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(stringResource(R.string.description)) })
                    OutlinedButton(onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(stringResource(R.string.upload_logo))
                    }
                    Text(stringResource(R.string.default_template), style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(templates, key = { it.id }) { tpl ->
                            FilterChip(
                                selected = tpl.id == tplId,
                                onClick = { tplId = tpl.id },
                                label = { Text(tpl.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        viewModel.upsertProject(
                            initial.copy(
                                name = name.trim(),
                                organization = org.trim(),
                                activityName = activity.trim(),
                                officerName = officer.trim(),
                                contextLocation = ctxLoc.trim(),
                                description = desc.trim(),
                                logoUri = logoUri,
                                defaultTemplateId = tplId
                            )
                        )
                        editingProject = null
                    }
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingProject = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    deletingProject?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingProject = null },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(target.name) },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteProject(target)
                    deletingProject = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingProject = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
