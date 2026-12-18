package com.example.ui.admin

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pix
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Installment
import com.example.data.model.InstallmentStatus
import com.example.data.model.Loan
import com.example.data.model.LoanStatus
import com.example.data.model.PixConfig
import com.example.data.model.UiState
import com.example.domain.LoanCalculator
import com.example.ui.components.EmptyLoansView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FintechCard
import com.example.ui.components.InstallmentStatusBadge
import com.example.ui.components.LoanStatusBadge
import com.example.ui.components.PixPaymentDialog
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PixTeal500
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess

private enum class AdminLoanFilter(val label: String) {
    ALL("Todos"),
    PENDING("Pendentes"),
    ACTIVE("Ativos"),
    PAID_OFF("Quitados"),
    REJECTED("Recusados")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminLoansScreen(
    loansState: UiState<List<Loan>>,
    selectedLoanId: String?,
    installmentsState: UiState<List<Installment>>,
    pixConfig: PixConfig,
    isBusy: Boolean,
    onSelectLoan: (String?) -> Unit,
    onApproveLoan: (Loan, String, String, () -> Unit) -> Unit,
    onRejectLoan: (String, String, () -> Unit) -> Unit,
    onMarkInstallmentPaid: (Loan, Installment) -> Unit
) {
    var filter by remember { mutableStateOf(AdminLoanFilter.ALL) }
    var loanToApprove by remember { mutableStateOf<Loan?>(null) }
    var loanToReject by remember { mutableStateOf<Loan?>(null) }
    var previewPixInstallment by remember { mutableStateOf<Installment?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Filter Chips
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AdminLoanFilter.entries.forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text(f.label) }
                )
            }
        }

        when (loansState) {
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
                Column(modifier = Modifier.padding(16.dp)) { ErrorBanner(loansState.message) }
            }
            is UiState.Success -> {
                val filtered = loansState.data.filter { loan ->
                    when (filter) {
                        AdminLoanFilter.ALL -> true
                        AdminLoanFilter.PENDING -> loan.statusEnum == LoanStatus.PENDING
                        AdminLoanFilter.ACTIVE -> loan.statusEnum == LoanStatus.ACTIVE
                        AdminLoanFilter.PAID_OFF -> loan.statusEnum == LoanStatus.PAID_OFF
                        AdminLoanFilter.REJECTED -> loan.statusEnum == LoanStatus.REJECTED || loan.statusEnum == LoanStatus.CANCELLED
                    }
                }
                if (filtered.isEmpty()) {
                    EmptyLoansView(
                        title = "Nenhum contrato neste filtro",
                        subtitle = "Altere o filtro acima ou aguarde novas solicitações de clientes."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items = filtered, key = { it.id }) { loan ->
                            val isExpanded = selectedLoanId == loan.id
                            AdminLoanCard(
                                loan = loan,
                                isExpanded = isExpanded,
                                installmentsState = installmentsState,
                                isBusy = isBusy,
                                onToggleExpand = { onSelectLoan(if (isExpanded) null else loan.id) },
                                onOpenApprove = { loanToApprove = loan },
                                onOpenReject = { loanToReject = loan },
                                onPreviewPix = { previewPixInstallment = it },
                                onMarkPaid = { inst -> onMarkInstallmentPaid(loan, inst) }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(14.dp)) }
                    }
                }
            }
        }
    }

    loanToApprove?.let { loan ->
        ApproveLoanDialog(
            loan = loan,
            isBusy = isBusy,
            onDismiss = { loanToApprove = null },
            onConfirm = { txId, notes ->
                onApproveLoan(loan, txId, notes) {
                    loanToApprove = null
                }
            }
        )
    }

    loanToReject?.let { loan ->
        RejectLoanDialog(
            loan = loan,
            isBusy = isBusy,
            onDismiss = { loanToReject = null },
            onConfirm = { reason ->
                onRejectLoan(loan.id, reason) {
                    loanToReject = null
                }
            }
        )
    }

    previewPixInstallment?.let { inst ->
        PixPaymentDialog(
            installment = inst,
            companyName = pixConfig.companyName,
            isBusy = isBusy,
            onDismiss = { previewPixInstallment = null },
            onNotifyPaid = { previewPixInstallment = null }
        )
    }
}

