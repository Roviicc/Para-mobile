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

/** The website's page, which it doesn't have yet: it comes before the app's first release. */
private const val PRIVACY_POLICY = "https://para.ph/privacy"

/** Turns the usage counts off and on, with the privacy policy a tap away. */
@Composable
internal fun UsageSwitchBox(
    isOn: Boolean,
    onTurn: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SwitchBox(
        stringResource(R.string.usage_counts),
        isOn,
        onToggle = { onTurn(!isOn) },
        modifier,
        why = stringResource(R.string.usage_counts_why),
        below = { PrivacyPolicyRow() },
    )
}

@Composable
private fun PrivacyPolicyRow() {
    val browser = LocalUriHandler.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { browser.openPrivacyPolicy() }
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

private fun UriHandler.openPrivacyPolicy() {
    try {
        openUri(PRIVACY_POLICY)
    } catch (missing: IllegalArgumentException) {
        Log.w("PrivacyPolicy", "The phone has no browser to open it", missing)
    }
}
