package com.example.cinevault.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.cinevault.data.model.AdminConfig
import com.example.cinevault.data.model.AdminIdValidator
import com.example.cinevault.data.model.AdminRecord
import com.example.cinevault.data.model.Category
import com.example.cinevault.data.model.ContentType
import com.example.cinevault.data.model.Movie
import com.example.cinevault.data.model.PosterPreset
import com.example.cinevault.data.model.UrlValidator
import com.example.cinevault.data.remote.GoogleSignInButton
import com.example.cinevault.data.remote.signOutGoogle
import com.example.cinevault.ui.MainUiState
import com.example.cinevault.ui.components.AdminPasscodeGate
import com.example.cinevault.ui.components.ChangeAdminPasscodeDialog
import com.example.cinevault.ui.components.MetadataBadge
import com.example.cinevault.ui.components.MovieArtwork
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MarqueeGold
import com.example.ui.theme.VoidObsidian
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onAuthChanged: () -> Unit,
    onAuthError: (String) -> Unit,
    onSaveMovie: (Movie) -> Unit,
    onDeleteMovie: (Movie) -> Unit,
    onSaveCategory: (Category) -> Unit,
    onDeleteCategory: (Category) -> Unit,
    onPublishStarterCatalog: () -> Unit,
    onCreateAdminId: (String, String) -> Unit = { _, _ -> },
    onDeleteAdminId: (String) -> Unit = {},
    onSetupPasscode: (String, String) -> Unit = { _, _ -> },
    onUnlockPasscode: (String) -> Unit = {},
    onChangePasscode: (String, String, String) -> Unit = { _, _, _ -> },
    onLockAdmin: () -> Unit = {},
    onClearPasscodeError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingMovie by remember { mutableStateOf<Movie?>(null) }
    var showMovieEditor by remember { mutableStateOf(false) }
    var movieToDelete by remember { mutableStateOf<Movie?>(null) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var showCategoryEditor by remember { mutableStateOf(false) }
    var adminToDelete by remember { mutableStateOf<AdminRecord?>(null) }
    var showChangePasscodeDialog by remember { mutableStateOf(false) }

    val copyUidToClipboard: (String) -> Unit = { uid ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("CineVault Admin ID", uid))
        Toast.makeText(context, "Admin UID copied", Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        containerColor = VoidObsidian,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Icon(
                    imageVector = Icons.Default.AdminPanelSettings,
                    contentDescription = null,
                    tint = MarqueeGold,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Admin Studio",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                if (state.isAdmin && state.isAdminUnlocked) {
                    IconButton(
                        onClick = onLockAdmin,
                        modifier = Modifier.testTag("admin_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock Admin Studio",
                            tint = MarqueeGold
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (state.isAdmin && state.isAdminUnlocked && selectedTab != 2) {
                FloatingActionButton(
                    onClick = {
                        if (selectedTab == 0) {
                            editingMovie = null
                            showMovieEditor = true
                        } else {
                            editingCategory = null
                            showCategoryEditor = true
                        }
                    },
                    containerColor = CinemaCrimson,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("admin_fab_add")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = if (selectedTab == 0) "Add movie" else "Add category"
                    )
                }
            }
        },
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.currentUser == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MarqueeGold,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Curator Sign-In Required",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Sign in with Google using an authorized administrator account to add movies, update stream sources, manage categories, and control availability.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                GoogleSignInButton(
                                    onAuthSuccess = onAuthChanged,
                                    onAuthError = onAuthError,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                state.isAdminChecking -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CinemaCrimson)
                    }
                }

                !state.isAdmin -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, CinemaCrimson.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = CinemaCrimson,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "Access Restricted",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "Signed in as ${state.currentUser.email ?: "unknown"}. Only ${AdminConfig.BOOTSTRAP_ADMIN_EMAIL} or Admin IDs registered in /admins can edit the cloud catalog.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Surface(
                                    color = VoidObsidian.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, GlassBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Your User UID (share with owner to create Admin ID)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MarqueeGold
                                            )
                                            Text(
                                                text = state.currentUser.uid,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { copyUidToClipboard(state.currentUser.uid) },
                                            modifier = Modifier.testTag("copy_restricted_uid_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = "Copy User UID",
                                                tint = MarqueeGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { signOutGoogle(credentialManager, scope, onAuthChanged) },
                                    border = BorderStroke(1.dp, GlassBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_switch_account_button")
                                ) {
                                    Icon(Icons.Default.Logout, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Switch Google Account", color = Color.White)
                                }
                            }
                        }
                    }
                }

                !state.isAdminUnlocked -> {
                    AdminPasscodeGate(
                        adminEmail = state.currentUser.email,
                        adminUid = state.currentUser.uid,
                        hasConfiguredPasscode = state.hasAdminPasscode,
                        isBusy = state.isPasscodeBusy,
                        errorMessage = state.adminPasscodeError,
                        onClearError = onClearPasscodeError,
                        onSetupPasscode = onSetupPasscode,
                        onUnlockWithPasscode = onUnlockPasscode,
                        onSwitchAccount = { signOutGoogle(credentialManager, scope, onAuthChanged) }
                    )
                }

                else -> {
                    // Admin Analytics Strip
                    val publishedCount = state.movies.count { it.available }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminStatTile("Titles", state.movies.size.toString(), Color.White, Modifier.weight(1f))
                        AdminStatTile("Live", publishedCount.toString(), EmeraldSuccess, Modifier.weight(1f))
                        AdminStatTile("Shelves", state.categories.size.toString(), MarqueeGold, Modifier.weight(1f))
                        AdminStatTile("Admins", (state.adminRecords.size + 1).toString(), CinemaCrimson, Modifier.weight(1f))
                    }

                    OutlinedButton(
                        onClick = onPublishStarterCatalog,
                        border = BorderStroke(1.dp, MarqueeGold.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .heightIn(min = 48.dp)
                            .testTag("admin_publish_seed_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = MarqueeGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Publish Open-Cinema Catalog to Firestore", color = MarqueeGold)
                    }

                    PrimaryTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = VoidObsidian,
                        contentColor = CinemaCrimson
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Movies") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Shelves") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("Admin IDs") },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("admin_tab_ids")
                        )
                    }

                    when (selectedTab) {
                        0 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.movies, key = { "adm_${it.id}" }) { movie ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, GlassBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MovieArtwork(
                                            movie = movie,
                                            modifier = Modifier
                                                .width(56.dp)
                                                .height(78.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = movie.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append("${movie.parsedType.label} • ${movie.language} • ${movie.releaseYear}")
                                                    if (movie.parsedType == ContentType.SERIES && movie.episodesCount > 0) {
                                                        append(" • ${movie.seasonsCount}S/${movie.episodesCount}E")
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                MetadataBadge(
                                                    text = if (movie.available) "PUBLISHED" else "HIDDEN",
                                                    backgroundColor = if (movie.available) EmeraldSuccess.copy(alpha = 0.2f) else MarqueeGold.copy(alpha = 0.2f),
                                                    textColor = if (movie.available) EmeraldSuccess else MarqueeGold
                                                )
                                                if (movie.featured) {
                                                    MetadataBadge(
                                                        text = "HERO",
                                                        backgroundColor = CinemaCrimson.copy(alpha = 0.25f),
                                                        textColor = CinemaCrimson
                                                    )
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = { onSaveMovie(movie.copy(available = !movie.available)) }
                                        ) {
                                            Icon(
                                                imageVector = if (movie.available) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                contentDescription = "Toggle availability",
                                                tint = if (movie.available) EmeraldSuccess else MarqueeGold
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingMovie = movie
                                                showMovieEditor = true
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit ${movie.title}",
                                                tint = Color.White
                                            )
                                        }
                                        IconButton(onClick = { movieToDelete = movie }) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete ${movie.title}",
                                                tint = CinemaCrimson
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                        1 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.categories.sortedBy { it.displayOrder }, key = { "cat_${it.slug}" }) { cat ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, GlassBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Movie,
                                            contentDescription = null,
                                            tint = CinemaCrimson
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cat.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                            Text(
                                                text = "slug: ${cat.slug} • order: ${cat.displayOrder}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = cat.active,
                                            onCheckedChange = { onSaveCategory(cat.copy(active = it)) },
                                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldSuccess)
                                        )
                                        IconButton(
                                            onClick = {
                                                editingCategory = cat
                                                showCategoryEditor = true
                                            }
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit category", tint = Color.White)
                                        }
                                        IconButton(onClick = { onDeleteCategory(cat) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete category", tint = CinemaCrimson)
                                        }
                                    }
                                }
                            }
                        }
                        }
                        else -> {
                            AdminIdManagerTab(
                                currentUserUid = state.currentUser.uid,
                                currentUserEmail = state.currentUser.email,
                                adminRecords = state.adminRecords,
                                onCopyUid = copyUidToClipboard,
                                onCreateAdminId = onCreateAdminId,
                                onRequestDeleteAdminId = { adminToDelete = it },
                                onChangePasscodeClick = { showChangePasscodeDialog = true },
                                onLockAdminClick = onLockAdmin
                            )
                        }
                    }
                }
            }
        }
    }

    // Movie Editor Bottom Sheet
    if (showMovieEditor) {
        ModalBottomSheet(
            onDismissRequest = { showMovieEditor = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            MovieEditorForm(
                initial = editingMovie,
                categories = state.categories,
                onSave = { movie ->
                    onSaveMovie(movie)
                    showMovieEditor = false
                },
                onCancel = { showMovieEditor = false }
            )
        }
    }

    // Category Editor Bottom Sheet
    if (showCategoryEditor) {
        ModalBottomSheet(
            onDismissRequest = { showCategoryEditor = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CategoryEditorForm(
                initial = editingCategory,
                onSave = { cat ->
                    onSaveCategory(cat)
                    showCategoryEditor = false
                },
                onCancel = { showCategoryEditor = false }
            )
        }
    }

    // Delete confirmation
    movieToDelete?.let { movie ->
        AlertDialog(
            onDismissRequest = { movieToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Remove Title?") },
            text = { Text("Delete \"${movie.title}\" from the cloud catalog and local cache?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMovie(movie)
                        movieToDelete = null
                    }
                ) {
                    Text("Delete", color = CinemaCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { movieToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    adminToDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { adminToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Revoke Admin ID?") },
            text = { Text("Remove admin permissions for \"${record.label}\" (${record.adminId})?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAdminId(record.adminId)
                        adminToDelete = null
                    }
                ) {
                    Text("Revoke", color = CinemaCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { adminToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showChangePasscodeDialog) {
        ChangeAdminPasscodeDialog(
            isBusy = state.isPasscodeBusy,
            onDismiss = { showChangePasscodeDialog = false },
            onConfirm = onChangePasscode
        )
    }
}

@Composable
private fun AdminIdManagerTab(
    currentUserUid: String,
    currentUserEmail: String?,
    adminRecords: List<AdminRecord>,
    onCopyUid: (String) -> Unit,
    onCreateAdminId: (String, String) -> Unit,
    onRequestDeleteAdminId: (AdminRecord) -> Unit,
    onChangePasscodeClick: () -> Unit,
    onLockAdminClick: () -> Unit
) {
    var targetUid by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    val canSubmit = AdminIdValidator.isValidAdminUid(targetUid) && AdminIdValidator.isValidLabel(label)

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Admin Identity & Passcode Card
        item(key = "active_admin_id") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MarqueeGold.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = null,
                            tint = MarqueeGold,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Your Active Admin ID",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = currentUserEmail ?: "Signed-in Curator",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSuccess
                            )
                            Text(
                                text = "UID: $currentUserUid",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onCopyUid(currentUserUid) },
                            modifier = Modifier.testTag("copy_my_admin_uid_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy Admin UID",
                                tint = MarqueeGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onChangePasscodeClick,
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("change_admin_passcode_button")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, tint = MarqueeGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Change Passcode", color = Color.White, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onLockAdminClick,
                            border = BorderStroke(1.dp, CinemaCrimson.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("lock_admin_studio_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = CinemaCrimson, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lock", color = CinemaCrimson)
                        }
                    }
                }
            }
        }

        // Create Admin ID Form
        item(key = "create_admin_id_card") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = CinemaCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Create Admin ID",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "Authorize another curator's Firebase User UID to manage movies, series, and categories.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = targetUid,
                        onValueChange = { targetUid = it },
                        label = { Text("User UID *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_id_uid_input")
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Curator Name or Email *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_id_label_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                targetUid = currentUserUid
                                if (label.isBlank()) {
                                    label = currentUserEmail ?: "Owner Admin"
                                }
                            },
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("use_my_uid_button")
                        ) {
                            Text("Use My UID", color = MarqueeGold)
                        }
                        Button(
                            onClick = {
                                onCreateAdminId(targetUid, label)
                                targetUid = ""
                                label = ""
                            },
                            enabled = canSubmit,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaCrimson),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("create_admin_id_button")
                        ) {
                            Text("Create Admin ID")
                        }
                    }
                }
            }
        }

        // Registered Cloud Admin IDs
        item(key = "registered_admins_header") {
            Text(
                text = "Registered Admin IDs (${adminRecords.size})",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(adminRecords, key = { "admin_${it.adminId}" }) { record ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = record.label.ifBlank { "Authorized Curator" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = record.adminId,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        MetadataBadge(
                            text = record.role,
                            backgroundColor = EmeraldSuccess.copy(alpha = 0.2f),
                            textColor = EmeraldSuccess
                        )
                    }
                    IconButton(onClick = { onCopyUid(record.adminId) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Admin UID", tint = MarqueeGold)
                    }
                    if (record.adminId != currentUserUid) {
                        IconButton(onClick = { onRequestDeleteAdminId(record) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Revoke Admin ID", tint = CinemaCrimson)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = valueColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class UrlProbeResult(
    val label: String,
    val ok: Boolean,
    val summary: String
)

private suspend fun probeHttpsMediaUrl(label: String, rawUrl: String): UrlProbeResult =
    withContext(Dispatchers.IO) {
        val cleaned = rawUrl.trim()
        if (!UrlValidator.isValidHttpsUrl(cleaned)) {
            return@withContext UrlProbeResult(
                label = label,
                ok = false,
                summary = "Invalid or non-HTTPS URL"
            )
        }
        val start = System.currentTimeMillis()
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(cleaned).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 8_000
                readTimeout = 8_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "CineVault/1.0 (Android)")
                setRequestProperty("Range", "bytes=0-0")
            }
            val code = connection.responseCode
            val contentType = connection.contentType?.substringBefore(';').orEmpty().ifBlank { "unknown" }
            val elapsed = System.currentTimeMillis() - start
            val ok = code in 200..299
            UrlProbeResult(
                label = label,
                ok = ok,
                summary = "HTTP $code • $contentType (${elapsed}ms)"
            )
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - start
            UrlProbeResult(
                label = label,
                ok = false,
                summary = "${e.javaClass.simpleName}: ${e.message ?: "Connection failed"} (${elapsed}ms)"
            )
        } finally {
            connection?.disconnect()
        }
    }

@Composable
private fun MovieEditorForm(
    initial: Movie?,
    categories: List<Category>,
    onSave: (Movie) -> Unit,
    onCancel: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var year by remember { mutableStateOf((initial?.releaseYear ?: 2025L).toString()) }
    var duration by remember { mutableStateOf((initial?.durationMinutes ?: 120L).toString()) }
    var genre by remember { mutableStateOf(initial?.genre ?: "Action") }
    var language by remember { mutableStateOf(initial?.language ?: "English") }
    var rating by remember { mutableStateOf((initial?.rating ?: 8.5).toString()) }
    var contentType by remember { mutableStateOf(initial?.parsedType ?: ContentType.MOVIE) }
    var seasonsCount by remember {
        mutableIntStateOf((initial?.seasonsCount?.toInt() ?: if (initial?.parsedType == ContentType.SERIES) 1 else 0).coerceIn(0, 50))
    }
    var episodesCount by remember {
        mutableIntStateOf((initial?.episodesCount?.toInt() ?: if (initial?.parsedType == ContentType.SERIES) 6 else 0).coerceIn(0, 500))
    }
    var posterUrl by remember { mutableStateOf(initial?.posterUrl ?: "") }
    var posterPreset by remember { mutableStateOf(initial?.parsedPreset ?: PosterPreset.HERO_SOLARIS) }
    var streamUrl by remember { mutableStateOf(initial?.streamUrl ?: "https://") }
    var trailerUrl by remember { mutableStateOf(initial?.trailerUrl ?: "") }
    var subtitleUrl by remember { mutableStateOf(initial?.subtitleUrl ?: "") }
    var url360p by remember { mutableStateOf(initial?.url360p ?: "") }
    var url480p by remember { mutableStateOf(initial?.url480p ?: "") }
    var url720p by remember { mutableStateOf(initial?.url720p ?: "") }
    var url1080p by remember { mutableStateOf(initial?.url1080p ?: "") }
    var audioTracksText by remember { mutableStateOf(initial?.audioTracks?.joinToString(", ") ?: "Original Stereo") }
    var selectedCategories by remember { mutableStateOf(initial?.categories?.toSet() ?: setOf("trending")) }
    var available by remember { mutableStateOf(initial?.available ?: true) }
    var featured by remember { mutableStateOf(initial?.featured ?: false) }

    var isTestingUrls by remember { mutableStateOf(false) }
    var probeResults by remember { mutableStateOf<List<UrlProbeResult>>(emptyList()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (initial == null) "Add New Title" else "Edit Title",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Synopsis *") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Mins") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = rating, onValueChange = { rating = it }, label = { Text("Rating") }, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language") }, modifier = Modifier.weight(1f))
        }

        // Content Type chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ContentType.entries.forEach { t ->
                FilterChip(
                    selected = contentType == t,
                    onClick = {
                        contentType = t
                        if (t == ContentType.SERIES) {
                            if (seasonsCount <= 0) seasonsCount = 1
                            if (episodesCount <= 0) episodesCount = 6
                            selectedCategories = selectedCategories + "web_series"
                        }
                    },
                    label = { Text(t.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        // Web Series Seasons & Episodes Manager
        if (contentType == ContentType.SERIES) {
            Surface(
                color = VoidObsidian.copy(alpha = 0.72f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MarqueeGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Series Seasons & Episodes Manager",
                        style = MaterialTheme.typography.titleMedium,
                        color = MarqueeGold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Seasons", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Text("Range: 1–50", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { seasonsCount = (seasonsCount - 1).coerceAtLeast(1) },
                                modifier = Modifier.testTag("admin_seasons_minus")
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease seasons", tint = Color.White)
                            }
                            Text(
                                text = seasonsCount.coerceAtLeast(1).toString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MarqueeGold,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            IconButton(
                                onClick = { seasonsCount = (seasonsCount + 1).coerceAtMost(50) },
                                modifier = Modifier.testTag("admin_seasons_plus")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase seasons", tint = Color.White)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Total Episodes", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Text("Range: 1–500 (24 chips shown on detail page)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { episodesCount = (episodesCount - 1).coerceAtLeast(1) },
                                modifier = Modifier.testTag("admin_episodes_minus")
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease episodes", tint = Color.White)
                            }
                            Text(
                                text = episodesCount.coerceAtLeast(1).toString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MarqueeGold,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            IconButton(
                                onClick = { episodesCount = (episodesCount + 1).coerceAtMost(500) },
                                modifier = Modifier.testTag("admin_episodes_plus")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase episodes", tint = Color.White)
                            }
                        }
                    }

                    val previewCount = episodesCount.coerceIn(1, 24)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items((1..previewCount).toList()) { ep ->
                            MetadataBadge(
                                text = "S1 • Ep $ep",
                                backgroundColor = CinemaCrimson.copy(alpha = 0.22f),
                                textColor = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Poster preset fallback selector
        Text("Fallback Poster Artwork", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PosterPreset.entries) { preset ->
                FilterChip(
                    selected = posterPreset == preset,
                    onClick = { posterPreset = preset },
                    label = { Text(preset.displayName) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MarqueeGold, selectedLabelColor = VoidObsidian),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        // Categories multi-select
        Text("Shelves / Categories", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                val sel = cat.slug in selectedCategories
                FilterChip(
                    selected = sel,
                    onClick = {
                        selectedCategories = if (sel) selectedCategories - cat.slug else selectedCategories + cat.slug
                    },
                    label = { Text(cat.name) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        OutlinedTextField(value = posterUrl, onValueChange = { posterUrl = it }, label = { Text("Remote Poster URL (https://)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = streamUrl, onValueChange = { streamUrl = it }, label = { Text("Primary Stream URL (HLS/MP4 https://) *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = trailerUrl, onValueChange = { trailerUrl = it }, label = { Text("Trailer URL (https://)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = subtitleUrl, onValueChange = { subtitleUrl = it }, label = { Text("WebVTT Subtitle URL (https://)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = url360p, onValueChange = { url360p = it }, label = { Text("360p Stream URL (optional)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = url480p, onValueChange = { url480p = it }, label = { Text("480p Stream URL (optional)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = url720p, onValueChange = { url720p = it }, label = { Text("720p Stream URL (optional)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = url1080p, onValueChange = { url1080p = it }, label = { Text("1080p Stream URL (optional)") }, modifier = Modifier.fillMaxWidth())

        // Live Stream & Poster URL Tester
        OutlinedButton(
            onClick = {
                if (!isTestingUrls) {
                    isTestingUrls = true
                    probeResults = emptyList()
                    scope.launch {
                        val targets = buildList {
                            add("Primary Stream" to streamUrl)
                            if (posterUrl.isNotBlank()) add("Poster Image" to posterUrl)
                            if (url720p.isNotBlank() && url720p.trim() != streamUrl.trim()) add("720p Stream" to url720p)
                            if (url1080p.isNotBlank() && url1080p.trim() != streamUrl.trim()) add("1080p Stream" to url1080p)
                        }
                        val results = targets.map { (label, url) -> probeHttpsMediaUrl(label, url) }
                        probeResults = results
                        isTestingUrls = false
                    }
                }
            },
            enabled = !isTestingUrls,
            border = BorderStroke(1.dp, MarqueeGold.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("admin_test_urls_button")
        ) {
            if (isTestingUrls) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MarqueeGold)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Testing Stream & Poster URLs…", color = MarqueeGold)
            } else {
                Icon(
                    imageVector = Icons.Default.NetworkCheck,
                    contentDescription = null,
                    tint = MarqueeGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test Stream & Poster URLs", color = MarqueeGold)
            }
        }

        if (probeResults.isNotEmpty()) {
            Surface(
                color = VoidObsidian.copy(alpha = 0.75f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    probeResults.forEach { res ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (res.ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = if (res.ok) "Reachable" else "Failed",
                                tint = if (res.ok) EmeraldSuccess else CinemaCrimson,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = res.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = res.summary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (res.ok) EmeraldSuccess else CinemaCrimson
                                )
                            }
                        }
                    }
                }
            }
        }

        OutlinedTextField(value = audioTracksText, onValueChange = { audioTracksText = it }, label = { Text("Audio Tracks (comma-separated)") }, modifier = Modifier.fillMaxWidth())

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Published & Available", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = available, onCheckedChange = { available = it })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Feature on Hero Banner", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = featured, onCheckedChange = { featured = it })
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val movie = (initial ?: Movie()).copy(
                        title = title,
                        description = description,
                        releaseYear = year.toLongOrNull() ?: 2025L,
                        durationMinutes = duration.toLongOrNull() ?: 120L,
                        genre = genre,
                        language = language,
                        rating = rating.toDoubleOrNull() ?: 8.0,
                        contentType = contentType.name,
                        posterUrl = posterUrl,
                        posterPreset = posterPreset.key,
                        categories = selectedCategories.toList(),
                        streamUrl = streamUrl,
                        trailerUrl = trailerUrl,
                        subtitleUrl = subtitleUrl,
                        url360p = url360p,
                        url480p = url480p,
                        url720p = url720p,
                        url1080p = url1080p,
                        audioTracks = audioTracksText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                        available = available,
                        featured = featured,
                        seasonsCount = if (contentType == ContentType.SERIES) seasonsCount.coerceIn(1, 50).toLong() else 0L,
                        episodesCount = if (contentType == ContentType.SERIES) episodesCount.coerceIn(1, 500).toLong() else 0L
                    )
                    onSave(movie)
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaCrimson),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("admin_save_movie_button")
            ) {
                Text("Save Title")
            }
        }
    }
}

@Composable
private fun CategoryEditorForm(
    initial: Category?,
    onSave: (Category) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var slug by remember { mutableStateOf(initial?.slug ?: "") }
    var order by remember { mutableStateOf((initial?.displayOrder ?: 10L).toString()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (initial == null) "Add Category Shelf" else "Edit Category Shelf",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = slug,
            onValueChange = { slug = it },
            enabled = initial == null,
            label = { Text("Slug (e.g. documentaries)") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(value = order, onValueChange = { order = it }, label = { Text("Display Order (0-100)") }, modifier = Modifier.fillMaxWidth())
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Visible on Home", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = active, onCheckedChange = { active = it })
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    onSave(
                        Category(
                            id = slug.ifBlank { name.lowercase().replace(" ", "_") },
                            name = name,
                            slug = slug.ifBlank { name.lowercase().replace(" ", "_") },
                            displayOrder = order.toLongOrNull() ?: 10L,
                            active = active
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaCrimson),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("Save Shelf")
            }
        }
    }
}
