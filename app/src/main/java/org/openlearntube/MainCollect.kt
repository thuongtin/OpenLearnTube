package org.openlearntube

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow

/**
 * Collects [this] on the main thread, so a value that Room emits from its query thread is written to
 * snapshot state there, not on the query thread.
 *
 * In the app the composition already runs on the main thread and this changes nothing. Compose UI tests
 * (v1 rules, `UnconfinedTestDispatcher`) resume the collector on whatever thread emitted and then
 * recompose inline on it; a `LazyColumn` composed for the first time there reads `Choreographer` and
 * fails with "The current thread must have a looper!".
 */
@Composable internal fun <T> Flow<T>.collectOnMain(initial:T):State<T> =
    collectAsState(initial,Dispatchers.Main.immediate)
