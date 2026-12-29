package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.PixKeyType
import com.example.core.PixKeyValidation
import com.example.core.PixPayloadBuilder
import com.example.data.MerchantSettings
import com.example.data.security.PinSecurityState
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoContainer

@Composable
fun SettingsScreen(
    settings: MerchantSettings,
    pinSecurityState: PinSecurityState,
    onSaveSettings: ((MerchantSettings) -> MerchantSettings) -> Unit,
    onSetupPin: () -> Unit,
    onChangePin: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Merchant Pix State
    var merchantName by remember(settings.merchantName) { mutableStateOf(settings.merchantName) }
    var merchantCity by remember(settings.merchantCity) { mutableStateOf(settings.merchantCity) }
    var pixKeyType by remember(settings.pixKeyType) { mutableStateOf(settings.pixKeyType) }
    var pixKey by remember(settings.pixKey) { mutableStateOf(settings.pixKey) }

    // Bank Destination State
    var bankName by remember(settings.bankName) { mutableStateOf(settings.bankName) }
    var bankAgency by remember(settings.bankAgency) { mutableStateOf(settings.bankAgency) }
    var bankAccount by remember(settings.bankAccount) { mutableStateOf(settings.bankAccount) }
    var bankAccountType by remember(settings.bankAccountType) { mutableStateOf(settings.bankAccountType) }
    var bankHolder by remember(settings.bankHolder) { mutableStateOf(settings.bankHolder) }
    var bankPixKeyType by remember(settings.bankPixKeyType) { mutableStateOf(settings.bankPixKeyType) }
    var bankPixKey by remember(settings.bankPixKey) { mutableStateOf(settings.bankPixKey) }

    // Fees State
    var debitFeeText by remember(settings.debitFeeBps) {
        mutableStateOf(String.format("%.2f", settings.debitFeeBps / 100.0))
    }
    var creditFeeText by remember(settings.creditSpotFeeBps) {
        mutableStateOf(String.format("%.2f", settings.creditSpotFeeBps / 100.0))
    }
    var creditStepText by remember(settings.creditInstallmentStepBps) {
        mutableStateOf(String.format("%.2f", settings.creditInstallmentStepBps / 100.0))
    }

    val pixValidation = remember(pixKeyType, pixKey) {
        if (pixKey.isBlank()) null else PixPayloadBuilder.validateAndNormalizeKey(pixKeyType, pixKey)
    }
    val bankPixValidation = remember(bankPixKeyType, bankPixKey) {
        if (bankPixKey.isBlank()) null else PixPayloadBuilder.validateAndNormalizeKey(bankPixKeyType, bankPixKey)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Ajustes",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Chave Pix real, conta bancária, taxas e PIN",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section 1: Pix Real Recebimento
        item {
            SettingsCard(
                icon = Icons.Rounded.QrCode2,
                title = "Chave Pix de Recebimento"
            ) {
                Text(
                    text = "Tipo da chave",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixKeyType.entries.forEach { type ->
                        FilterChip(
                            selected = pixKeyType == type,
                            onClick = { pixKeyType = type },
                            label = { Text(type.label) },
                            modifier = Modifier.testTag("pix_type_${type.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = pixKey,
                    onValueChange = { pixKey = it },
                    label = { Text("Sua chave Pix (${pixKeyType.label})") },
                    placeholder = { Text(pixKeyType.hint) },
                    isError = pixValidation is PixKeyValidation.Invalid,
                    supportingText = {
                        when (pixValidation) {
                            is PixKeyValidation.Invalid -> Text(pixValidation.message, color = CoralError)
                            is PixKeyValidation.Valid -> Text("Chave válida para QR Code do Banco Central!", color = EmeraldPrimary)
                            null -> Text("Use sua chave real para receber direto no seu banco.")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_pix_key_input")
                )

                OutlinedTextField(
                    value = merchantName,
                    onValueChange = { merchantName = it.take(25) },
                    label = { Text("Nome do recebedor / loja (máx. 25)") },
                    placeholder = { Text("EX: CAFE DA PRACA") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_merchant_name_input")
                )

                OutlinedTextField(
                    value = merchantCity,
                    onValueChange = { merchantCity = it.take(15) },
                    label = { Text("Cidade (máx. 15)") },
                    placeholder = { Text("SAO PAULO") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_merchant_city_input")
                )

                Button(
                    onClick = {
                        if (pixKey.isNotBlank() && pixValidation is PixKeyValidation.Invalid) {
                            onMessage(pixValidation.message)
                            return@Button
                        }
                        onSaveSettings {
                            it.copy(
                                merchantName = merchantName.trim(),
                                merchantCity = merchantCity.trim().ifBlank { "SAO PAULO" },
                                pixKeyType = pixKeyType,
                                pixKey = pixKey.trim()
                            )
                        }
                        onMessage("Chave Pix salva com sucesso!")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_pix_settings_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Salvar dados Pix")
                }
            }
        }

        // Section 2: Security & PIN
        item {
            SettingsCard(
                icon = Icons.Rounded.Shield,
                title = "Segurança & PIN Bancário"
            ) {
                Surface(
                    color = if (pinSecurityState.isPinConfigured) EmeraldSoft else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (pinSecurityState.isPinConfigured) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (pinSecurityState.isPinConfigured) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (pinSecurityState.isPinConfigured) "PIN bancário ativo" else "Nenhum PIN criado ainda",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Protegido com hash PBKDF2-SHA256 e bloqueio após 5 tentativas incorretas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (pinSecurityState.isPinConfigured) {
                    OutlinedButton(
                        onClick = onChangePin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("change_pin_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Alterar PIN bancário")
                    }
                } else {
                    Button(
                        onClick = onSetupPin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("create_pin_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Criar PIN de segurança")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSaveSettings { it.copy(requirePinForRefund = !it.requirePinForRefund) }
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Exigir PIN para estornar vendas", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Evita cancelamentos acidentais no caixa.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.requirePinForRefund,
                        onCheckedChange = { checked ->
                            onSaveSettings { it.copy(requirePinForRefund = checked) }
                        }
                    )
                }
            }
        }

        // Section 3: Bank Account Destination
        item {
            SettingsCard(
                icon = Icons.Rounded.AccountBalance,
                title = "Conta Bancária de Repasse"
            ) {
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it.take(40) },
                    label = { Text("Banco") },
                    placeholder = { Text("Ex.: Nubank, Banco do Brasil, Itaú...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_bank_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = bankAgency,
                        onValueChange = { bankAgency = it.take(10) },
                        label = { Text("Agência") },
                        placeholder = { Text("0001") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bankAccount,
                        onValueChange = { bankAccount = it.take(20) },
                        label = { Text("Conta com dígito") },
                        placeholder = { Text("123456-7") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Conta Corrente", "Poupança", "Pagamento").forEach { type ->
                        FilterChip(
                            selected = bankAccountType == type,
                            onClick = { bankAccountType = type },
                            label = { Text(type, maxLines = 1) }
                        )
                    }
                }
                OutlinedTextField(
                    value = bankHolder,
                    onValueChange = { bankHolder = it.take(40) },
                    label = { Text("Titular da conta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Chave Pix de destino (opcional — gera QR Code de repasse)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixKeyType.entries.forEach { type ->
                        FilterChip(
                            selected = bankPixKeyType == type,
                            onClick = { bankPixKeyType = type },
                            label = { Text(type.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = bankPixKey,
                    onValueChange = { bankPixKey = it },
                    label = { Text("Chave Pix de repasse (${bankPixKeyType.label})") },
                    placeholder = { Text(bankPixKeyType.hint) },
                    isError = bankPixValidation is PixKeyValidation.Invalid,
                    supportingText = {
                        if (bankPixValidation is PixKeyValidation.Invalid) {
                            Text(bankPixValidation.message, color = CoralError)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (bankPixKey.isNotBlank() && bankPixValidation is PixKeyValidation.Invalid) {
                            onMessage(bankPixValidation.message)
                            return@Button
                        }
                        onSaveSettings {
                            it.copy(
                                bankName = bankName.trim(),
                                bankAgency = bankAgency.trim(),
                                bankAccount = bankAccount.trim(),
                                bankAccountType = bankAccountType,
                                bankHolder = bankHolder.trim(),
                                bankPixKeyType = bankPixKeyType,
                                bankPixKey = bankPixKey.trim()
                            )
                        }
                        onMessage("Conta de destino salva!")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_bank_settings_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Salvar conta bancária")
                }
            }
        }

        // Section 4: Card Fees Estimate
        item {
            SettingsCard(
                icon = Icons.Rounded.Percent,
                title = "Taxas de Cartão (Estimativa)"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = debitFeeText,
                        onValueChange = { debitFeeText = it.take(6) },
                        label = { Text("Débito %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = creditFeeText,
                        onValueChange = { creditFeeText = it.take(6) },
                        label = { Text("Créd. 1x %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = creditStepText,
                        onValueChange = { creditStepText = it.take(6) },
                        label = { Text("+Parcela %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "Pix não possui taxa neste terminal. Ex.: Crédito 3x = ${Formatters.formatPercent(settings.feeBpsForCredit(3))}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        val deb = Formatters.parsePercentToBps(debitFeeText)
                        val cred = Formatters.parsePercentToBps(creditFeeText)
                        val step = Formatters.parsePercentToBps(creditStepText)
                        if (deb == null || cred == null || step == null) {
                            onMessage("Informe percentuais válidos entre 0% e 50%.")
                            return@OutlinedButton
                        }
                        onSaveSettings {
                            it.copy(
                                debitFeeBps = deb,
                                creditSpotFeeBps = cred,
                                creditInstallmentStepBps = step
                            )
                        }
                        onMessage("Taxas atualizadas!")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Atualizar taxas")
                }
            }
        }

        // Honest Integration Info
        item {
            Surface(
                color = InfoContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = InfoBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "O QR Code Pix segue o padrão oficial EMVCo / CRC16 do Banco Central e funciona em qualquer app de banco. Os dados de vendas, saldo e PIN ficam salvos somente neste aparelho. Para baixa automática via webhook, TED/Pix automático ou leitura EMV de cartão, conecte uma credenciadora (PSP).",
                        style = MaterialTheme.typography.bodySmall,
                        color = InfoBlue
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
private fun SettingsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
            content()
        }
    }
}
