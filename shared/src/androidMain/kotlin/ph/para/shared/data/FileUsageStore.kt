package ph.para.shared.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** @param file the app's own, in a folder that no backup takes. Nothing else may write it. */
public class FileUsageStore(
    private val file: File,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : UsageStore {
    override suspend fun read(): String? =
        withContext(dispatcher) { file.takeIf { it.exists() }?.readText() }

    override suspend fun write(text: String) {
        withContext(dispatcher) { file.writeWhole(text.toByteArray()) }
    }
}
