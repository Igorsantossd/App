package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Loan
import com.example.data.model.LoanStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.domain.LoanCalculator
import com.example.ui.components.EmptyLoansView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FintechCard
import com.example.ui.theme.PixTeal500

@Composable
fun AdminClientsScreen(
    clientsState: UiState<List<UserProfile>>,
    loansState: UiState<List<Loan>>,
    isBusy: Boolean,
    onUpdateLimit: (String, Double, () -> Unit) -> Unit
) {
    val loans = (loansState as? UiState.Success)?.data.orEmpty()
    var clientToEdit by remember { mutableStateOf<UserProfile?>(null) }

    when (clientsState) {
        is UiState.Loading -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = PixTeal500)
            }
        }
        is UiState.Error -> {
            Column(modifier = Modifier.padding(16.dp)) { ErrorBanner(clientsState.message) }
        }
        is UiState.Success -> {
            val clients = clientsState.data
            if (clients.isEmpty()) {
                EmptyLoansView(
                    title = "Nenhum cliente cadastrado",
                    subtitle = "Assim que usuários entrarem no aplicativo, seus perfis aparecerão aqui."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = clients, key = { it.userId }) { client ->
                        val activeCount = loans.count {
                            it.userId == client.userId && it.statusEnum == LoanStatus.ACTIVE
                        }
                        FintechCard(onClick = { clientToEdit = client }) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(11.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(client.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(client.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (client.pixKey.isNotBlank()) {
                                        Text(
                                            "Pix (${client.pixKeyType}): ${client.pixKey}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Limite: ${LoanCalculator.formatBrl(client.creditLimit)} • $activeCount ativo(s)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PixTeal500,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Ajustar limite",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }

    clientToEdit?.let { client ->
        var limitText by remember(client.userId) { mutableStateOf(client.creditLimit.toString()) }
        AlertDialog(
            onDismissRequest = { clientToEdit = null },
            title = { Text("Ajustar limite de crédito") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(client.displayName, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it.replace(",", ".") },
                        label = { Text("Novo limite aprovado (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val value = limitText.toDoubleOrNull()?.coerceIn(0.0, 500_000.0) ?: return@Button
                        onUpdateLimit(client.userId, value) { clientToEdit = null }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = PixTeal500),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Salvar limite")
                }
            },
            dismissButton = {
                TextButton(onClick = { clientToEdit = null }) { Text("Cancelar") }
            }
        )
    }
}