@Composable
private fun AdminLoanCard(
    loan: Loan,
    isExpanded: Boolean,
    installmentsState: UiState<List<Installment>>,
    isBusy: Boolean,
    onToggleExpand: () -> Unit,
    onOpenApprove: () -> Unit,
    onOpenReject: () -> Unit,
    onPreviewPix: (Installment) -> Unit,
    onMarkPaid: (Installment) -> Unit
) {
    val clipboard = LocalClipboardManager.current

    FintechCard(onClick = onToggleExpand) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(loan.borrowerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(loan.borrowerEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LoanStatusBadge(loan.statusEnum)
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Valor solicitado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(LoanCalculator.formatBrl(loan.principalAmount), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${loan.installmentsCount}x de ${LoanCalculator.formatBrl(loan.installmentAmount)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Total ${LoanCalculator.formatBrl(loan.totalPayable)} (${LoanCalculator.formatPercent(loan.interestRateMonthly)} a.m.)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Chave Pix do cliente (${loan.borrowerPixKeyType})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(loan.borrowerPixKey, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Medium)
                    }
                    TextButton(
                        onClick = { clipboard.setText(AnnotatedString(loan.borrowerPixKey)) }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar chave Pix", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copiar")
                    }
                }
            }

            if (loan.statusEnum == LoanStatus.PENDING) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onOpenReject,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_reject_loan_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Recusar")
                    }
                    Button(
                        onClick = onOpenApprove,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PixTeal500, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("admin_approve_loan_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Aprovar e gerar Pix")
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Pagas: ${loan.paidInstallments}/${loan.installmentsCount} • ${LoanCalculator.formatBrl(loan.totalPaid)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isExpanded) "Ocultar" else "Parcelas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Icon(if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded && loan.statusEnum != LoanStatus.PENDING) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider()
                    when (installmentsState) {
                        is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        is UiState.Error -> ErrorBanner(installmentsState.message)
                        is UiState.Success -> {
                            installmentsState.data.forEach { inst ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("P${inst.number}/${inst.totalCount}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                InstallmentStatusBadge(inst.statusEnum)
                                            }
                                            Text(
                                                "${LoanCalculator.formatDate(inst.dueDateMillis)} • ${LoanCalculator.formatBrl(inst.amount)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(onClick = { onPreviewPix(inst) }) {
                                                Icon(Icons.Rounded.QrCode2, contentDescription = "Ver QR Pix", modifier = Modifier.size(18.dp))
                                            }
                                            if (inst.statusEnum != InstallmentStatus.PAID) {
                                                TextButton(
                                                    onClick = { onMarkPaid(inst) },
                                                    colors = ButtonDefaults.textButtonColors(contentColor = StatusSuccess)
                                                ) {
                                                    Text("Baixar")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApproveLoanDialog(
    loan: Loan,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var txId by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Pix, contentDescription = null, tint = PixTeal500)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Aprovar e gerar cobrança Pix")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Cliente: ${loan.borrowerName}\nValor líquido: ${LoanCalculator.formatBrl(loan.principalAmount)}\nPix destino: ${loan.borrowerPixKeyType} • ${loan.borrowerPixKey}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Ao aprovar, serão geradas ${loan.installmentsCount} parcelas com códigos BR Code Pix (Copia e Cola + QR Code).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = txId,
                    onValueChange = { txId = it.take(64) },
                    label = { Text("ID/Comprovante da transferência (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Observação do contrato (opcional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(txId, notes) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = PixTeal500)
            ) {
                Text("Aprovar agora")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun RejectLoanDialog(
    loan: Loan,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recusar solicitação?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Solicitação de ${loan.borrowerName} no valor de ${LoanCalculator.formatBrl(loan.principalAmount)}.")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text("Motivo da recusa") },
                    placeholder = { Text("Ex.: Renda incompatível ou chave Pix divergente") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = StatusError)
            ) {
                Text("Recusar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Voltar") }
        }
    )
}
