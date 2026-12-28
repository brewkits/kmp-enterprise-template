package com.kmp.base.miniapp.splitbill

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.common.money.parseOrNull
import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppBridge
import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.ui.theme.AppTheme
import org.koin.compose.koinInject

private val TIPS = listOf(0, 10, 15, 20)
private const val MIN_PEOPLE = 2
private const val MAX_PEOPLE = 12

/**
 * Splits a bill between friends, to the cent. It needs no permission and reads only the
 * currency the host shares through the bridge: a mini-app sees what it is given, nothing else.
 */
class SplitBillMiniApp : MiniApp {
    override val manifest = MiniAppManifest(
        id = "splitbill",
        name = "Split the bill",
        version = "1.0.0",
        entryDeepLink = "kmpbase://miniapp/splitbill",
        requiredPermissions = emptyList(),
        // Demo signature: accepted by debug, non-production builds only (MiniAppSignatureVerifier).
        signature = "valid_sig_splitbill",
    )

    override var scope: org.koin.core.scope.Scope? = null

    override fun onCreate() = Unit

    override fun onStart() = Unit

    override fun onStop() = Unit

    @Composable
    override fun Content(params: Map<String, String>) {
        val bridge = koinInject<MiniAppBridge>()
        val preferences by bridge.getPublicPreferences().collectAsState(initial = emptyMap())
        SplitBillContent(currency = preferences["currency"]?.let(Currency::of) ?: Currency.USD)
    }
}

@Composable
internal fun SplitBillContent(currency: Currency) {
    var billText by remember { mutableStateOf("") }
    var tip by remember { mutableIntStateOf(TIPS[1]) }
    var people by remember { mutableIntStateOf(MIN_PEOPLE) }
    val result = Money.parseOrNull(billText, currency)?.let { split(it, tip, people) }

    Column(
        Modifier.fillMaxSize().background(AppTheme.colors.backgroundPrimary).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Split the bill", style = AppTheme.typography.h2, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = billText,
            onValueChange = { billText = it },
            label = { Text("Bill ($currency)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("bill"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TIPS.forEach { percent ->
                FilterChip(selected = tip == percent, onClick = { tip = percent }, label = { Text("$percent%") })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { if (people > MIN_PEOPLE) people-- }) { Text("−") }
            Text("$people people", style = AppTheme.typography.h3, modifier = Modifier.padding(top = 8.dp))
            OutlinedButton(onClick = { if (people < MAX_PEOPLE) people++ }) { Text("+") }
        }
        result?.let { ResultCard(it) }
    }
}

@Composable
private fun ResultCard(result: Split) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppTheme.colors.backgroundSecondary)
            .padding(18.dp),
    ) {
        Text("Each pays", style = AppTheme.typography.caption, color = AppTheme.colors.textTertiary)
        Text(result.share.format(), style = AppTheme.typography.h1, fontWeight = FontWeight.ExtraBold)
        Text("Total with tip: ${result.total.format()}", style = AppTheme.typography.body)
        if (result.extraMinor > 0) {
            val oneMore = Money(1, result.share.currency)
            Text(
                "${result.extraMinor} of you pay ${oneMore.format()} more, so it adds up exactly.",
                style = AppTheme.typography.caption,
                color = AppTheme.colors.textTertiary,
            )
        }
    }
}
