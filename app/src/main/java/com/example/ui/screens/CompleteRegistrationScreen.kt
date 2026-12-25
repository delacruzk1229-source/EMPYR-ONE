package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.UserProfile
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.MetallicEmblem3D
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.MetallicShimmerText
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.InterFontFamily

@Composable
fun CompleteRegistrationScreen(
    profile: UserProfile,
    isBusy: Boolean,
    onSubmit: (
        fullName: String,
        empyrScreenName: String,
        username: String,
        birthdayMonth: Long?,
        birthdayDay: Long?,
        birthdayYear: Long?,
        hideBirthday: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit,
    onFinished: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var fullName by remember { mutableStateOf(profile.fullName ?: profile.displayName) }
    var screenName by remember { mutableStateOf(profile.empyrScreenName ?: profile.displayName) }
    var username by remember { mutableStateOf(profile.username.orEmpty()) }
    var monthText by remember { mutableStateOf(profile.birthdayMonth?.toString().orEmpty()) }
    var dayText by remember { mutableStateOf(profile.birthdayDay?.toString().orEmpty()) }
    var yearText by remember { mutableStateOf(profile.birthdayYear?.toString().orEmpty()) }
    var hideBirthday by remember { mutableStateOf(profile.hideBirthday ?: false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var completed by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = EmpyrGoldBright,
        unfocusedBorderColor = cs.outlineVariant,
        focusedLabelColor = EmpyrGoldBright,
        unfocusedLabelColor = cs.onSurfaceVariant,
        focusedTextColor = cs.onSurface,
        unfocusedTextColor = cs.onSurface,
        cursorColor = EmpyrGoldBright
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MetallicEmblem3D(size = 84.dp, showLightSweep = true)
            Spacer(Modifier.height(14.dp))
            MetallicShimmerText(
                text = "COMPLETE YOUR PROFILE",
                style = MaterialTheme.typography.headlineLarge.copy(fontFamily = CinzelFontFamily),
                textAlign = TextAlign.Center,
                boldEmboss = true
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Set up your EMPYR INTERNATIONAL member identity.",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InterFontFamily),
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))

            if (completed) {
                EmpyrSurfaceCard(featured = true) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Account Created",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = EmpyrGoldBright
                        )
                        Text(
                            text = "Your account has been created! Please verify your email address to continue.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        MetallicGoldButton(
                            text = "Continue",
                            onClick = onFinished,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                EmpyrSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        errorMsg?.let { EmpyrErrorBanner(it) }

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = screenName,
                            onValueChange = { screenName = it },
                            label = { Text("EMPYR Screen Name") },
                            supportingText = { Text("Your public identity inside EMPYR CONNECT.") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it.lowercase().replace(" ", "") },
                            label = { Text("Username") },
                            supportingText = { Text("Unique account username (letters, numbers, _, ., -).") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Birthday (Optional — birth year is never shown publicly)",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = monthText,
                                onValueChange = { monthText = it.filter(Char::isDigit).take(2) },
                                label = { Text("MM") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = dayText,
                                onValueChange = { dayText = it.filter(Char::isDigit).take(2) },
                                label = { Text("DD") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = yearText,
                                onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                                label = { Text("YYYY") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = fieldColors,
                                modifier = Modifier.weight(1.3f)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = hideBirthday,
                                onCheckedChange = { hideBirthday = it },
                                colors = CheckboxDefaults.colors(checkedColor = EmpyrGold)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Keep my birthday private",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurface
                            )
                        }

                        MetallicGoldButton(
                            text = "Save & Create Profile",
                            loading = isBusy,
                            onClick = {
                                errorMsg = null
                                val m = monthText.toLongOrNull()
                                val d = dayText.toLongOrNull()
                                val y = yearText.toLongOrNull()
                                if (fullName.trim().length < 2) {
                                    errorMsg = "Please enter your full name."
                                    return@MetallicGoldButton
                                }
                                if (screenName.trim().length < 2) {
                                    errorMsg = "Please enter your EMPYR Screen Name."
                                    return@MetallicGoldButton
                                }
                                if (username.trim().length < 3) {
                                    errorMsg = "Username must be at least 3 characters."
                                    return@MetallicGoldButton
                                }
                                onSubmit(fullName, screenName, username, m, d, y, hideBirthday) { res ->
                                    res.fold(
                                        onSuccess = { completed = true },
                                        onFailure = { errorMsg = it.message ?: "Unable to save profile." }
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
