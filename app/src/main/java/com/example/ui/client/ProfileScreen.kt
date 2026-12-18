package com.example.ui.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pix
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppMode
import com.example.data.model.PixKeyType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.domain.LoanCalculator
import com.example.domain.PixKeyValidator
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FintechCard
import com.example.ui.theme.PixTeal500
import com.example.ui.theme.StatusError

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profileState: UiState<UserProfile?>,
    isAdmin: Boolean,
    currentMode: AppMode,
    isBusy: Boolean,
    onSaveProfile: (String, String, String, PixKeyType, String, Double) -> Unit,
    onSwitchMode: (AppMode) -> Unit,
    onSignOut: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    var displayName by remember { mutableStateOf("") }
    var cpf by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var monthlyIncome by remember { mutableStateOf("") }
    var pixKeyType by remember { mutableStateOf(PixKeyType.CPF) }
    var pixKey by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profile?.userId, profile?.updatedAt) {
        if (profile != null) {
            displayName = profile.displayName
            cpf = profile.cpf
            phone = profile.phone
            monthlyIncome = if (profile.monthlyIncome > 0) profile.monthlyIncome.toString() else ""
            pixKeyType = PixKeyType.fromRaw(profile.pixKeyType)
            pixKey = profile.pixKey
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Card
        item {
            FintechCard {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName?.ifBlank { "Cliente CredPix" } ?: "Carregando...",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = profile?.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Limite aprovado: ${LoanCalculator.formatBrl(profile?.creditLimit ?: 0.0)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PixTeal500,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Admin Mode Switcher
        if (isAdmin) {
            item {
                FintechCard(
                    onClick = {
                        onSwitchMode(if (currentMode == AppMode.ADMIN) AppMode.CLIENT else AppMode.ADMIN)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = PixTeal500,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (currentMode == AppMode.ADMIN) "Alternar para visão Cliente" else "Abrir Área Administrativa",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sua conta possui acesso completo de administração.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Form Card
        item {
            FintechCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Dados cadastrais", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(80) },
                        label = { Text("Nome completo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cpf,
                        onValueChange = { cpf = it.filter { c -> c.isDigit() }.take(11) },
                        label = { Text("CPF (somente números)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(20) },
                        label = { Text("Celular / WhatsApp") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = monthlyIncome,
                        onValueChange = { monthlyIncome = it.replace(",", ".").take(12) },
                        label = { Text("Renda mensal declarada (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Pix, contentDescription = null, tint = PixTeal500, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chave Pix para recebimento", style = MaterialTheme.typography.titleMedium)
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixKeyType.entries.forEach { type ->
                            FilterChip(
                                selected = pixKeyType == type,
                                onClick = { pixKeyType = type; validationError = null },
                                label = { Text(type.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = pixKey,
                        onValueChange = { pixKey = it.take(100); validationError = null },
                        label = { Text("Chave Pix (${pixKeyType.label})") },
                        placeholder = { Text(pixKeyType.hint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    validationError?.let { ErrorBanner(it) }

                    Button(
                        onClick = {
                            if (displayName.trim().isEmpty()) {
                                validationError = "Informe seu nome completo."
                                return@Button
                            }
                            if (pixKey.isNotBlank()) {
                                val err = PixKeyValidator.validate(pixKeyType, pixKey)
                                if (err != null) {
                                    validationError = err
                                    return@Button
                                }
                            }
                            validationError = null
                            val income = monthlyIncome.toDoubleOrNull() ?: 0.0
                            onSaveProfile(displayName, cpf, phone, pixKeyType, pixKey, income)
                        },
                        enabled = !isBusy && profile != null,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PixTeal500, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_profile_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Salvar alterações")
                    }
                }
            }
        }

        // Sign Out Button
        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sair da conta")
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
