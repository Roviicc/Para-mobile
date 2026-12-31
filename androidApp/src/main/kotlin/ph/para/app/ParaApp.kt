package ph.para.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ph.para.app.spike.MapSpikeScreen

/** Shows the map spike until the owner's Figma gives the app a screen. */
@Composable
fun ParaApp(modifier: Modifier = Modifier) {
    MapSpikeScreen(modifier)
}
