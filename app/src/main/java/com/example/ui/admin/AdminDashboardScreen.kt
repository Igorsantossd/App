package com.example.ui.admin

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Pix
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Loan
import com.example.data.model.LoanStatus
import com.example.data.model.PixConfig
import com.example.data.model.PixPayment
import com.example.data.model.PixPaymentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.domain.LoanCalculator
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FintechCard
import com.example.ui.components.HeroGradientCard
import com.example.ui.components.KpiTile
import com.example.ui.components.LoanStatusBadge
import com.example.ui.theme.Emerald950
import com.example.ui.theme.PixMint300
import com.example.ui.theme.PixTeal500
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun AdminDashboardScreen(
    loansState: UiState<List<Loan>>,
    pixPaymentsState: UiState<List<PixPayment>>,
    clientsState: UiState<List<UserProfile>>,
    pixConfig: PixConfig,
    onOpenLoansQueue: () -> Unit,
    onOpenPixQueue: () -> Unit,
    onOpenClients: () -> Unit
) {
    val loans = (loansState as? UiState.Success)?.data.orEmpty()
    val payments = (pixPaymentsState as? UiState.Success)?.data.orEmpty()
    val clients = (clientsState as? UiState.Success)?.data.orEmpty()

    val activeLoans = loans.filter { it.statusEnum == LoanStatus.ACTIVE }
    val pendingLoans = loans.filter { it.statusEnum == LoanStatus.PENDING }
    val paidOffLoans = loans.filter { it.statusEnum == LoanStatus.PAID_OFF }
    val rejectedLoans = loans.filter { it.statusEnum == LoanStatus.REJECTED }
    val pendingPix = payments.filter { it.statusEnum == PixPaymentStatus.AWAITING_CONFIRMATION }

    val portfolioDisbursed = (activeLoans + paidOffLoans).sumOf { it.principalAmount }
    val totalReceivable = activeLoans.sumOf { (it.totalPayable - it.totalPaid).coerceAtLeast(0.0) }
    val totalCollected = (activeLoans + paidOffLoans).sumOf { it.totalPaid }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (loansState is UiState.Error) {
            item { ErrorBanner(loansState.message) }
        }

        // Executive Portfolio Hero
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
                                text = "Painel Executivo",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = pixConfig.companyName,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.62f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = PixMint300.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Taxa ${LoanCalculator.formatPercent(pixConfig.defaultMonthlyRate)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PixMint300,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "A receber da carteira ativa",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                    Text(
                        text = LoanCalculator.formatBrl(totalReceivable),
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Liberado total", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                            Text(LoanCalculator.formatBrl(portfolioDisbursed), style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Recebido (Pix)", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                            Text(LoanCalculator.formatBrl(totalCollected), style = MaterialTheme.typography.titleSmall, color = PixMint300, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // KPI Grid 2x2
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiTile(
                        title = "Em análise",
                        value = pendingLoans.size.toString(),
                        subtitle = LoanCalculator.formatBrl(pendingLoans.sumOf { it.principalAmount }),
                        icon = Icons.Rounded.HourglassTop,
                        accent = StatusWarning,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        title = "Pix a conciliar",
                        value = pendingPix.size.toString(),
                        subtitle = LoanCalculator.formatBrl(pendingPix.sumOf { it.amount }),
                        icon = Icons.Rounded.Pix,
                        accent = PixTeal500,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiTile(
                        title = "Contratos ativos",
                        value = activeLoans.size.toString(),
                        subtitle = "${paidOffLoans.size} quitados",
                        icon = Icons.Rounded.TrendingUp,
                        accent = StatusInfo,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        title = "Clientes",
                        value = clients.size.toString(),
                        subtitle = "Cadastrados",
                        icon = Icons.Rounded.Group,
                        accent = StatusSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Contract Status Distribution Bar Chart (Native Compose Canvas)
        item {
            FintechCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Distribuição dos contratos", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(14.dp))
                    PortfolioDistributionChart(
                        pending = pendingLoans.size,
                        active = activeLoans.size,
                        paidOff = paidOffLoans.size,
                        rejected = rejectedLoans.size
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LegendDot("Análise (${pendingLoans.size})", StatusWarning)
                        LegendDot("Ativos (${activeLoans.size})", StatusInfo)
                        LegendDot("Quitados (${paidOffLoans.size})", StatusSuccess)
                        LegendDot("Recus. (${rejectedLoans.size})", StatusError)
                    }
                }
            }
        }

        // Priority Action Banners
        if (pendingPix.isNotEmpty()) {
            item {
                Button(
                    onClick = onOpenPixQueue,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PixTeal500, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Icon(Icons.Rounded.Pix, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Conciliar ${pendingPix.size} pagamento(s) Pix agora", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (pendingLoans.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Solicitações pendentes", style = MaterialTheme.typography.titleLarge)
                    Surface(
                        onClick = onOpenLoansQueue,
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            "Analisar todas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            items(items = pendingLoans.take(4), key = { it.id }) { loan ->
                FintechCard(onClick = onOpenLoansQueue) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(loan.borrowerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${LoanCalculator.formatBrl(loan.principalAmount)} • ${loan.installmentsCount}x de ${LoanCalculator.formatBrl(loan.installmentAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LoanStatusBadge(loan.statusEnum)
                    }
                }
            }
        } else if (loans.isEmpty()) {
            item {
                FintechCard(onClick = onOpenClients) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Operação pronta para iniciar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Configure sua chave Pix e taxas na aba Pix. Novas solicitações aparecerão aqui em tempo real.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun PortfolioDistributionChart(
    pending: Int,
    active: Int,
    paidOff: Int,
    rejected: Int
) {
    val total = (pending + active + paidOff + rejected).coerceAtLeast(1).toFloat()
    val emptyTrack = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
    ) {
        val w = size.width
        val h = size.height
        if (pending + active + paidOff + rejected == 0) {
            drawRoundRect(
                color = emptyTrack,
                cornerRadius = CornerRadius(h / 2f, h / 2f),
                size = Size(w, h)
            )
            return@Canvas
        }
        val segments = listOf(
            pending to StatusWarning,
            active to StatusInfo,
            paidOff to StatusSuccess,
            rejected to StatusError
        )
        var x = 0f
        segments.forEach { (count, color) ->
            if (count > 0) {
                val segW = (count / total) * w
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, 0f),
                    size = Size((segW - 3f).coerceAtLeast(6f), h),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                x += segW
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(8.dp)) {
            drawCircle(color = color)
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
