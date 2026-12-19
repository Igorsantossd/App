package com.example.ui.tools

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pix
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.example.data.model.PixKeyType
import com.example.domain.LoanCalculator
import com.example.domain.PixBrCodeGenerator
import com.example.domain.PixKeyValidator
import com.example.ui.theme.Emerald900
import com.example.ui.theme.PixMint300
import com.example.ui.theme.PixTeal500
import kotlinx.coroutines.launch

private enum class LocalToolTab(val label: String) {
    SIMULATOR("Simulador"),
    PIX("Gerar Pix")
}

/**
 * Pure local calculator & EMVCo Pix BR Code utility shown when a GitHub-built APK
 * does not include google-services.json. Performs zero Firestore/Auth operations.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalToolsScreen(
    onShowFirebaseInfo: () -> Unit
) {
    var tab by remember { mutableStateOf(LocalToolTab.SIMULATOR) }
    var pixPrefillAmount by remember { mutableStateOf("250.00") }
    var pixPrefillDesc by remember { mutableStateOf("Parcela emprestimo") }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Pix,
                            contentDescription = null,
                            tint = PixTeal500,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (tab == LocalToolTab.SIMULATOR) {
                                "CredPix • Simulador"
                            } else {
                                "CredPix • Gerador Pix"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onShowFirebaseInfo,
                        modifier = Modifier.testTag("firebase_status_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = "Ver configuração Firebase"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == LocalToolTab.SIMULATOR,
                    onClick = { tab = LocalToolTab.SIMULATOR },
                    icon = { Icon(Icons.Rounded.Calculate, contentDescription = "Simulador") },
                    label = { Text("Simulador") },
                    modifier = Modifier.testTag("local_tab_simulator")
                )
                NavigationBarItem(
                    selected = tab == LocalToolTab.PIX,
                    onClick = { tab = LocalToolTab.PIX },
                    icon = { Icon(Icons.Rounded.QrCode2, contentDescription = "Gerar Pix") },
                    label = { Text("Gerar Pix") },
                    modifier = Modifier.testTag("local_tab_pix")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
            ) {
                when (tab) {
                    LocalToolTab.SIMULATOR -> LocalPriceSimulatorTab(
                        onGeneratePixForInstallment = { amount, count ->
                            pixPrefillAmount = String.format(Locale.US, "%.2f", amount)
                            pixPrefillDesc = "Parcela 1/$count"
                            tab = LocalToolTab.PIX
                        }
                    )
                    LocalToolTab.PIX -> LocalPixGeneratorTab(
                        initialAmount = pixPrefillAmount,
                        initialDescription = pixPrefillDesc,
                        onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalPriceSimulatorTab(
    onGeneratePixForInstallment: (Double, Int) -> Unit
) {
    var principal by remember { mutableDoubleStateOf(2000.0) }
    var monthlyRate by remember { mutableDoubleStateOf(2.99) }
    var installments by remember { mutableIntStateOf(12) }
    var showSchedule by remember { mutableStateOf(true) }

    val simulation = remember(principal, monthlyRate, installments) {
        LoanCalculator.simulatePrice(
            principalAmount = principal,
            monthlyRatePercent = monthlyRate,
            installmentsCount = installments
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(modifier = Modifier.height(4.dp)) }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Modo local ativo (sem nuvem). Simule parcelas reais pela Tabela Price e gere cobranças Pix BR Code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Emerald900),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "PARCELA ESTIMADA (${simulation.installmentsCount}x)",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixMint300,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = LoanCalculator.formatBrl(simulation.installmentAmount),
                        style = MaterialTheme.typography.displayMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SummaryMetric("Total a pagar", LoanCalculator.formatBrl(simulation.totalPayable))
                        SummaryMetric("IOF est.", LoanCalculator.formatBrl(simulation.iofEstimate))
                        SummaryMetric("CET anual", LoanCalculator.formatPercent(simulation.cetAnnualPercent))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            onGeneratePixForInstallment(
                                simulation.installmentAmount,
                                simulation.installmentsCount
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PixMint300,
                            contentColor = Emerald900
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("simulate_to_pix_button")
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gerar Pix da parcela", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SliderLabelRow("Valor solicitado", LoanCalculator.formatBrl(principal))
                    Slider(
                        value = principal.toFloat(),
                        onValueChange = { principal = (it / 50f).toInt() * 50.0 },
                        valueRange = 200f..50000f
                    )

                    SliderLabelRow("Taxa mensal", LoanCalculator.formatPercent(monthlyRate))
                    Slider(
                        value = monthlyRate.toFloat(),
                        onValueChange = { monthlyRate = LoanCalculator.round2(it.toDouble()) },
                        valueRange = 0.5f..12.0f
                    )

                    SliderLabelRow("Prazo", "$installments parcelas")
                    Slider(
                        value = installments.toFloat(),
                        onValueChange = { installments = it.toInt().coerceIn(1, 36) },
                        valueRange = 1f..36f
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cronograma Tabela Price",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { showSchedule = !showSchedule }) {
                    Icon(
                        imageVector = if (showSchedule) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Alternar cronograma"
                    )
                }
            }
        }

        if (showSchedule) {
            items(simulation.schedule, key = { it.number }) { item ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Parcela ${item.number}/${simulation.installmentsCount}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Venc.: ${LoanCalculator.formatDate(item.dueDateMillis)} • Juros: ${LoanCalculator.formatBrl(item.interestPart)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = LoanCalculator.formatBrl(item.amount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun LocalPixGeneratorTab(
    initialAmount: String,
    initialDescription: String,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var keyType by remember { mutableStateOf(PixKeyType.CPF) }
    var rawKey by remember { mutableStateOf("") }
    var merchantName by remember { mutableStateOf("CredPix") }
    var merchantCity by remember { mutableStateOf("Sao Paulo") }
    var amountText by remember(initialAmount) { mutableStateOf(initialAmount) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }
    var generatedPayload by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(modifier = Modifier.height(4.dp)) }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Tipo da chave Pix",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixKeyType.entries.forEach { type ->
                            FilterChip(
                                selected = keyType == type,
                                onClick = { keyType = type; errorText = null },
                                label = { Text(type.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = rawKey,
                        onValueChange = { rawKey = it; errorText = null },
                        label = { Text("Chave Pix (${keyType.label})") },
                        isError = errorText != null,
                        supportingText = errorText?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("local_pix_key_input")
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.replace(',', '.') },
                        label = { Text("Valor em R$") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("local_pix_amount_input")
                    )

                    OutlinedTextField(
                        value = merchantName,
                        onValueChange = { merchantName = it.take(25) },
                        label = { Text("Nome do recebedor") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = merchantCity,
                            onValueChange = { merchantCity = it.take(15) },
                            label = { Text("Cidade") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it.take(40) },
                            label = { Text("Descrição") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            val validationError = PixKeyValidator.validate(keyType, rawKey)
                            if (validationError != null) {
                                errorText = validationError
                                return@Button
                            }
                            val amount = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            val normalizedKey = PixKeyValidator.normalizeForPayload(keyType, rawKey)
                            val txId = PixBrCodeGenerator.buildTxId("LOCAL", 1)
                            val payload = PixBrCodeGenerator.generatePayload(
                                pixKey = normalizedKey,
                                merchantName = merchantName,
                                merchantCity = merchantCity,
                                amount = amount,
                                txId = txId,
                                description = description
                            )
                            generatedPayload = payload
                            qrBitmap = PixBrCodeGenerator.generateQrBitmap(payload, sizePx = 512)
                            errorText = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald900),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("local_generate_pix_button")
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gerar Pix Copia e Cola e QR Code", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val payload = generatedPayload
        if (!payload.isNullOrBlank()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "QR Code Pix (Padrão Banco Central)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        qrBitmap?.let { bmp ->
                            Box(
                                modifier = Modifier
                                    .background(Color.White, RoundedCornerShape(16.dp))
                                    .padding(12.dp)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "QR Code Pix",
                                    modifier = Modifier.size(210.dp)
                                )
                            }
                        }
                        HorizontalDivider()
                        Text(
                            text = payload,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(payload))
                                onMessage("Código Pix Copia e Cola copiado!")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("local_copy_pix_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Copiar código Pix")
                        }
                        OutlinedButton(
                            onClick = {
                                try {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, payload)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Compartilhar Pix"))
                                } catch (_: Throwable) {
                                    onMessage("Não foi possível abrir o compartilhamento.")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("local_share_pix_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Compartilhar código Pix")
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SliderLabelRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.titleSmall)
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    }
}
