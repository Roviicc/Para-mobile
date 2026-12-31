package ph.para.app.spike

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import io.ktor.client.plugins.ResponseException
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
import ph.para.app.R

internal const val SPIKE_LOG_TAG = "ParaMapSpike"

private sealed interface SpikeState {
    data object Loading : SpikeState

    data object Failed : SpikeState

    data object Empty : SpikeState

    data class Ready(
        val routes: SpikeRoutes,
    ) : SpikeState
}

/** Throwaway: Para's tiles with every published route on them. No design in it. */
@Composable
fun MapSpikeScreen(modifier: Modifier = Modifier) {
    val state by produceState<SpikeState>(SpikeState.Loading) { value = loadSpikeState() }

    Box(modifier.fillMaxSize().background(Color.White)) {
        when (val current = state) {
            SpikeState.Loading -> {
                SpikeMessage(stringResource(R.string.spike_loading))
            }

            SpikeState.Failed -> {
                SpikeMessage(stringResource(R.string.spike_failed))
            }

            SpikeState.Empty -> {
                SpikeMessage(stringResource(R.string.spike_empty))
            }

            is SpikeState.Ready -> {
                SpikeMap(current.routes, Modifier.fillMaxSize())
                BasicText(
                    text = stringResource(R.string.spike_credits),
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .background(Color.White),
                )
            }
        }
    }
}

@Composable
private fun SpikeMessage(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        BasicText(text)
    }
}

private suspend fun loadSpikeState(): SpikeState =
    try {
        fetchSpikeRoutes()?.let(SpikeState::Ready) ?: SpikeState.Empty
    } catch (e: IOException) {
        failed(e)
    } catch (e: ResponseException) {
        failed(e)
    } catch (e: SerializationException) {
        failed(e)
    }

private fun failed(cause: Exception): SpikeState {
    Log.w(SPIKE_LOG_TAG, "The published map did not load", cause)
    return SpikeState.Failed
}
