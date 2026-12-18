package com.example.ui.client

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Pix
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Loan
import com.example.data.model.LoanStatus
import com.example.data.model.PixConfig
import com.example.data.model.PixPayment
import com.example.data.model.PixPaymentDirection
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.domain.LoanCalculator
import com.example.ui.components.EmptyLoansView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FintechCard
import com.example.ui.components.HeroGradientCard
import com.example.ui.components.LoanStatusBadge
import com.example.ui.components.PixPaymentStatusBadge
import com.example.ui.theme.Emerald950
import com.example.ui.theme.PixMint300
import com.example.ui.theme.PixTeal500
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess

@Composable
fun ClientHomeScreen(
    profileState: UiState<UserProfile?>,
    loansState: UiState<List<Loan>>,
    pixPaymentsState: UiState<List<PixPayment>>,
    pixConfig: PixConfig,
    onGoToSimulator: () -> Unit,
    onGoToLoans: (String?) -> Unit,
    onGoToProfile: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val loans = (loansState as? UiState.Success)?.data.orEmpty()
    val payments = (pixPaymentsState as? UiState.Success)?.data.orEmpty()

    val creditLimit = profile?.creditLimit ?: 5000.0
    val committed = loans
        .filter { it.statusEnum == LoanStatus.ACTIVE || it.statusEnum == LoanStatus.PENDING || it.statusEnum == LoanStatus.APPROVED }
        .sumOf { (it.totalPayable - it.totalPaid).coerceAtLeast(0.0).coerceAtMost(it.principalAmount) }
    val availableLimit = (creditLimit - committed).coerceAtLeast(0.0)
    val activeLoans = loans.filter { it.statusEnum == LoanStatus.ACTIVE }
    val pendingLoans = loans.filter { it.statusEnum == LoanStatus.PENDING }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (loansState is UiState.Error) {
            item { ErrorBanner(loansState.message) }
        }

        // Hero Credit Card
        item {
            HeroGradientCard {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Olá, ${profile?.displayName?.substringBefore(" ")?.ifBlank { "Cliente" } ?: "Cliente"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "Limite pré-aprovado",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = PixMint300.copy(alpha = 0.18f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Pix,
                                    contentDescription = null,
                                    tint = PixMint300,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${LoanCalculator.formatPercent(pixConfig.defaultMonthlyRate)} a.m.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PixMint300,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = LoanCalculator.formatBrl(availableLimit),
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Disponível de ${LoanCalculator.formatBrl(creditLimit)} • até ${pixConfig.maxInstallments}x via Pix",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = onGoToSimulator,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PixMint300,
                            contentColor = Emerald950
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("home_simulate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Simular e solicitar empréstimo",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.Calculate,
                    label = "Simular",
                    tint = PixTeal500,
                    onClick = onGoToSimulator,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.ReceiptLong,
                    label = "Contratos",
                    tint = StatusInfo,
                    onClick = { onGoToLoans(null) },
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.Key,
                    label = "Chave Pix",
                    tint = StatusSuccess,
                    onClick = onGoToProfile,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Pix Key Reminder if not set
        if (profile != null && profile.pixKey.isBlank()) {
            item {
                FintechCard(onClick = onGoToProfile) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(PixTeal500.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Pix, contentDescription = null, tint = PixTeal500)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cadastre sua chave Pix",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Receba seus empréstimos aprovados direto na sua conta.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Rounded.ArrowForward,
                            contentDescription = "Ir para perfil",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Active Contracts Summary
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Seus contratos",
                    style = MaterialTheme.typography.titleLarge
                )
                if (loans.isNotEmpty()) {
                    TextButton(onClick = { onGoToLoans(null) }) {
                        Text("Ver todos (${loans.size})")
                    }
                }
            }
        }

        if (loans.isEmpty()) {
            item {
                FintechCard {
                    EmptyLoansView(
                        title = "Nenhum empréstimo ativo",
                        subtitle = "Faça uma simulação sem compromisso e receba via Pix após aprovação.",
                        actionLabel = "Fazer primeira simulação",
                        onAction = onGoToSimulator
                    )
                }
            }
        } else {
            items(
                items = (activeLoans + pendingLoans).ifEmpty { loans }.take(3),
                key = { it.id }
            ) { loan ->
                val progress = if (loan.installmentsCount > 0L) {
                    (loan.paidInstallments.toFloat() / loan.installmentsCount.toFloat()).coerceIn(0f, 1f)
                } else 0f

                FintechCard(onClick = { onGoToLoans(loan.id) }) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = LoanCalculator.formatBrl(loan.principalAmount),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${loan.installmentsCount}x de ${LoanCalculator.formatBrl(loan.installmentAmount)} • ${loan.purpose}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            LoanStatusBadge(loan.statusEnum)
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
                                    text = "${loan.paidInstallments}/${loan.installmentsCount} parcelas pagas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Toque para pagar via Pix",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PixTeal500,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Pix Activity
        if (payments.isNotEmpty()) {
            item {
                Text(
                    text = "Movimentações Pix recentes",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            items(items = payments.take(4), key = { it.id }) { pay ->
                val isCredit = pay.directionEnum == PixPaymentDirection.DISBURSEMENT
                FintechCard {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (isCredit) StatusSuccess else StatusInfo).copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isCredit) Icons.Rounded.AccountBalanceWallet else Icons.Rounded.CreditScore,
                                contentDescription = null,
                                tint = if (isCredit) StatusSuccess else StatusInfo,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isCredit) "Crédito recebido via Pix" else "Parcela ${pay.installmentNumber} • Pix",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "TXID: ${pay.pixTxId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = (if (isCredit) "+ " else "- ") + LoanCalculator.formatBrl(pay.amount),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isCredit) StatusSuccess else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            PixPaymentStatusBadge(pay.statusEnum)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FintechCard(onClick = onClick, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
