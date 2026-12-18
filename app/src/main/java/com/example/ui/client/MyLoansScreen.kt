package com.example.ui.client

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pix
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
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
import com.example.ui.theme.PixTeal500
import com.example.ui.theme.StatusError

@Composable
fun MyLoansScreen(
    loansState: UiState<List<Loan>>,
    selectedLoanId: String?,
    installmentsState: UiState<List<Installment>>,
    pixConfig: PixConfig,
    isBusy: Boolean,
    onSelectLoan: (String?) -> Unit,
    onGoToSimulator: () -> Unit,
    onCancelLoan: (String) -> Unit,
    onNotifyPixPaid: (Installment, String, () -> Unit) -> Unit
) {
    var activePixInstallment by remember { mutableStateOf<Installment?>(null) }
    var loanToCancel by remember { mutableStateOf<Loan?>(null) }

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
            Column(modifier = Modifier.padding(16.dp)) {
                ErrorBanner(loansState.message)
            }
        }
        is UiState.Success -> {
            val loans = loansState.data
            if (loans.isEmpty()) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
                    EmptyLoansView(
                        title = "Você ainda não tem contratos",
                        subtitle = "Simule seu empréstimo com taxas claras e acompanhe todas as parcelas via Pix aqui.",
                        actionLabel = "Simular empréstimo",
                        onAction = onGoToSimulator
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = loans, key = { it.id }) { loan ->
                        val isExpanded = selectedLoanId == loan.id
                        val progress = if (loan.installmentsCount > 0L) {
                            (loan.paidInstallments.toFloat() / loan.installmentsCount.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        FintechCard(
                            onClick = { onSelectLoan(if (isExpanded) null else loan.id) }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = LoanCalculator.formatBrl(loan.principalAmount),
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = loan.purpose,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LoanStatusBadge(loan.statusEnum)
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MiniStat("Parcela", "${loan.installmentsCount}x ${LoanCalculator.formatBrl(loan.installmentAmount)}")
                                    MiniStat("Taxa", "${LoanCalculator.formatPercent(loan.interestRateMonthly)} a.m.")
                                    MiniStat("CET", "${LoanCalculator.formatPercent(loan.cetAnnualPercent)} a.a.")
                                }

                                if (loan.statusEnum == LoanStatus.ACTIVE || loan.statusEnum == LoanStatus.PAID_OFF) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(100.dp)),
                                        color = PixTeal500,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${loan.paidInstallments}/${loan.installmentsCount} pagas",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Pago: ${LoanCalculator.formatBrl(loan.totalPaid)} / ${LoanCalculator.formatBrl(loan.totalPayable)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                if (loan.adminNotes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Nota: ${loan.adminNotes}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (loan.statusEnum == LoanStatus.PENDING) {
                                        TextButton(
                                            onClick = { loanToCancel = loan },
                                            colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                                        ) {
                                            Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Cancelar")
                                        }
                                    } else {
                                        Text(
                                            text = "Pix: ${loan.borrowerPixKeyType} • ${loan.borrowerPixKey.take(18)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (isExpanded) "Ocultar parcelas" else "Ver parcelas",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(modifier = Modifier.padding(top = 10.dp)) {
                                        HorizontalDivider()
                                        Spacer(modifier = Modifier.height(10.dp))

                                        if (loan.statusEnum == LoanStatus.PENDING) {
                                            Text(
                                                text = "Assim que o administrador aprovar e liberar o Pix, as parcelas com QR Code aparecerão aqui.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else when (installmentsState) {
                                            is UiState.Loading -> {
                                                CircularProgressIndicator(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .align(Alignment.CenterHorizontally),
                                                    strokeWidth = 2.dp
                                                )
                                            }
                                            is UiState.Error -> ErrorBanner(installmentsState.message)
                                            is UiState.Success -> {
                                                val list = installmentsState.data
                                                if (list.isEmpty()) {
                                                    Text(
                                                        "Nenhuma parcela gerada para este contrato.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                } else {
                                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                        list.forEach { inst ->
                                                            InstallmentRow(
                                                                installment = inst,
                                                                onOpenPix = { activePixInstallment = inst }
                                                            )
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
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }

    activePixInstallment?.let { inst ->
        PixPaymentDialog(
            installment = inst,
            companyName = pixConfig.companyName,
            isBusy = isBusy,
            onDismiss = { activePixInstallment = null },
            onNotifyPaid = { ref ->
                onNotifyPixPaid(inst, ref) {
                    activePixInstallment = null
                }
            }
        )
    }

    loanToCancel?.let { loan ->
        AlertDialog(
            onDismissRequest = { loanToCancel = null },
            title = { Text("Cancelar solicitação?") },
            text = { Text("Deseja cancelar sua solicitação de ${LoanCalculator.formatBrl(loan.principalAmount)}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelLoan(loan.id)
                        loanToCancel = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) {
                    Text("Cancelar pedido")
                }
            },
            dismissButton = {
                TextButton(onClick = { loanToCancel = null }) { Text("Voltar") }
            }
        )
    }
}

@Composable
private fun InstallmentRow(
    installment: Installment,
    onOpenPix: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Parcela ${installment.number}/${installment.totalCount}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    InstallmentStatusBadge(installment.statusEnum)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Vence ${LoanCalculator.formatDate(installment.dueDateMillis)} • ${LoanCalculator.formatBrl(installment.amount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (installment.statusEnum == InstallmentStatus.PAID) {
                Icon(
                    imageVector = Icons.Rounded.Pix,
                    contentDescription = "Paga",
                    tint = PixTeal500,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                OutlinedButton(
                    onClick = onOpenPix,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("pay_pix_installment_${installment.number}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (installment.statusEnum == InstallmentStatus.AWAITING_CONFIRMATION) "Ver Pix" else "Pagar",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
