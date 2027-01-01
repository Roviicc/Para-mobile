package ph.para.app.usage

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.SwitchBox
import ph.para.app.design.textStyle

/** TODO: "https://para.ph/privacy", once the website has that page. Null until then hides its row. */
private val PRIVACY_POLICY: String? = null

/**
 * Turns the usage counts off and on, with the privacy policy a tap away.
 *
 * @param privacyPolicy where it is. Null for none, and no row that leads to it.
 */
@Composable
internal fun UsageSwitchBox(
    isOn: Boolean,
    onTurn: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    privacyPolicy: String? = PRIVACY_POLICY,
) {
    SwitchBox(
        stringResource(R.string.usage_counts),
        isOn,
        onToggle = { onTurn(!isOn) },
        modifier,
        why = stringResource(R.string.usage_counts_why),
        below = { privacyPolicy?.let { PrivacyPolicyRow(it) } },
    )
}

@Composable
private fun PrivacyPolicyRow(address: String) {
    val browser = LocalUriHandler.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { browser.open(address) }
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ParaText(
            stringResource(R.string.privacy_policy),
            Modifier.weight(1f),
            textStyle(ParaTextSizes.sm, FontWeight.Medium),
        )
        Icon(R.drawable.ic_chevron_right, 20.dp, ParaColors.textPrimary)
    }
}

private fun UriHandler.open(address: String) {
    try {
        openUri(address)
    } catch (missing: IllegalArgumentException) {
        Log.w("PrivacyPolicy", "The phone has no browser to open it", missing)
    }
}
