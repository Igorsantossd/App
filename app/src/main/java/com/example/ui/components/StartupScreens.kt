package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Pix
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.theme.Emerald900
import com.example.ui.theme.Emerald950
import com.example.ui.theme.PixMint300

@Composable
fun CrashReportScreen(
    report: String,
    onRetry: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Emerald950)
                .safeDrawingPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Emerald900,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Diagnóstico de Erro • CredPix v${BuildConfig.VERSION_NAME}",
                        color = PixMint300,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Default
                    )
                    Text(
                        text = "O aplicativo fechou na abertura anterior. Copie os detalhes abaixo e envie para corrigirmos rapidamente:",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Default
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = report,
                            color = Color(0xFFFEE2E2),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(report))
                            copied = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PixMint300,
                            contentColor = Emerald950
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("copy_crash_button")
                    ) {
                        Text(
                            text = if (copied) "Erro copiado!" else "Copiar erro",
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Default
                        )
                    }
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("retry_launch_button")
                    ) {
                        Text(
                            text = "Tentar abrir novamente",
                            color = Color.White,
                            fontFamily = FontFamily.Default
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FirebaseConfigMissingScreen(
    detailError: String? = null,
    onOpenLocalTools: () -> Unit
) {
    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Emerald950)
                .safeDrawingPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Emerald900,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pix,
                        contentDescription = null,
                        tint = PixMint300,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "CredPix • Modo Local",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        fontFamily = FontFamily.Default,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Este APK (v${BuildConfig.VERSION_NAME} • build ${BuildConfig.VERSION_CODE}) foi compilado sem o arquivo google-services.json, então o login Google e a sincronização na nuvem estão desativados.",
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Default,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onOpenLocalTools,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PixMint300,
                            contentColor = Emerald950
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("open_local_tools_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Calculate,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Abrir Simulador & Gerador Pix",
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Default
                        )
                    }
                    if (!detailError.isNullOrBlank()) {
                        Text(
                            text = "Detalhe: $detailError",
                            color = Color(0xFFFECACA),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Para ativar login Google, banco na nuvem e área administrativa neste APK do GitHub, adicione os secrets GOOGLE_SERVICES_JSON e DEBUG_KEYSTORE_BASE64 em Settings → Secrets and variables → Actions e gere o APK novamente.",
                        color = PixMint300.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Default,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
