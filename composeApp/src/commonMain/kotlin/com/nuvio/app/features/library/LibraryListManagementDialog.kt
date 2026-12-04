package com.nuvio.app.features.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.rememberModalBottomSheetState
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.tracking.LibraryListPrivacy
import com.nuvio.app.features.tracking.TrackingLibraryTab
import com.nuvio.app.features.tracking.TrackingLibraryTabKind
import com.nuvio.app.features.tracking.TrackingListManagementCapabilities
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryListManagementDialog(
    state: LibraryListDialogState,
    tabs: List<TrackingLibraryTab>,
    capabilities: TrackingListManagementCapabilities,
    onCreate: () -> Unit,
    onEdit: (TrackingLibraryTab) -> Unit,
    onDelete: (TrackingLibraryTab) -> Unit,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPrivacyChange: (LibraryListPrivacy) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    errorMessage: String? = null,
    isTraktSource: Boolean = false,
    hiddenTraktListKeys: Set<String> = emptySet(),
    traktListOrder: List<String> = emptyList(),
    traktListCustomNames: Map<String, String> = emptyMap(),
    onToggleTraktVisibility: (String) -> Unit = {},
    onMoveTraktList: (String, List<String>, Int) -> Unit = { _, _, _ -> },
    onRenameTraktList: (String, String) -> Unit = { _, _ -> },
    onImportTraktPublicList: (String) -> Unit = {},
    onRemoveImportedTraktList: (String) -> Unit = {},
) {
    val tokens = MaterialTheme.nuvio
    val personal = tabs.filter { it.kind == TrackingLibraryTabKind.PERSONAL }
    val editing = personal.firstOrNull { it.key == state.key }
    val creating = state.mode == LibraryListDialogMode.EDIT && state.key == null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    NuvioModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        val keyboard = LocalSoftwareKeyboardController.current
        val scope = rememberCoroutineScope()
        val submit = { keyboard?.hide(); onSubmit() }
        val back = { keyboard?.hide(); onBack() }
        val dismiss: () -> Unit = {
            keyboard?.hide()
            scope.launch { dismissNuvioBottomSheet(sheetState, onDismiss) }
        }
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp).imePadding().navigationBarsPadding()
                .padding(horizontal = tokens.spacing.sheetPadding)
                .padding(bottom = tokens.spacing.sheetPadding),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.listGap),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (state.key != null) {
                    IconButton(onClick = back, enabled = !state.isPending) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(Res.string.action_back))
                    }
                }
                Text(
                    text = stringResource(when (state.mode) {
                        LibraryListDialogMode.MANAGE -> Res.string.library_manage_lists
                        LibraryListDialogMode.DELETE -> Res.string.library_list_delete
                        LibraryListDialogMode.EDIT -> if (creating) Res.string.library_create_list else Res.string.library_edit_list
                    }),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = dismiss, enabled = !state.isPending) {
                    Icon(Icons.Rounded.Close, stringResource(Res.string.action_close), tint = tokens.colors.textMuted)
                }
            }
            when (state.mode) {
                LibraryListDialogMode.MANAGE -> Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(tokens.spacing.listGap),
                ) {
                    LibraryListRows(
                        tabs = personal,
                        onEdit = onEdit,
                    )
                    if (isTraktSource && tabs.isNotEmpty()) {
                        var importInput by remember { mutableStateOf("") }
                        var importError by remember { mutableStateOf(false) }
                        var renamingTab by remember { mutableStateOf<TrackingLibraryTab?>(null) }
                        val orderedTabs = remember(tabs, traktListOrder) {
                            val orderIndex = traktListOrder.withIndex().associate { it.value to it.index }
                            tabs.sortedBy { orderIndex[it.key] ?: Int.MAX_VALUE }
                        }
                        val orderedKeys = remember(orderedTabs) { orderedTabs.map { it.key } }
                        Text(
                            text = stringResource(Res.string.library_manage_visibility_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        orderedTabs.forEachIndexed { index, tab ->
                            val isVisible = tab.key !in hiddenTraktListKeys
                            val isImported = tab.key.startsWith(com.nuvio.app.features.trakt.TRAKT_IMPORTED_LIST_PREFIX)
                            val displayName = traktListCustomNames[tab.key]?.takeIf { it.isNotBlank() } ?: tab.title
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleTraktVisibility(tab.key) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Checkbox(
                                    checked = isVisible,
                                    onCheckedChange = { onToggleTraktVisibility(tab.key) },
                                )
                                Text(
                                    text = displayName,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = { onMoveTraktList(tab.key, orderedKeys, -1) },
                                    enabled = index > 0,
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null)
                                }
                                IconButton(
                                    onClick = { onMoveTraktList(tab.key, orderedKeys, 1) },
                                    enabled = index < orderedTabs.lastIndex,
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null)
                                }
                                IconButton(onClick = { renamingTab = tab }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null)
                                }
                                if (isImported) {
                                    IconButton(onClick = { onRemoveImportedTraktList(tab.key) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = tokens.colors.danger,
                                        )
                                    }
                                }
                            }
                        }
                        renamingTab?.let { targetTab ->
                            var draftName by remember(targetTab.key) {
                                mutableStateOf(traktListCustomNames[targetTab.key].orEmpty().ifBlank { targetTab.title })
                            }
                            AlertDialog(
                                onDismissRequest = { renamingTab = null },
                                title = { Text(targetTab.title) },
                                text = {
                                    OutlinedTextField(
                                        value = draftName,
                                        onValueChange = { draftName = it },
                                        singleLine = true,
                                        placeholder = { Text(targetTab.title) },
                                    )
                                },
                                confirmButton = {
                                    TextButton(onClick = {
                                        onRenameTraktList(targetTab.key, if (draftName.trim() == targetTab.title) "" else draftName)
                                        renamingTab = null
                                    }) {
                                        Text(stringResource(Res.string.action_save))
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = {
                                        onRenameTraktList(targetTab.key, "")
                                        renamingTab = null
                                    }) {
                                        Text("Reset")
                                    }
                                },
                            )
                        }
                        Text(
                            text = stringResource(Res.string.library_import_public_list_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = importInput,
                                onValueChange = {
                                    importInput = it
                                    importError = false
                                },
                                singleLine = true,
                                placeholder = { Text(stringResource(Res.string.library_import_public_list_hint)) },
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    val parsed = com.nuvio.app.features.trakt.TraktPublicListUrlParser.parse(importInput)
                                    if (parsed == null) {
                                        importError = true
                                    } else {
                                        importError = false
                                        importInput = ""
                                        onImportTraktPublicList(parsed.toStorageSpec())
                                    }
                                },
                                enabled = importInput.isNotBlank(),
                            ) {
                                Text(stringResource(Res.string.library_import_public_list_action))
                            }
                        }
                        if (importError) {
                            Text(
                                text = stringResource(Res.string.library_import_public_list_invalid),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.colors.danger,
                            )
                        }
                    }
                }
                LibraryListDialogMode.EDIT -> LibraryListEditor(
                    state = state,
                    capabilities = capabilities,
                    onNameChange = onNameChange,
                    onDescriptionChange = onDescriptionChange,
                    onPrivacyChange = onPrivacyChange,
                    onSubmit = submit,
                    modifier = Modifier.weight(1f, fill = false),
                )
                LibraryListDialogMode.DELETE -> Text(
                    text = stringResource(Res.string.library_list_delete_message, state.name),
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.colors.textMuted,
                )
            }
            state.error?.let {
                Text(
                    text = errorMessage ?: stringResource(if (state.mode == LibraryListDialogMode.DELETE)
                        Res.string.library_list_delete_failed else Res.string.library_list_save_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.danger,
                )
            }
            when (state.mode) {
                LibraryListDialogMode.MANAGE -> NuvioPrimaryButton(
                    text = stringResource(Res.string.library_create_list),
                    onClick = onCreate,
                )
                LibraryListDialogMode.EDIT -> {
                    NuvioPrimaryButton(
                        text = stringResource(when {
                            state.isPending -> Res.string.action_saving
                            creating -> Res.string.library_create_list_action
                            else -> Res.string.action_save
                        }),
                        enabled = !state.isPending && state.name.isNotBlank(),
                        onClick = submit,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        if (creating) {
                            TextButton(onClick = back, enabled = !state.isPending) {
                                Text(stringResource(Res.string.library_manage_lists))
                            }
                        } else if (editing != null) {
                            TextButton(onClick = { keyboard?.hide(); onDelete(editing) }, enabled = !state.isPending) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = tokens.colors.danger)
                                Text(stringResource(Res.string.library_list_delete_action), color = tokens.colors.danger,
                                    modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
                LibraryListDialogMode.DELETE -> Row(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(tokens.spacing.controlGap),
                ) {
                    TextButton(onClick = back, enabled = !state.isPending, modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.action_cancel))
                    }
                    Button(
                        onClick = submit,
                        enabled = !state.isPending,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        shape = tokens.shapes.button,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.colors.danger, contentColor = tokens.colors.onAccent),
                    ) { Text(stringResource(Res.string.library_list_delete_action)) }
                }
            }
        }
    }
}
