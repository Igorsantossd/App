package com.example.ui.admin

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.Loan
import com.example.data.model.PixConfig
import com.example.data.model.PixKeyType
import com.example.data.model.PixPayment
import com.example.data.model.PixPaymentDirection
import com.example.data.model.PixPaymentStatus
import com.example.data.model.PspMode
import com.example.data.model.UiState
import com.example.domain.LoanCalculator
import com.example.domain.PixKeyValidator
import com.example.ui.components.EmptyLoansView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FintechCard
import com.example.ui.components.PixPaymentStatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PixTeal500
import com.example.ui.theme.StatusError

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPixScreen(
    pixPaymentsState: UiState<List<PixPayment>>,
    loansState: UiState<List<Loan>>,
    pixConfig: PixConfig,
    isBusy: Boolean,
    onConfirmPayment: (PixPayment, Loan, String) -> Unit,
    onRejectPayment: (PixPayment, String) -> Unit,
    onSavePixConfig: (PixConfig) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val payments = (pixPaymentsState as? UiState.Success)?.data.orEmpty()
    val loans = (loansState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            val pendingCount = payments.count { it.statusEnum == PixPaymentStatus.AWAITING_CONFIRMATION }
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(if (pendingCount > 0) "Conciliação ($pendingCount)" else "Conciliação") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Configurar Pix e Taxas") }
            )
        }

        if (selectedTab == 0) {
            if (pixPaymentsState is UiState.Error) {
                Column(modifier = Modifier.padding(16.dp)) { ErrorBanner(pixPaymentsState.message) }
            }
            if (payments.isEmpty()) {
                EmptyLoansView(
                    title = "Nenhuma movimentação Pix",
                    subtitle = "Pagamentos de parcelas e liberações de empréstimo aparecerão aqui em tempo real."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = payments, key = { it.id }) { pay ->
                        val loan = loans.firstOrNull { it.id == pay.loanId }
                        FintechCard {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pay.borrowerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (pay.directionEnum == PixPaymentDirection.DISBURSEMENT) "Liberação via Pix" else "Parcela ${pay.installmentNumber}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PixPaymentStatusBadge(pay.statusEnum)
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    LoanCalculator.formatBrl(pay.amount),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "TXID: ${pay.pixTxId}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (pay.e2eReference.isNotBlank()) {
                                    Text(
                                        "Ref/E2E: ${pay.e2eReference}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (pay.statusEnum == PixPaymentStatus.AWAITING_CONFIRMATION && loan != null) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { onRejectPayment(pay, "Comprovante não localizado no extrato.") },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Recusar")
                                        }
                                        Button(
                                            onClick = { onConfirmPayment(pay, loan, "Conciliado no extrato Pix.") },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = PixTeal500, contentColor = Color.White),
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .height(48.dp)
                                                .testTag("confirm_pix_payment_button")
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Confirmar Pix")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        } else {
            PixSettingsForm(
                initialConfig = pixConfig,
                isBusy = isBusy,
                onSave = onSavePixConfig
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PixSettingsForm(
    initialConfig: PixConfig,
    isBusy: Boolean,
    onSave: (PixConfig) -> Unit
) {
    var companyName by remember { mutableStateOf(initialConfig.companyName) }
    var merchantName by remember { mutableStateOf(initialConfig.merchantName) }
    var merchantCity by remember { mutableStateOf(initialConfig.merchantCity) }
    var pixKeyType by remember { mutableStateOf(PixKeyType.fromRaw(initialConfig.pixKeyType)) }
    var pixKey by remember { mutableStateOf(initialConfig.pixKey) }
    var monthlyRate by remember { mutableStateOf(initialConfig.defaultMonthlyRate.toString()) }
    var lateFee by remember { mutableStateOf(initialConfig.lateFeePercent.toString()) }
    var dailyInterest by remember { mutableStateOf(initialConfig.dailyInterestPercent.toString()) }
    var minAmount by remember { mutableStateOf(initialConfig.minLoanAmount.toString()) }
    var maxAmount by remember { mutableStateOf(initialConfig.maxLoanAmount.toString()) }
    var maxInst by remember { mutableStateOf(initialConfig.maxInstallments.toString()) }
    var pspMode by remember { mutableStateOf(PspMode.fromRaw(initialConfig.pspMode)) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialConfig.updatedAt) {
        companyName = initialConfig.companyName
        merchantName = initialConfig.merchantName
        merchantCity = initialConfig.merchantCity
        pixKeyType = PixKeyType.fromRaw(initialConfig.pixKeyType)
        pixKey = initialConfig.pixKey
        monthlyRate = initialConfig.defaultMonthlyRate.toString()
        lateFee = initialConfig.lateFeePercent.toString()
        dailyInterest = initialConfig.dailyInterestPercent.toString()
        minAmount = initialConfig.minLoanAmount.toString()
        maxAmount = initialConfig.maxLoanAmount.toString()
        maxInst = initialConfig.maxInstallments.toString()
        pspMode = PspMode.fromRaw(initialConfig.pspMode)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = PixTeal500, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Os códigos Pix Copia e Cola e QR Codes gerados seguem o padrão EMVCo do Banco Central usando a chave configurada abaixo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        item {
            FintechCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Pix, contentDescription = null, tint = PixTeal500)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Recebedor Pix", style = MaterialTheme.typography.titleMedium)
                    }

                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it.take(60) },
                        label = { Text("Nome fantasia exibido no app") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = merchantName,
                        onValueChange = { merchantName = it.take(25) },
                        label = { Text("Nome do recebedor no Pix (máx. 25)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = merchantCity,
                        onValueChange = { merchantCity = it.take(15) },
                        label = { Text("Cidade no Pix (máx. 15)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Tipo da chave Pix", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        label = { Text("Chave Pix recebedora") },
                        placeholder = { Text(pixKeyType.hint) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_pix_key_input")
                    )

                    Text("Modo de operação Pix", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PspMode.entries.forEach { mode ->
                            FilterChip(
                                selected = pspMode == mode,
                                onClick = { pspMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }
        }

        item {
            FintechCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Taxas e limites de empréstimo", style = MaterialTheme.typography.titleMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = monthlyRate,
                            onValueChange = { monthlyRate = it.replace(",", ".") },
                            label = { Text("Juros a.m. (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lateFee,
                            onValueChange = { lateFee = it.replace(",", ".") },
                            label = { Text("Multa atraso (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = dailyInterest,
                            onValueChange = { dailyInterest = it.replace(",", ".") },
                            label = { Text("Juros mora/dia (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxInst,
                            onValueChange = { maxInst = it.filter { c -> c.isDigit() } },
                            label = { Text("Máx. parcelas") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = minAmount,
                            onValueChange = { minAmount = it.replace(",", ".") },
                            label = { Text("Mínimo (R$)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxAmount,
                            onValueChange = { maxAmount = it.replace(",", ".") },
                            label = { Text("Máximo (R$)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    validationError?.let { ErrorBanner(it) }

                    Button(
                        onClick = {
                            val keyErr = PixKeyValidator.validate(pixKeyType, pixKey)
                            if (keyErr != null) {
                                validationError = keyErr
                                return@Button
                            }
                            val min = minAmount.toDoubleOrNull() ?: 200.0
                            val max = maxAmount.toDoubleOrNull() ?: 25000.0
                            if (max < min || min < 50.0) {
                                validationError = "Verifique os limites mínimo (>= R$ 50) e máximo."
                                return@Button
                            }
                            validationError = null
                            onSave(
                                initialConfig.copy(
                                    companyName = companyName,
                                    merchantName = merchantName,
                                    merchantCity = merchantCity,
                                    pixKeyType = pixKeyType.name,
                                    pixKey = pixKey,
                                    defaultMonthlyRate = monthlyRate.toDoubleOrNull() ?: 2.99,
                                    lateFeePercent = lateFee.toDoubleOrNull() ?: 2.0,
                                    dailyInterestPercent = dailyInterest.toDoubleOrNull() ?: 0.033,
                                    minLoanAmount = min,
                                    maxLoanAmount = max,
                                    maxInstallments = (maxInst.toLongOrNull() ?: 24L).coerceIn(1L, 48L),
                                    pspMode = pspMode.name
                                )
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PixTeal500, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_pix_config_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Salvar configurações Pix e taxas", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}
