package com.example.features.auth

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.ApexSubScreenTopBar
import com.example.ui.components.MemberAvatar
import com.example.ui.components.PrimaryAthleticButton
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay

@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    isAuthenticatedOnboarding: Boolean = false,
    onRegistrationSuccess: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = !isAuthenticatedOnboarding) { onNavigateBack() }
    val state by viewModel.registerState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    val context = LocalContext.current

    var revealStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        for (step in 1..4) {
            revealStep = step
            delay(110)
        }
    }

    // Zero-permission Android Photo Picker (Google Play compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> viewModel.setRegisterAvatar(uri?.toString()) }
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            ApexSubScreenTopBar(
                title = "New Member",
                subtitle = null,
                onBackClick = {
                    if (isAuthenticatedOnboarding) {
                        viewModel.signOut(context)
                    } else {
                        onNavigateBack()
                    }
                }
            )

            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                AnimatedVisibility(
                    visible = revealStep >= 1,
                    enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 5 }
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                MemberAvatar(
                                    fullName = state.fullName.ifBlank { "Member" },
                                    avatarUri = state.selectedAvatarUri,
                                    size = 68.dp,
                                    borderColor = MaterialTheme.colorScheme.primary
                                )
                                Surface(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .testTag("register_pick_photo_button"),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddAPhoto,
                                            contentDescription = "Select profile picture",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Photo",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (state.selectedAvatarUri == null) "Choose Photo" else "Change Photo",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                AnimatedVisibility(
                    visible = revealStep >= 2,
                    enter = fadeIn(tween(280)) + slideInVertically(tween(280)) { it / 5 }
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = state.fullName,
                                onValueChange = { viewModel.updateRegisterField(fullName = it) },
                                label = { Text("Full Name") },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_fullname_input"),
                                shape = MaterialTheme.shapes.small
                            )

                            OutlinedTextField(
                                value = state.phone,
                                onValueChange = { viewModel.updateRegisterField(phone = it) },
                                label = { Text("Phone (Optional)") },
                                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_phone_input"),
                                shape = MaterialTheme.shapes.small
                            )

                            if (state.email.isNotBlank()) {
                                OutlinedTextField(
                                    value = state.email,
                                    onValueChange = { viewModel.updateRegisterField(email = it) },
                                    label = { Text("Email") },
                                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                    readOnly = isAuthenticatedOnboarding,
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_email_input"),
                                    shape = MaterialTheme.shapes.small
                                )
                            }

                            AnimatedVisibility(
                                visible = revealStep >= 3,
                                enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 4 }
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = state.fitnessGoal,
                                        onValueChange = { viewModel.updateRegisterField(fitnessGoal = it) },
                                        label = { Text("Goal") },
                                        leadingIcon = { Icon(Icons.Rounded.FitnessCenter, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("register_goal_input"),
                                        shape = MaterialTheme.shapes.small
                                    )

                                    OutlinedTextField(
                                        value = state.referralCode,
                                        onValueChange = { viewModel.updateRegisterField(referralCode = it) },
                                        label = { Text("Referral Code (Optional)") },
                                        placeholder = { Text("GP-REF-1042") },
                                        leadingIcon = { Icon(Icons.Rounded.CardGiftcard, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("register_referral_input"),
                                        shape = MaterialTheme.shapes.small
                                    )
                                }
                            }

                            if (!state.errorMessage.isNullOrBlank()) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = semantic.alertCoralContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = state.errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.alertCoral,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            AnimatedVisibility(
                                visible = revealStep >= 4,
                                enter = fadeIn(tween(260))
                            ) {
                                if (state.isSubmitting) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                        Spacer(modifier = Modifier.size(10.dp))
                                        Text("Saving...")
                                    }
                                } else {
                                    PrimaryAthleticButton(
                                        text = "Continue",
                                        testTag = "register_submit_button",
                                        onClick = { viewModel.submitRegistration(context, onRegistrationSuccess) }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isAuthenticatedOnboarding) {
                        TextButton(onClick = { viewModel.signOut(context) }) {
                            Text("Switch Account")
                        }
                    } else {
                        Text(
                            text = "Sign In",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable(onClick = onNavigateBack)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("register_signin_link")
                        )
                    }
                }
            }
        }
    }
}
