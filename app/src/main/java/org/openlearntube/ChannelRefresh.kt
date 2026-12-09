package org.openlearntube

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

/**
 * Keeps channel requests polite: at most [parallel] run at once, and two starts are at least [gapMs] apart.
 * The clock and the pause are injectable so tests do not sleep.
 */
internal class Pacer(
    private val gapMs:Long=1000,
    parallel:Int=2,
    private val now:()->Long={ System.nanoTime()/1_000_000 },
    private val pause:suspend (Long)->Unit={ delay(it) },
) {
    private val slots=Semaphore(parallel)
    private val admission=Mutex()
    private var next=Long.MIN_VALUE

    /** Runs [block] when admitted, or returns null without waiting once [skip] is true. */
    suspend fun <T> run(skip:suspend ()->Boolean={ false },block:suspend ()->T):T? = slots.withPermit {
        val admitted=admission.withLock {
            if(skip()) return@withLock false
            val wait=if(next==Long.MIN_VALUE) 0 else next-now()
            if(wait>0) pause(wait)
            if(skip()) return@withLock false
            next=now()+gapMs
            true
        }
        if(admitted) block() else null
    }
}

/** What happened to one channel during a refresh. */
internal sealed interface ChannelOutcome {
    val id:String
    data class Listed(override val id:String,val page:ChannelPage):ChannelOutcome
    /** The source says this channel cannot be shown; the other channels continue. */
    data class Unavailable(override val id:String):ChannelOutcome
    /** This channel failed for another reason; the other channels continue. */
    data class Failed(override val id:String,val error:Exception):ChannelOutcome
}

/** [stoppedBy] is the denial or network failure that ended the refresh early, if any. */
internal data class RefreshSummary(val attempted:Int,val total:Int,val listed:Int,val unavailable:Int,val failed:Int,val stoppedBy:Exception?)

/**
 * Refreshes [ids] in order through [pacer]. A denial or a network failure stops every channel not yet
 * started, because the next requests would fail the same way and could prolong a source limit.
 * [report] runs once per finished channel, in completion order.
 */
internal suspend fun refreshChannels(
    ids:List<String>,
    pacer:Pacer,
    fetch:suspend (String)->ChannelPage,
    report:suspend (ChannelOutcome)->Unit,
):RefreshSummary = coroutineScope {
    val lock=Mutex()
    var stoppedBy:Exception?=null
    var attempted=0; var listed=0; var unavailable=0; var failed=0
    ids.distinct().map { id ->
        async {
            pacer.run(skip={ lock.withLock { stoppedBy!=null } }) {
                lock.withLock { attempted++ }
                val outcome=try { ChannelOutcome.Listed(id,fetch(id)) }
                catch(e:CancellationException) { throw e }
                catch(e:Exception) {
                    when {
                        e is SourceDenied || SourceFailure.network(e) -> { lock.withLock { if(stoppedBy==null) stoppedBy=e }; null }
                        SourceFailure.unavailable(e) -> ChannelOutcome.Unavailable(id)
                        else -> ChannelOutcome.Failed(id,e)
                    }
                }
                if(outcome!=null) {
                    lock.withLock {
                        when(outcome) {
                            is ChannelOutcome.Listed -> listed++
                            is ChannelOutcome.Unavailable -> unavailable++
                            is ChannelOutcome.Failed -> failed++
                        }
                    }
                    report(outcome)
                }
            }
        }
    }.awaitAll()
    RefreshSummary(attempted,ids.distinct().size,listed,unavailable,failed,stoppedBy)
}
