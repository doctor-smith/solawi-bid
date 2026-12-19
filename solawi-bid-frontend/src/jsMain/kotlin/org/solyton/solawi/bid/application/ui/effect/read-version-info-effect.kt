package org.solyton.solawi.bid.application.ui.effect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.CancellationException
import org.evoleq.optics.storage.Storage
import org.evoleq.optics.transform.times
import org.solyton.solawi.bid.application.action.readBackendVersionInfo
import org.solyton.solawi.bid.application.data.Application
import org.solyton.solawi.bid.application.data.actions
import org.solyton.solawi.bid.application.data.version.full.frontend
import org.solyton.solawi.bid.application.data.version.getVersionInfo
import org.solyton.solawi.bid.application.data.versionInfo
import org.solyton.solawi.bid.application.ui.component.displaySourceLinks

@Composable
@Suppress("FunctionName")
fun LaunchReadVersionInfoEffect(storage: Storage<Application>) {
    val versions = (storage * versionInfo).read()
    LaunchedEffect(versions.frontend.commit, versions.backend.commit) {
        displaySourceLinks(versions.frontend.commit, versions.backend.commit)
    }
    LaunchedEffect(Unit) {
        (storage * actions).read().emit(readBackendVersionInfo())
    }
    LaunchedEffect(Unit) {
        try {
            (storage * versionInfo * frontend).write(getVersionInfo())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            console.warn("Frontend version unavailable", error.message)
        }
    }
}
