package app.moyalenta.testing

import app.moyalenta.core.network.NetworkMonitor
import kotlinx.coroutines.flow.MutableStateFlow

class FakeNetwork : NetworkMonitor {
    override val online = MutableStateFlow(true)
}
