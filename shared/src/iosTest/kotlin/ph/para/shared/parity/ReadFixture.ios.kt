package ph.para.shared.parity

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile

@OptIn(ExperimentalForeignApi::class)
internal actual fun readFixture(name: String): String {
    val folder = checkNotNull(NSProcessInfo.processInfo.environment["PARA_PARITY_FIXTURES"])
    return checkNotNull(
        NSString.stringWithContentsOfFile("$folder/$name", NSUTF8StringEncoding, error = null),
    )
}
