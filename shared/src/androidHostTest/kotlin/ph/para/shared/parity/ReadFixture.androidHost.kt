package ph.para.shared.parity

import java.io.File

internal actual fun readFixture(name: String): String =
    File(checkNotNull(System.getProperty("para.parityFixtures")), name).readText()
