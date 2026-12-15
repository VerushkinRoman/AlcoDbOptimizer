package com.alcodb.optimizer.feature_scan.compose.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenEvent
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenState
import org.jetbrains.compose.resources.stringResource
import alcodboptimizer.composeapp.generated.resources.Res
import alcodboptimizer.composeapp.generated.resources.cancel
import alcodboptimizer.composeapp.generated.resources.remote_copy_title
import alcodboptimizer.composeapp.generated.resources.remote_copy_search
import alcodboptimizer.composeapp.generated.resources.remote_copy_collection
import alcodboptimizer.composeapp.generated.resources.remote_copy_document
import alcodboptimizer.composeapp.generated.resources.remote_copy_overwrite
import alcodboptimizer.composeapp.generated.resources.remote_copy_confirm_title

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RemoteCopyDialog(
    state: ScanScreenState,
    onEvent: (ScanScreenEvent) -> Unit,
) {
    if (!state.isRemoteCopyDialogVisible) return

    AlertDialog(
        onDismissRequest = { onEvent(ScanScreenEvent.OnRemoteCopyDismiss) },
        title = { Text(stringResource(Res.string.remote_copy_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.remoteCopyQuery,
                    onValueChange = { onEvent(ScanScreenEvent.OnRemoteCopyQueryChanged(it)) },
                    label = {                     Text(stringResource(Res.string.remote_copy_collection)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { onEvent(ScanScreenEvent.OnRemoteCopySearch) },
                    enabled = !state.isRemoteCopyLoading,
                ) {
                    Text(stringResource(Res.string.remote_copy_search))
                }

                Text("Источник")
                CollectionDropdown(
                    collections = state.remoteCopyCollections,
                    selected = state.remoteCopySourceCollection,
                    documents = state.remoteCopySourceDocuments,
                    selectedDocument = state.remoteCopySourceDocument,
                    onCollectionSelected = { onEvent(ScanScreenEvent.OnRemoteCopySourceCollectionSelected(it)) },
                    onDocumentSelected = { onEvent(ScanScreenEvent.OnRemoteCopySourceDocumentSelected(it)) },
                )

                Text("Цель")
                CollectionDropdown(
                    collections = state.remoteCopyCollections,
                    selected = state.remoteCopyTargetCollection,
                    documents = state.remoteCopyTargetDocuments,
                    selectedDocument = state.remoteCopyTargetDocument,
                    onCollectionSelected = { onEvent(ScanScreenEvent.OnRemoteCopyTargetCollectionSelected(it)) },
                    onDocumentSelected = { onEvent(ScanScreenEvent.OnRemoteCopyTargetDocumentSelected(it)) },
                )

                if (state.remoteCopyError != null) {
                    Text(state.remoteCopyError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onEvent(ScanScreenEvent.OnRemoteCopyConfirmClick) },
                enabled = state.remoteCopySourceCollection != null &&
                    state.remoteCopySourceDocument != null &&
                    state.remoteCopyTargetCollection != null &&
                    state.remoteCopyTargetDocument != null &&
                    !state.isRemoteCopyLoading,
            ) {
                Text("Перезаписать")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = { onEvent(ScanScreenEvent.OnRemoteCopyDismiss) }) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )

    if (state.isRemoteCopyConfirmVisible) {
        AlertDialog(
            onDismissRequest = { onEvent(ScanScreenEvent.OnRemoteCopyConfirmDismiss) },
            title = { Text(stringResource(Res.string.remote_copy_confirm_title)) },
            text = {
                Text(
                    "Источник: ${state.remoteCopySourceCollection}/${state.remoteCopySourceDocument}\n" +
                        "Цель: ${state.remoteCopyTargetCollection}/${state.remoteCopyTargetDocument}"
                )
            },
            confirmButton = {
                Button(onClick = { onEvent(ScanScreenEvent.OnRemoteCopyConfirm) }) {
                    Text(stringResource(Res.string.remote_copy_overwrite))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { onEvent(ScanScreenEvent.OnRemoteCopyConfirmDismiss) }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollectionDropdown(
    collections: List<String>,
    selected: String?,
    documents: List<String>,
    selectedDocument: String?,
    onCollectionSelected: (String) -> Unit,
    onDocumentSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            value = selected ?: "",
            onValueChange = {},
            readOnly = true,
                                label = { Text(stringResource(Res.string.remote_copy_collection)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            collections.forEach { collection ->
                DropdownMenuItem(
                    text = { Text(collection) },
                    onClick = {
                        onCollectionSelected(collection)
                        expanded = false
                    },
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(4.dp))
    var docExpanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = docExpanded,
        onExpandedChange = { docExpanded = !docExpanded },
    ) {
        OutlinedTextField(
            value = selectedDocument ?: "",
            onValueChange = {},
            readOnly = true,
                                label = { Text(stringResource(Res.string.remote_copy_document)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = docExpanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = docExpanded,
            onDismissRequest = { docExpanded = false },
        ) {
            documents.forEach { document ->
                DropdownMenuItem(
                    text = { Text(document) },
                    onClick = {
                        onDocumentSelected(document)
                        docExpanded = false
                    },
                )
            }
        }
    }
}