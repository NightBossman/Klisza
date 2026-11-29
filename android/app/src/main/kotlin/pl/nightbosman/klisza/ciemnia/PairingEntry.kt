package pl.nightbosman.klisza.ciemnia

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import pl.nightbosman.klisza.MainActivity

class PairingEntry : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.pairingLink()?.let { link ->
            startActivity(Intent(Intent.ACTION_VIEW, link, this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        finish()
    }
}

internal fun Intent.pairingLink() =
    data?.takeIf { action == Intent.ACTION_VIEW && it.scheme == "ciemnia" && it.host == "pair" }
