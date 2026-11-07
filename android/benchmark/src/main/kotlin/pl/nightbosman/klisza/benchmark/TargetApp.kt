package pl.nightbosman.klisza.benchmark

import androidx.test.platform.app.InstrumentationRegistry

internal fun targetAppId(): String =
    requireNotNull(InstrumentationRegistry.getArguments().getString("targetAppId")).also {
        check(it == "pl.nightbosman.klisza.benchmark") {
            "Device tests must only target the isolated benchmark application; received $it."
        }
    }
