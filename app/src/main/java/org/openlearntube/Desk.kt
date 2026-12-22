package org.openlearntube

import android.app.Application
import android.net.ConnectivityManager
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.room.withTransaction
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import java.io.IOException

data class Selection(val cue:Line,val first:Int,val last:Int,val position:Long,val playing:Boolean) {
    val spans get()=tokens.findAll(cue.text).toList()
    val lo get()=spans[first].range.first
    val hi get()=spans[last].range.last+1
    val term get()=cue.text.substring(lo,hi)
}
internal data class ActiveDownload(val title:String,val kind:String,val progress:Transfer)
internal data class ResumeRequest(val id:String,val position:Long?,val cue:CuePlayback?=null)

private const val LOOKUP_HINT_SEEN="lookupHintSeen"

class Desk internal constructor(
    private val app:Application,
    /** A video-only search; tests that predate channel results pass it instead of [findSource]. */
    private val searchSource:((String)->List<Hit>)? = null,
    private val persistTranscript:suspend (StudyDao,String,Track)->Unit = { dao,id,track -> dao.transcript(id,track) },
    private val resolveSource:((String)->Video)? = null,
    private val persistRetainedVisit:suspend (StudyDao,Lesson)->Unit = { dao,lesson -> dao.visit(lesson) },
    private val loadCaptions:suspend (Video)->Video = YoutubeSource::captions,
    /** Whether Android reports an active network; a source timeout alone does not mean the device is offline. */
    private val hasNetwork:()->Boolean = { app.getSystemService(ConnectivityManager::class.java).activeNetwork!=null },
    private val findSource:(String)->Found = YoutubeSource::find,
    channelSource:ChannelSource = YoutubeChannels,
    /** The image of an upload by video ID; null when the source has none. */
    thumbnailSource:(String)->ByteArray? = YoutubeThumbnails::fetch,
    /** How often and how soon a denied stream link is resolved again on its own. */
    private val linkRefresh:LinkRefreshPolicy = LinkRefreshPolicy(),
    private val lookupSource:suspend (Dictionary,String)->List<Entry>,
):AndroidViewModel(app) {
    constructor(app:Application):this(app,lookupSource={ dictionary,term ->
        withContext(Dispatchers.IO) { dictionary.lookup(term) }
    })
    private val db=StudyDb.get(app)
    val dao=db.dao()
    val downloads=DownloadRepository(app,dao)
    private val _rejectedPackReads=MutableSharedFlow<OfflinePack>(extraBufferCapacity=1)
    internal val rejectedPackReads=_rejectedPackReads.asSharedFlow()

    private suspend fun openExplicitPack(p:OfflinePack):Video =
        try { downloads.open(p) }
        catch(e:CancellationException) { throw e }
        catch(e:Exception) {
            // The full read rejected this exact pack. Do not leave a visible cached Ready state.
            _rejectedPackReads.emit(p)
            throw e
        }
    private val dictionary=Dictionary(app)
    var restoreRunning by mutableStateOf(false); private set
    var restoreStatus by mutableStateOf(""); private set
    internal fun restoreWork(label:String,work:()->LocalRestore.Receipt){
        if(restoreRunning)return
        restoreRunning=true;restoreStatus=""
        viewModelScope.launch {
            try { val r=withContext(Dispatchers.IO){work()};restoreStatus=label+"\n"+r.display() }
            catch(e:CancellationException){throw e}
            catch(e:LocalRestore.Occupied){restoreStatus="Đã từ chối: dữ liệu đích không trống."}
            catch(e:Exception){restoreStatus="Không thể kiểm tra hoặc nhập tài liệu. Dữ liệu học không bị thay thế."}
            finally {restoreRunning=false}
        }
    }
    var page by mutableStateOf("home")
    var query by mutableStateOf("")
    var hits by mutableStateOf(emptyList<Hit>())
    /** Channels listed by the last search, beside its videos. */
    var channelHits by mutableStateOf(emptyList<ChannelHit>()); private set
    private var status by mutableStateOf(Status(""))
    /** Each non-blank status, in order, for the screen reader; a repeat of the same text included. */
    internal val spoken=StatusQueue()
    /** Followed channels and their cached uploads; every request there runs only when the learner asks. */
    internal val channels=ChannelBoard(db.channels(),viewModelScope,channelSource,hasNetwork,spoken::post)
    /** Upload images for the channel lists, kept in the app cache. */
    internal val thumbnails=Thumbnails(ThumbnailStore(java.io.File(app.cacheDir,"thumbnails"),thumbnailSource,hasNetwork))
    /** The status banner text. Every assignment is a new event for screen readers. */
    var message:String
        get()=status.text
        set(value) { status=Status(value); messageSerial++; spoken.post(value) }
    /** True when the banner reports a failure, which the design shows in the error colours. */
    internal val messageIsError get()=status.error
    /** Counts status assignments, so a repeat of the same text starts its own notice timer. */
    internal var messageSerial by mutableIntStateOf(0); private set
    /** Reports a failure: it keeps the banner row in the error colours until the learner closes it. */
    private fun fail(text:String,heading:String?=null) {
        status=Status(text,error=true,heading=heading)
        messageSerial++
        spoken.post(listOfNotNull(heading,text).joinToString(" "))
    }
    internal val failureHeading get()=status.heading
    internal var opening by mutableStateOf<Opening?>(null); private set
    /** The last source request failed for lack of a network route, not because the source refused it. */
    var offline by mutableStateOf(false); private set
    /** The submitted search has run and the source returned nothing for it. */
    var noHits by mutableStateOf(false); private set
    /** A typed search is running, as opposed to opening a video. */
    internal val searching get()=busy && retryRequest?.submittedQuery!=null
    var busy by mutableStateOf(false)
    var video by mutableStateOf<Video?>(null); private set
    private var returnPage:String?=null
    /** The followed channel the "channel" page shows. */
    var channelId by mutableStateOf<String?>(null); private set
    /** The destination the channel page returns to: the page that opened it, the player included. */
    private var channelReturn="channels"
    /** The player's own Back destination, kept while a channel opened from the player is shown. */
    private var playerReturn:String?=null
    /** Whether caption settings were opened from the lesson, which Back then returns to. */
    private var captionsFromLesson=false
    /** The lesson's own Back destination, kept while caption settings opened from it are shown. */
    private var captionsPlayerReturn:String?=null
    private var settingsCaller:Pair<String,String?>?=null
    /** The page Ôn tập returns to: the notebook when it opened review, otherwise Today. */
    private var reviewReturn="home"
    /**
     * A channel link another app shared, waiting for the learner to confirm the follow.
     * Nothing is requested or stored until they do.
     */
    var sharedChannel by mutableStateOf<String?>(null); private set
    fun watch(){if(page!="watch")returnPage=page;page="watch";if(learning)warmDictionary()}
    internal fun navigate(destination:String) {
        if(page==destination)return
        sharedChannel=null
        leaveSourceRoute()
        stopCardSample()
        if(destination!="settings" && destination !in settingsPages) settingsCaller=null
        // Back from a player opened above review pops to that same review, which keeps its own way back.
        val poppingToReview=page=="watch" && returnPage=="review"
        if(destination=="review" && !poppingToReview) reviewReturn=if(page=="vocab") "vocab" else "home"
        if(destination=="watch")watch()
        else { page=destination;returnPage=null }
    }
    /**
     * The strip's way back to the open lesson. A channel the player opened is popped, as Back does, so the
     * player keeps its own Back destination instead of stacking a second player above the channel.
     */
    internal fun returnToPlayer() {
        if(page=="channel" && channelReturn=="watch") back() else navigate("watch")
    }
    /** A card's sentence plays in place on its page, so it must not play on behind the next one. */
    private fun stopCardSample() {
        player?.takeIf { it.cardSample!=null }?.let { it.engine.pause(); it.continuous() }
    }
    /** Opens Settings from a place that needs a key, keeping the way back to it. */
    internal fun openSettings() {
        if(page=="settings")return
        settingsCaller=page to returnPage
        navigate("settings")
    }
    /** Opens caption settings, from Today or from a lesson that needs the model, keeping the way back. */
    internal fun openCaptions() {
        if(page=="captions")return
        captionsFromLesson=page=="watch"
        captionsPlayerReturn=if(page=="watch") returnPage else null
        navigate("captions")
    }
    fun back() {
        val caller=settingsCaller
        if(page=="settings" && caller!=null) {
            leaveSourceRoute()
            page=caller.first; returnPage=caller.second
            settingsCaller=null
            return
        }
        if(page=="captions" && captionsFromLesson) {
            // Back to the lesson that linked here, where captioning can now start.
            leaveSourceRoute()
            page="watch"; returnPage=captionsPlayerReturn
            captionsFromLesson=false; captionsPlayerReturn=null
            return
        }
        if(page=="channel" && channelReturn=="watch") {
            // Back to the lesson that opened the channel, with the player's own Back destination intact.
            leaveSourceRoute()
            page="watch"; returnPage=playerReturn
            return
        }
        navigate(when(page) {
            "watch" -> returnPage ?: "home"
            "channel" -> channelReturn
            "review" -> reviewReturn
            in settingsPages -> "settings"
            else -> "home"
        })
    }
    /**
     * Follows a typed, pasted or shared channel and opens it, unless the learner has moved on meanwhile.
     * Returns false when nothing started: the text is not a channel or another channel task is running.
     */
    internal fun followThenOpen(text:String):Boolean =
        channels.follow(text) { id -> if(page=="channels") openChannel(id) }
    /** Follows the shared channel the learner just confirmed. */
    internal fun followSharedChannel() {
        val text=sharedChannel ?: return
        sharedChannel=null
        followThenOpen(text)
    }
    internal fun dismissSharedChannel() { sharedChannel=null }
    /** Follows a channel already identified on this page and opens it while the page is still shown. */
    internal fun followChannel(id:String,name:String) {
        val from=page
        channels.follow(id,name) { followed -> if(page==from) openChannel(followed) }
    }
    /**
     * Shows the uploads of one followed channel.
     * From a player that a channel page opened, this pops the player instead of stacking another
     * channel page, so the channel keeps its original Back destination and Back never cycles.
     */
    internal fun openChannel(id:String) {
        val playerAboveChannel=page=="watch" && returnPage=="channel"
        if(page!="channel" && !playerAboveChannel) {
            channelReturn=if(page=="watch" || isTopLevel(page)) page else "channels"
            playerReturn=if(page=="watch") returnPage else null
        }
        channelId=id
        navigate("channel")
    }

    private fun leaveSourceRoute() {
        // Retire a pending source open, not the current media session or an offline transfer.
        if(busy || retryRequest!=null || resumeAsk!=null)message=""
        retireLoad()
        // A link refresh still waiting out its backoff would reopen the lesson the learner just left.
        cancelLinkRefresh()
        resumeAsk=null
    }
    /**
     * Study mode: captions under the video, sentence controls and word lookup. A lesson opens in it,
     * as the learner came to study; the switch in the lesson bar turns it off for plain watching.
     */
    var learning by mutableStateOf(true); private set
    private var dictionaryPrepareJob:Job?=null
    fun toggleLearning() {
        learning=!learning
        if(learning) warmDictionary()
    }
    /**
     * The lesson last opened to study or watch. A card's sentence plays in its place without opening a
     * lesson, so the player's source is not this.
     */
    private var lastLesson:String?=null
    private fun studyAgain() {
        if(learning) return
        learning=true
        warmDictionary()
    }
    /** Opens the bundled dictionary ahead of the first lookup in study mode. */
    private fun warmDictionary() {
        if(dictionaryPrepareJob?.isActive==true)return
        dictionaryPrepareJob=viewModelScope.launch(Dispatchers.IO) {
            try { dictionary.prepare() }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) {
                // This is speculative. Lookup still retries and shows the existing error on demand.
            }
        }
    }
    var showVi by mutableStateOf(true); private set
    private val viSync=ViSync()
    /** The learner's own switch for the VI line, which also ends any automatic hiding of it. */
    fun toggleVi() { showVi=!showVi; viSync.chose() }
    // IPA under each word is off by default and comes only from the bundled dictionary.
    var showIpa by mutableStateOf(false)
    internal val wordIpa=mutableStateMapOf<String,String>()
    private val ipaRequested=mutableSetOf<String>()
    internal fun ipaKey(word:String)=word.lowercase(java.util.Locale.ROOT)
    internal fun requestIpa(words:List<String>) {
        val missing=words.map(::ipaKey).distinct().filter { ipaRequested.add(it) }
        if(missing.isEmpty())return
        viewModelScope.launch {
            for(word in missing) {
                val ipa=try { spellingIpa(lookupSource(dictionary,word)) }
                    catch(e:CancellationException) { ipaRequested.remove(word); throw e }
                    catch(_:Exception) { null }
                ipa?.trim()?.trim('/','[',']')?.takeIf { it.isNotBlank() }?.let { wordIpa[word]=it }
            }
        }
    }
    // A saved card names one meaning, so its pronunciation follows that meaning, not the spelling alone.
    internal val cardIpa=mutableStateMapOf<String,String>()
    private val cardIpaRequested=mutableSetOf<String>()
    // The exact gloss, so two meanings that differ only by case keep separate results.
    internal fun cardIpaKey(c:Card)=ipaKey(c.word())+"\u0000"+c.gloss
    internal fun requestCardIpa(cards:List<Card>) {
        val missing=cards.distinctBy(::cardIpaKey).filter { cardIpaRequested.add(cardIpaKey(it)) }
        if(missing.isEmpty())return
        viewModelScope.launch {
            for((word,group) in missing.groupBy { ipaKey(it.word()) }) {
                val entries=try { lookupSource(dictionary,word) }
                    catch(e:CancellationException) { group.forEach { cardIpaRequested.remove(cardIpaKey(it)) }; throw e }
                    catch(_:Exception) { emptyList() }
                for(c in group) cardIpaFor(entries,c.gloss)?.let { cardIpa[cardIpaKey(c)]=it }
            }
        }
    }
    var hidden by mutableStateOf(false)
    /** Opt-in on-device English captions; created on first use so tests that never open it pay nothing. */
    internal val captions by lazy { OnDeviceCaptions(app,viewModelScope) }
    // A local display preference only: the word-tap hint shows until the first lookup opens.
    private val uiPrefs=app.getSharedPreferences("olt-ui",android.content.Context.MODE_PRIVATE)
    var lookupHintSeen by mutableStateOf(uiPrefs.getBoolean(LOOKUP_HINT_SEEN,false)); private set
    internal var tutor by mutableStateOf(TutorSession(viewModelScope)); private set
    var selection by mutableStateOf<Selection?>(null)
    internal var resumeAsk by mutableStateOf<ResumeRequest?>(null); private set
    var cardNote by mutableStateOf("")
    private var noteLoaded=false
    var gloss by mutableStateOf(""); private set
    private var glossEdited=false
    internal var selectedEntry by mutableStateOf<Entry?>(null); private set
    fun editGloss(value:String) {
        glossEdited=true
        selectedEntry=null
        gloss=value
    }
    internal fun chooseEntry(entry:Entry) {
        if(selection==null || entry !in entries)return
        glossEdited=true
        selectedEntry=entry
        gloss=entry.gloss
    }
    var entries by mutableStateOf(emptyList<Entry>())
    var lookupBusy by mutableStateOf(false); private set
    internal var activeDownload by mutableStateOf<ActiveDownload?>(null); private set
    val transfer:Transfer? get()=activeDownload?.progress
    private var transferJob:Job?=null
    private var loadJob:Job?=null
    private var loadGeneration=0L
    private var lookupJob:Job?=null
    private var lookupGeneration=0L
    private val player get()=Playback.running.value
    init {
        viewModelScope.launch { downloads.cleanup() }
        viewModelScope.launch {
            // A job that finished while no Desk was open still shows on the open video; only its
            // message, already shown or no longer timely, is not repeated.
            var seen=CaptionJobs.outcomes.replayCache.lastOrNull()
            CaptionJobs.outcomes.collect { o -> applyHeard(o,announce=o!==seen);seen=null }
        }
        viewModelScope.launch { Playback.activeSource.collect { active->
            if(video==active) return@collect
            val before=video
            // Word timing arriving for the open lesson keeps the lookup: the cues are the same.
            if(before!=null && active!=null && before.id==active.id && before.en!=null && active.en!=null &&
                sameCues(before.en.lines,active.en.lines)) {
                selection=selection?.let { s -> active.en.lines.sameCue(s.cue)?.let { s.copy(cue=it) } ?: s }
                player?.retime(active.en.lines)
            } else closeLookup(false)
            video=active
            viSync.check(active,showVi).let { showVi=it.showVi; if(it.announce) message=VI_OUT_OF_STEP }
        } }
        // A card's sentence plays in place, but when it cannot play, the player opens to explain why
        // and to offer a fresh link, as it does for a lesson. A denied link is resolved again first.
        viewModelScope.launch { Playback.running.collectLatest { service ->
            if(service==null) return@collectLatest
            callbackFlow {
                val failures=object:Player.Listener { override fun onPlayerError(error:PlaybackException) { trySend(error) } }
                service.engine.addListener(failures)
                awaitClose { service.engine.removeListener(failures) }
            }.collect { error ->
                if(service.cardSample!=null) watch()
                refreshDeniedLink(service,error)
            }
        } }
    }
    /**
     * Review grades whose write this process started, read on the main thread. It lives as long as the process, unlike
     * the saved review sitting, so a restored grade missing from it never reached Room unless Room says so. A write
     * that fails leaves it, which also takes the grade back in a sitting restored while the write was running, one
     * the write itself cannot reach.
     */
    internal var sentGrades by mutableStateOf(emptySet<Due>())
    /** Runs a notebook or library write; a failure is reported as an error, never as a passing note. */
    fun work(task:suspend ()->Unit) = viewModelScope.launch {
        try { task() } catch(e:CancellationException) { throw e } catch(e:Exception) { fail(WORK_FAILED) }
    }
    private fun load(retry:()->Unit,refreshItem:MediaItem?=null,submittedQuery:String?=null,action:suspend (Long)->Unit):Job {
        val generation=++loadGeneration
        loadJob?.cancel(); retryRequest=RetryRequest(submittedQuery,retry)
        return viewModelScope.launch {
            opening=null; busy=true; message=""; offline=false
            try {
                action(generation)
                if(generation==loadGeneration)retryRequest=null
            }
            catch(e:CancellationException) { throw e }
            catch(e:Exception) {
                if(generation!=loadGeneration)return@launch
                // A provider denial ends this attempt, whether it was an initial load or a refresh.
                if(e is SourceDenied) {
                    if(refreshItem!=null)deniedRefresh=refreshItem
                    retryRequest=null
                }
                offline=SourceFailure.network(e) && !hasNetwork()
                val reason=if(opening in setOf(Opening.PLAYER,Opening.SAVE,Opening.POSITION,Opening.PLAY))
                    "Hãy thử lại. Các thẻ đã lưu vẫn còn." else SourceFailure.text(e)
                fail(reason,opening?.failure)
            } finally {
                // A blocking extractor call may return after a newer request has started.
                if(generation==loadGeneration) { busy=false; opening=null }
            }
        }.also { loadJob=it }
    }
    private class RetryRequest(val submittedQuery:String?,val run:()->Unit)
    private var retryRequest by mutableStateOf<RetryRequest?>(null)
    private fun retryApplies(request:RetryRequest)=retryRequest===request &&
        (request.submittedQuery==null || request.submittedQuery==query.trim())
    val retry:(()->Unit)?
        get()=retryRequest?.takeIf(::retryApplies)?.let { request ->
            // An old click callback may outlive the TextField edit or the request itself.
            { if(!busy && retryApplies(request))request.run() }
        }
    private fun retireLoad() {
        ++loadGeneration
        loadJob?.cancel();loadJob=null
        opening=null;busy=false;retryRequest=null;offline=false
    }
    internal fun receiveSharedText(text:String) {
        closeLookup()
        stopCardSample()
        // A share takes the learner off the player, so a refresh waiting out its backoff must not reopen it.
        cancelLinkRefresh()
        sharedChannel=null
        resumeAsk=null
        page="search"
        query=text
        hits=emptyList();channelHits=emptyList();noHits=false
        val id=YoutubeSource.id(text)
        val channel=if(id==null) ChannelRef.parse(text) else null
        if(id!=null) {
            open(id)
        } else if(channel!=null) {
            // Any app can share text here, so following waits for the learner's confirmation.
            retireLoad()
            page="channels"; query=""
            sharedChannel=text
        } else {
            // Invalid input still supersedes the old request and its retry action.
            retireLoad()
            fail("Liên kết chia sẻ không phải video YouTube.")
        }
    }
    fun search() {
        val text=query.trim(); if(text.isEmpty())return
        // Hits belong to the submitted query, not to this screen across requests.
        hits=emptyList();channelHits=emptyList();noHits=false
        val id=YoutubeSource.id(text)
        if(id!=null) { open(id); return }
        if(ChannelRef.parse(text)!=null) {
            // The channels page carries the follow progress and its result.
            message=""
            navigate("channels")
            followThenOpen(text)
            return
        }
        if(text.contains("://")) {
            retireLoad()
            fail("Hãy dùng liên kết video hoặc kênh YouTube.")
            return
        }
        searchSubmittedQuery(text)
    }
    private fun searchSubmittedQuery(text:String) {
        hits=emptyList();channelHits=emptyList();noHits=false
        load({searchSubmittedQuery(text)},submittedQuery=text) {
            val found=withContext(Dispatchers.IO) { searchSource?.let { Found(it(text)) } ?: findSource(text) }
            hits=found.videos; channelHits=found.channels
            // The search page shows its own empty state; the message is still announced.
            noHits=hits.isEmpty() && channelHits.isEmpty()
            if(noHits) message=NO_HITS
        }
    }
    internal fun dismissResume(request:ResumeRequest) {
        if(resumeAsk==request) resumeAsk=null
    }
    internal fun confirmResume(request:ResumeRequest) {
        if(resumeAsk!=request)return
        dismissResume(request)
        openRequest(request.id,request.position,null,true,true,request.position!=null,null,request.cue)
    }
    /** Meaning choices for [card] vetted against the bundled dictionary; empty means fill-in only. */
    internal suspend fun quizChoices(card:Card,cards:List<Card>):List<String> =
        QuizChoices.choices(card,cards) { word ->
            try { lookupSource(dictionary,word).map { it.gloss } }
            catch(e:CancellationException) { throw e }
            catch(e:Exception) {
                // Only the failure kind: the word itself is the learner's own data.
                android.util.Log.w("OLT-Quiz","meaning lookup failed: ${e.javaClass.simpleName}")
                null
            }
        }
    /**
     * Plays a saved card's own sentence once and pauses at its end, for Vocabulary, Review and Quiz.
     * The learner came to hear that sentence, not to keep watching the video from there, so it plays
     * in place on the card's page and leaves the lesson's saved place and history alone.
     */
    fun playCardSentence(card:Card) {
        val sample=Line(card.start,card.end,card.sentence)
        openRequest(card.source,sample.start,null,false,false,false,null,CuePlayback(sample,CueMode.CARD))
    }
    // An explicit denial belongs to this expired item, not to subsequent independent opens.
    private var deniedRefresh:MediaItem? by mutableStateOf(null,referentialEqualityPolicy())
    internal fun refreshDenied(item:MediaItem?)=item!=null && deniedRefresh===item

    /**
     * Starts or pauses [engine] from a play/pause control. Playing a failed player prepares its source
     * again, so that only happens when the lesson's own "Thử phát lại" would: the failure can be retried,
     * nothing is loading, and a refresh of this item was not denied. Otherwise the tap leaves it alone.
     */
    internal fun togglePlay(engine:Player) {
        if(!canTogglePlay(engine))return
        val error=engine.playerError
        val source=player?.source
        // The same denied URL stays denied: Play asks the source for a fresh link instead.
        if(error!=null && source!=null && !playerProblem(app,source,error).canRetry) retryDeniedLink(source,error)
        else engine.togglePlay()
    }

    /**
     * Whether [togglePlay] acts on [engine] while it shows [error] for [item]. Play and pause controls read
     * it for their enabled state, so a control the tap would leave alone is not offered.
     */
    internal fun canTogglePlay(engine:Player,error:PlaybackException?=engine.playerError,item:MediaItem?=engine.currentMediaItem):Boolean {
        val service=player
        val source=service?.source
        return playTapAllowed(error!=null,busy,service?.engine===engine && source!=null,refreshDenied(item)) {
            playerProblem(app,requireNotNull(source),requireNotNull(error)).let { it.canRetry || it.canRefreshLink }
        }
    }

    /** Resolves a fresh link for the failed [expected] lesson and plays it on from where it failed. */
    internal fun refreshFailedLink(expected:Video,error:PlaybackException):Job? {
        val service=player ?: return null
        val engine=service.engine
        val item=engine.currentMediaItem ?: return null
        if(busy || service.source!==expected || engine.playerError!==error || refreshDenied(item) ||
            !playerProblem(app,expected,error).canRefreshLink)return null
        return openRequest(expected.id,null,null,true,true,false,item)
    }

    private var linkRefreshJob:Job?=null
    private var linkRefreshToken=0L
    /** A denied link is being resolved again, waiting out its backoff or loading the fresh link. */
    var refreshingLink by mutableStateOf(false); private set

    /** Resolves a denied link again on its own, with backoff, until [linkRefresh] has no attempts left. */
    private fun refreshDeniedLink(service:Playback,error:PlaybackException) {
        val expected=service.source ?: return
        val item=service.engine.currentMediaItem ?: return
        // Only on the player: a refresh reopens the lesson there, so it must not pull the learner back.
        if(page!="watch" || Playback.running.value!==service || service.engine.playerError!==error || refreshDenied(item) ||
            !playerProblem(app,expected,error).refreshesOnItsOwn)return
        val wait=linkRefresh.next(expected.id,SystemClock.elapsedRealtime())
        if(wait==null) {
            android.util.Log.i("OLT-Player","link refresh spent")
            return
        }
        android.util.Log.i("OLT-Player","link refresh in ${wait}ms")
        startLinkRefresh(wait,expected,error,automatic=true)
    }

    /** The learner's own retry of a denied link: at once, and outside the automatic attempts. */
    internal fun retryDeniedLink(expected:Video,error:PlaybackException)=startLinkRefresh(0,expected,error,automatic=false)

    /**
     * Resolves [expected]'s failed item again after [wait]. An [automatic] attempt runs only while the player is
     * shown; the learner's own tap may come from the mini-player on another page.
     */
    private fun startLinkRefresh(wait:Long,expected:Video,error:PlaybackException,automatic:Boolean) {
        val service=player ?: return
        val item=service.engine.currentMediaItem ?: return
        linkRefreshJob?.cancel()
        val token=++linkRefreshToken
        refreshingLink=true
        linkRefreshJob=viewModelScope.launch {
            try {
                delay(wait)
                // Captions finishing meanwhile publish a new Video for the same failed item; the attempt
                // belongs to that item and error, so it follows the lesson's current source.
                // The learner may have left the player by a path that did not cancel this attempt.
                if((automatic && page!="watch") || player!==service || service.engine.currentMediaItem!==item)return@launch
                val current=service.source?.takeIf { it.id==expected.id } ?: return@launch
                refreshFailedLink(current,error)?.join()
            } finally {
                // A newer attempt owns the flag; this one may finish before its job is even stored.
                if(token==linkRefreshToken) refreshingLink=false
            }
        }
    }

    private fun cancelLinkRefresh() {
        linkRefreshJob?.cancel();linkRefreshJob=null
        ++linkRefreshToken;refreshingLink=false
        linkRefresh.reset()
    }

    fun open(id:String, at:Long?=null,p:OfflinePack?=null, consent:Boolean=true,fresh:Boolean=false,retainActiveCue:Boolean=false) =
        openRequest(id,at,p,consent,fresh,retainActiveCue,null)

    private fun openRequest(id:String,at:Long?,p:OfflinePack?,consent:Boolean,fresh:Boolean,
        retainActiveCue:Boolean,refreshItem:MediaItem?,cue:CuePlayback?=null):Job {
        // An open the learner asked for supersedes an automatic refresh and its spent attempts.
        if(refreshItem==null) cancelLinkRefresh()
        return load({openRequest(id,at,p,consent,fresh,retainActiveCue,refreshItem,cue)},refreshItem) { generation ->
            if(refreshItem!=null && (player?.engine?.currentMediaItem!==refreshItem || refreshDenied(refreshItem)))
                return@load
            fun stage(step:Opening) {
                if(generation==loadGeneration) opening=step
            }
            if(!fresh || p!=null) stage(Opening.LOCAL)
            val candidates=if(fresh || p!=null) emptyList() else dao.forId(id)
            val local=withContext(Dispatchers.IO) {
                if(p!=null) openExplicitPack(p)
                else candidates.firstNotNullOfOrNull { candidate->
                    try { downloads.open(candidate) } catch(e:CancellationException){throw e} catch(_:Exception){null}
                }
            }
            if(local==null && id!=Sample.id && !consent) { resumeAsk=ResumeRequest(id,at,cue); return@load }
            if(local==null && candidates.isNotEmpty() && id!=Sample.id) {
                resumeAsk=ResumeRequest(id,at,cue);return@load
            }
            // An explicit online confirmation may reuse this exact healthy stream. Keep the
            // confirmation itself: seeking can still cause Media3 to request a media range.
            val retained=player?.takeIf { service ->
                retainActiveCue && consent && fresh && at!=null && local==null && id!=Sample.id &&
                    service.source?.let { v ->
                        v.id==id && (v.video ?: v.audio)?.startsWith("https://")==true
                    }==true && service.engine.let { e ->
                        e.currentMediaItem?.mediaId==id && e.playerError==null &&
                            e.playbackState==Player.STATE_READY && e.isCurrentMediaItemSeekable
                    }
            }
            val item=retained?.engine?.currentMediaItem
            if(local==null && retained==null) stage(if(id==Sample.id) Opening.SAMPLE else Opening.STREAM)
            val resolved=local ?: retained?.source ?: withContext(Dispatchers.IO) {
                if(id==Sample.id) Sample.read(app) else if(resolveSource!=null) resolveSource.invoke(id) else YoutubeSource.resolve(id)
            }
            stage(Opening.LESSON)
            // A fresh resolve already lists the captions, so the channel lists learn them for free.
            if(resolved!==local && resolved!==retained?.source) channels.learn(resolved)
            // Word timing heard on this device earlier, or captions made here for a video without them.
            val v=if(retained==null) dao.withHeard(resolved) else resolved
            // A sentence asked for here, a card's or one kept across a resume prompt, stops where its
            // speech ends. Its track may still be loading, so the cues cached for the lesson count too.
            val askedCue=cue?.let { c -> c.copy(stop=CueStop.of(cueLines(id,v,c.line),c.line)) }
            stage(Opening.PLAYER)
            val service=retained ?: withTimeoutOrNull(8000) { Playback.running.filterNotNull().first() }
                ?: throw IOException("Player startup timed out")
            fun retainedStillUsable()=service.engine.let { e ->
                service.source?.id==id && e.currentMediaItem===item && e.playerError==null &&
                    e.playbackState in Player.STATE_BUFFERING..Player.STATE_READY && e.isCurrentMediaItemSeekable
            }
            // A retained item already owns its captions. For a new source, let a superseding
            // request cancel this cache write before touching the resume point.
            if(retained==null) listOfNotNull(v.en,v.vi).takeIf { it.isNotEmpty() }?.let { tracks ->
                stage(Opening.SAVE)
                db.withTransaction { tracks.forEach { persistTranscript(dao,id,it) } }
            }
            stage(Opening.POSITION)
            service.withCheckpointBarrier {
                val previous=service.source?.id
                // A card's sentence is heard in place and is no lesson session: the position it
                // leaves is not where the learner stopped, so a resume reads the saved place instead.
                val wasSample=service.sample
                val sample=if(refreshItem!=null) wasSample else cue?.mode==CueMode.CARD
                val canResumeLive=resumesLive(previous,id,service.engine.playbackState==Player.STATE_ENDED,wasSample)
                val saved=if(refreshItem==null && at==null && !canResumeLive) dao.lesson(id)?.position else null
                currentCoroutineContext().ensureActive()
                if(Playback.running.value!==service || (retained!=null && !retainedStillUsable()) ||
                    (refreshItem!=null && (previous!=id || service.engine.currentMediaItem!==refreshItem)))
                    throw IOException("Playback changed before open")
                val livePosition=previous?.let { service.engine.currentPosition.coerceAtLeast(0) }
                val activeCue=if(refreshItem!=null) service.cuePlayback else askedCue
                // Resolve-time mode changes belong to the failed item until its replacement is committed.
                val refreshStart=if(refreshItem!=null) {
                    val position=checkNotNull(livePosition)
                    activeCue?.line?.takeUnless { position in it.start until it.end }?.start ?: position
                } else null
                // The active player's EOF is newer than an in-range periodic history write.
                val completed=at==null && restartsCompleted(previous,id,service.canReplayCompleted(id),wasSample)
                val pos=refreshStart ?: at ?: if(completed) 0 else livePosition?.takeIf { canResumeLive } ?: saved ?: 0
                // Accept the switch once. A later share owns the route, but must not leave a
                // committed resume point for media we did not switch to.
                withContext(NonCancellable) {
                    db.withTransaction {
                        if(previous!=null && previous!=id && livePosition!=null && !wasSample) dao.position(previous,livePosition)
                        val lesson=Lesson(id,v.title,pos,System.currentTimeMillis())
                        if(retained==null) { if(!sample) dao.visit(lesson) }
                        else {
                            if(!sample) persistRetainedVisit(dao,lesson)
                            // The retained item may end or change while Room writes. Reject the
                            // seek inside this transaction so that rejection rolls back the visit.
                            withContext(Dispatchers.Main.immediate) {
                                if(Playback.running.value!==service || !retainedStillUsable())
                                    throw IOException("Playback changed before seek")
                                stage(Opening.PLAY)
                                if(activeCue!=null) service.listenCue(activeCue)
                                else {
                                    service.continuous()
                                    service.engine.seekTo(pos.coerceAtLeast(0))
                                    service.engine.play()
                                }
                            }
                        }
                    }
                    if(retained==null) {
                        stage(Opening.PLAY)
                        service.open(v,pos,resumeFromHistory=saved!=null && !completed,cue=activeCue,sample=sample)
                    }
                    if(!sample) {
                        hidden=false
                        // Plain watching was chosen for one lesson, so another lesson opens for study again.
                        if(refreshItem==null && lastLesson!=id) studyAgain()
                        lastLesson=id
                        // A fresh link asked for from the mini-player plays on where the learner is.
                        if(generation==loadGeneration) { closeLookup(false); if(refreshItem==null || page=="watch") watch() }
                    }
                }
            }
        }
    }
    /** The English cues [line] belongs to: the open track, or the cues cached when the lesson was last open. */
    private suspend fun cueLines(id:String,v:Video,line:Line):List<Line> =
        v.en?.lines?.takeIf { it.sameCue(line)!=null } ?: dao.captionCues(id,"en").map { Line(it.start,it.end,it.text) }
    private var captionsFor:Video?=null
    var captionLoading by mutableStateOf(false); private set
    fun prepareCaptions(v:Video) {
        if(v.pendingCaptions.isEmpty() || captionsFor===v || player?.source!==v)return
        captionsFor=v; captionLoading=true
        work {
            try {
                val fetched=withContext(Dispatchers.IO){loadCaptions(v)}
                if(player?.source!==v)return@work
                // After a temporary limit, learn from previously stored cues for this exact
                // source and track origin. This is a local read, not a new provider request.
                val saved=mutableMapOf<String,Track>()
                for(ref in v.pendingCaptions) {
                    if(!ref.isUrl || ref.language !in fetched.rateLimitedCaptions)continue
                    val live=when(ref.language) { "en"->fetched.en; "vi"->fetched.vi; else->continue }
                    if(live==null) dao.savedTranscript(v.id,ref.language,ref.auto)?.let { saved[ref.language]=it }
                }
                val ready=dao.withHeard(fetched.copy(en=fetched.en ?: saved["en"],vi=fetched.vi ?: saved["vi"],savedCaptions=saved.keys.toSet()))
                if(player?.source!==v) return@work
                // Publish only track data; do not replace the MediaSource, seek, or restart audio.
                Playback.activeSource.value=ready
                listOfNotNull(fetched.en,fetched.vi).forEach { dao.transcript(v.id,it) }
            } finally { if(captionsFor===v){captionsFor=null;captionLoading=false} }
        }
    }
    /**
     * Starts listening to the open video on the device: word timing for its English captions, or
     * captions of its own when it has none. False when nothing can be heard or a job is running.
     */
    internal fun hearCaptions():Boolean {
        val v=video ?: return false
        if(!captions.ready || !hearable(v)) return false
        val audio=v.audio ?: v.video ?: return false
        val own=v.en?.takeIf { it.model==null }?.lines?.map { it.copy(words=emptyList()) }
        return CaptionJobs.start(app,CaptionRequest(v.id,v.title,audio,own))
    }
    /** A lesson whose audio the on-device model can listen to; the sample sentence is not one. */
    internal fun hearable(v:Video)=v.id!=Sample.id && (v.audio ?: v.video)!=null
    internal fun stopHearing()=CaptionJobs.cancel(app)
    /** Shows what a finished caption job heard on the video that is still open. */
    private suspend fun applyHeard(o:CaptionOutcome,announce:Boolean=true) {
        val current=Playback.activeSource.value?.takeIf { it.id==o.source } ?: return
        if(o.ok) {
            // The stored result replaces older timing, the pack's included.
            val next=dao.withHeard(current)
            if(Playback.activeSource.value===current) Playback.activeSource.value=next
        }
        if(announce) message=o.message
    }
    fun pick(cue:Line,index:Int) {
        val pl=player?.engine ?: return
        if(cue.text.isBlank() || tokens.findAll(cue.text).count()<=index) return
        val previous=selection
        tutor=TutorSession(viewModelScope)
        selection=Selection(cue,index,index,previous?.position ?: pl.currentPosition,previous?.playing ?: pl.playWhenReady)
        pl.pause(); lookup()
        if(!lookupHintSeen) { lookupHintSeen=true; uiPrefs.edit { putBoolean(LOOKUP_HINT_SEEN,true) } }
    }
    fun adjust(first:Int,last:Int) {
        val s=selection ?:return
        if(first<0 || last>=s.spans.size || last<first)return
        tutor=TutorSession(viewModelScope)
        selection=s.copy(first=first,last=last); lookup()
    }
    private fun lookup() {
        val s=selection ?:return
        val term=s.term
        // One word reads its neighbours for a likely part of speech; a phrase keeps stored order.
        val around=if(s.first==s.last) sentenceAround(s.cue.text,s.spans.map { it.range },s.first) else null
        val expected=around?.let { (words,i) -> expectedPos(words,i) }
        // "Grammar provides a system": a direct object puts meanings that never take one later.
        val next=around?.let { (words,i) -> complementAt(words,i) }
        val generation=++lookupGeneration
        lookupJob?.cancel()
        cardNote=""
        noteLoaded=false
        val source=video?.id ?: return
        gloss=""; glossEdited=false; selectedEntry=null; entries=emptyList(); lookupBusy=true
        lookupJob=work {
            try {
                val old=dao.savedSelection(source,s.cue.start,s.cue.end,s.cue.text,s.lo,s.hi)
                if(generation!=lookupGeneration) return@work
                cardNote=old?.note.orEmpty()
                noteLoaded=true
                if(old!=null && !glossEdited) gloss=old.gloss
                val found=rankSenses(lookupSource(dictionary,term),expected,next)
                if(generation==lookupGeneration) {
                    entries=found
                    if(!glossEdited) {
                        selectedEntry=if(old==null) found.firstOrNull() else found.firstOrNull { it.gloss==old.gloss }
                        gloss=old?.gloss ?: selectedEntry?.gloss.orEmpty()
                    }
                }
            } catch(e:Exception) {
                if(e is CancellationException || generation==lookupGeneration) throw e
            } finally {
                // A cancelled IO lookup may finish after its replacement has started.
                if(generation==lookupGeneration) lookupBusy=false
            }
        }
    }
    fun closeLookup(restore:Boolean=true) {
        val s=selection ?:return
        ++lookupGeneration
        tutor=TutorSession(viewModelScope)
        lookupJob?.cancel(); lookupJob=null; selection=null; selectedEntry=null; lookupBusy=false
        if(restore) player?.engine?.let { if(it.currentPosition!=s.position) it.seekTo(s.position); if(s.playing) it.play() else it.pause() }
    }
    fun save() {
        val s=selection ?:return; val v=video ?:return; val value=gloss
        if(!noteLoaded) { message="Chưa đọc được ghi chú. Hãy mở lại từ."; return }
        val note=cardNote.trim()
        work {
            dao.save(Card(source=v.id,title=v.title,start=s.cue.start,end=s.cue.end,sentence=s.cue.text,lo=s.lo,hi=s.hi,gloss=value,createdDay=today(),note=note))
            if(selection==s) closeLookup(); message="Đã lưu vào sổ từ."
        }
    }
    fun download(kind:String) {
        val v=video ?:return; if(activeDownload!=null)return
        if("en" in v.savedCaptions){ message="Bản lời EN đã lưu chỉ dùng để học phiên này."; return }
        if(v.video?.startsWith("file:")==true || v.audio?.startsWith("file:")==true) { message="Bạn đang mở một gói đã tải."; return }
        val vi=viSync.wanted(showVi) && "vi" !in v.savedCaptions
        val started=ActiveDownload(v.title,kind,Transfer(0,null))
        activeDownload=started
        transferJob=viewModelScope.launch {
            try {
                downloads.download(v,kind,vi) { t ->
                    withContext(Dispatchers.Main) { activeDownload=started.copy(progress=t) }
                }
                message="Gói đã tải và kiểm tra đủ thành phần."
            } catch(e:CancellationException) { message="Đã hủy tải."; throw e }
            catch(e:Exception) { fail(if(e is IOException) "Tải bị gián đoạn hoặc hết chỗ. Chưa lưu gói." else e.message?.take(120) ?: "Gói chưa hoàn chỉnh.") }
            finally { activeDownload=null }
        }
    }
    fun cancelDownload() {
        if(activeDownload?.progress?.finalizing==false) transferJob?.cancel()
    }
}

private data class Status(val text:String,val error:Boolean=false,val heading:String?=null)
/** The search result message, which the search page shows as its empty state. */
internal const val NO_HITS="Không tìm thấy video phù hợp."

/** Said when a notebook or library write fails; what was already saved is untouched. */
internal const val WORK_FAILED="Thao tác chưa thành công. Dữ liệu đã lưu vẫn còn."
