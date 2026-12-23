package com.example.cinevault.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cinevault.data.model.AdminPasscodeHasher
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MarqueeGold
import com.example.ui.theme.VoidObsidian

@Composable
fun AdminPasscodeGate(
    adminEmail: String?,
    adminUid: String,
    hasConfiguredPasscode: Boolean?,
    isBusy: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSetupPasscode: (String, String) -> Unit,
    onUnlockWithPasscode: (String) -> Unit,
    onSwitchAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (hasConfiguredPasscode == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MarqueeGold)
        }
        return
    }

    var passcode by remember(hasConfiguredPasscode) { mutableStateOf("") }
    var confirmPasscode by remember(hasConfiguredPasscode) { mutableStateOf("") }
    var showPasscode by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MarqueeGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (hasConfiguredPasscode) Icons.Default.Key else Icons.Default.AdminPanelSettings,
                    contentDescription = null,
                    tint = MarqueeGold,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = if (hasConfiguredPasscode) {
                        "Admin Studio Passcode"
                    } else {
                        "Set Your Admin ID Passcode"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (hasConfiguredPasscode) {
                        "Enter your Admin passcode to unlock movies, series, and Admin ID management."
                    } else {
                        "Claim your personal Admin ID passcode (${AdminPasscodeHasher.MIN_PASSCODE_LENGTH}–${AdminPasscodeHasher.MAX_PASSCODE_LENGTH} chars). It is securely hashed and saved to your admin account."
                    },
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
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = adminEmail ?: "Authorized Admin",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Admin ID: $adminUid",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedTextField(
                    value = passcode,
                    onValueChange = {
                        passcode = it
                        if (errorMessage != null) onClearError()
                    },
                    label = { Text(if (hasConfiguredPasscode) "Admin Passcode" else "Create Admin Passcode") },
                    singleLine = true,
                    visualTransformation = if (showPasscode) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = if (hasConfiguredPasscode) ImeAction.Done else ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (hasConfiguredPasscode && !isBusy) {
                                onUnlockWithPasscode(passcode)
                            }
                        }
                    ),
                    trailingIcon = {
                        IconButton(
                            onClick = { showPasscode = !showPasscode },
                            modifier = Modifier.testTag("admin_passcode_toggle_visibility")
                        ) {
                            Icon(
                                imageVector = if (showPasscode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPasscode) "Hide passcode" else "Show passcode"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(
                            if (hasConfiguredPasscode) "admin_passcode_unlock_input" else "admin_passcode_setup_input"
                        )
                )

                if (!hasConfiguredPasscode) {
                    OutlinedTextField(
                        value = confirmPasscode,
                        onValueChange = {
                            confirmPasscode = it
                            if (errorMessage != null) onClearError()
                        },
                        label = { Text("Confirm Admin Passcode") },
                        singleLine = true,
                        visualTransformation = if (showPasscode) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!isBusy && AdminPasscodeHasher.isValidPasscodeFormat(passcode)) {
                                    onSetupPasscode(passcode, confirmPasscode)
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_passcode_confirm_input")
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = CinemaCrimson,
                        textAlign = TextAlign.Center
                    )
                }

                Button(
                    onClick = {
                        if (hasConfiguredPasscode) {
                            onUnlockWithPasscode(passcode)
                        } else {
                            onSetupPasscode(passcode, confirmPasscode)
                        }
                    },
                    enabled = !isBusy && if (hasConfiguredPasscode) {
                        passcode.isNotBlank()
                    } else {
                        AdminPasscodeHasher.isValidPasscodeFormat(passcode) && confirmPasscode.isNotEmpty()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaCrimson),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(
                            if (hasConfiguredPasscode) "admin_passcode_unlock_button" else "admin_passcode_setup_button"
                        )
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(if (hasConfiguredPasscode) "Unlock Admin Studio" else "Save Passcode & Unlock")
                }

                OutlinedButton(
                    onClick = onSwitchAccount,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_gate_switch_account_button")
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Switch Google Account", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun ChangeAdminPasscodeDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (current: String, next: String, confirm: String) -> Unit
) {
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showText by remember { mutableStateOf(false) }
    val valid = current.isNotBlank() &&
        AdminPasscodeHasher.isValidPasscodeFormat(next) &&
        next == confirm

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Change Admin Passcode", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Passcodes must be ${AdminPasscodeHasher.MIN_PASSCODE_LENGTH}–${AdminPasscodeHasher.MAX_PASSCODE_LENGTH} characters.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = current,
                    onValueChange = { current = it },
                    label = { Text("Current Passcode") },
                    singleLine = true,
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = next,
                    onValueChange = { next = it },
                    label = { Text("New Passcode") },
                    singleLine = true,
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm New Passcode") },
                    singleLine = true,
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showText = !showText }) {
                            Icon(
                                imageVector = if (showText) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showText) "Hide passcode" else "Show passcode"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(current, next, confirm)
                    onDismiss()
                },
                enabled = valid && !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = CinemaCrimson)
            ) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
