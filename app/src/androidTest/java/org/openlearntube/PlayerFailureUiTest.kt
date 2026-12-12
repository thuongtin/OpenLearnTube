package org.openlearntube

import android.net.ConnectivityManager
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.Player
import androidx.media3.common.C
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test

/** Fixtures replace only resolved media metadata. Errors must come from the actual Media3 player. */
class PlayerFailureUiTest {
    companion object {
        @JvmStatic @BeforeClass fun optIn(){
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("f1Player"))
            check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        }
    }
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val ctx get()=ui.activity.applicationContext
    private val dao get()=StudyDb.get(ctx).dao()
    private val cm get()=ctx.getSystemService(ConnectivityManager::class.java)
    private val retry="Thử phát lại"
    private val start=3200L
    private fun log(s:String)=Log.i("OLT-F1",s)
    private fun until(f:()->Boolean)=ui.waitUntil(65000,f)
    private fun present(t:String)=ui.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
    private fun click(t:String)=ui.onNode(hasText(t) and hasClickAction()).scrollIntoView().performClick()
    private fun source(url:String){
        ui.runOnIdle{Playback.running.value!!.open(Sample.read(ctx).copy(video=url,audio=null),start)}
    }
    private fun sample(){
        // A lesson opens in study mode; these checks start from the watch view.
        click("Học thử bài mẫu");until{present("Tắt chế độ Học")}
        click("Tắt chế độ Học");until{present("Bật chế độ Học")}
    }
    private fun expect(label:String,canRetry:Boolean){
        until{ui.runOnIdle{Playback.running.value?.engine?.playerError!=null}}
        val expected=label
        // The notice sits right under the player, outside the scrolling transcript.
        until{present(expected)};ui.onNodeWithText(expected).scrollIntoView().assertIsDisplayed()
        assertEquals(canRetry,present(retry))
        if(!canRetry) assertFalse("A source denial must not offer a fresh link",present("Lấy liên kết phát mới"))
        log("label=$expected retry=$canRetry")
    }

    private fun retryAndMeasure():Long {
        val first=AtomicLong(-1)
        val engine=ui.runOnIdle{Playback.running.value!!.engine}
        val listener=object:Player.Listener{
            override fun onIsPlayingChanged(isPlaying:Boolean){
                if(isPlaying)first.compareAndSet(-1,engine.currentPosition)
            }
        }
        ui.runOnIdle{engine.addListener(listener)}
        try {
            click(retry);until{first.get() >= 0}
            val position=first.get()
            assertTrue("First playing position $position",position in start-100..start+500)
            return position
        } finally {ui.runOnIdle{engine.removeListener(listener)}}
    }

    @Test fun originFailures(){
        sample();click("Tải video có tiếng")
        until{present("Gói đã tải và kiểm tra đủ thành phần.")}
        click("Bật chế độ Học")
        val row=hasText("Can you pick up my ticket?") and hasClickAction()
        // Match the lesson list itself: its transcript header leaves composition while it scrolls.
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(row)
        ui.onNode(row).performClick();until{present("ticket")};click("ticket");until{present("Vé.")};ui.onNodeWithText("Lưu từ và câu").assertIsDisplayed().performClick()
        until{runBlocking{dao.cards().first().size==1}}
        val c=runBlocking{dao.cards().first().single()};val schedule=runBlocking{dao.schedule(c.id)}
        PlayerFixtureOrigin(ctx).use{ s->
            for((code,label) in listOf(
                401 to "Nguồn media từ chối truy cập (HTTP 401).",
                403 to "Nguồn media từ chối truy cập (HTTP 403).",
                429 to "Nguồn media giới hạn lượt phát (HTTP 429). Hãy quay lại sau.",
                410 to "Liên kết media không còn khả dụng (HTTP 410).",
                -1 to "Hết thời gian chờ phản hồi từ nguồn media.",
                0 to "Không phát được media này. Chưa xác định được nguyên nhân.",
                404 to "Liên kết media không còn khả dụng (HTTP 404)."
            )){
                val before=s.requests.get();s.mode=code;source(s.url)
                expect(label,code !in listOf(401,403,429))
                s.healthy()
                val diff=s.requests.get()-before
                assertTrue(diff>=1)
                if(code in listOf(401,403,410,429))assertEquals(1,diff)
                if(code==404)assertTrue("Conservative stop for 410 must not also disable 404 retries",diff>1)
                log("case=$code requests=$diff")
            }
            val afterError=s.requests.get();s.mode=200
            // Wait past a checkpoint: a failed item remains in history at its nonzero start.
            until{runBlocking{dao.lesson(Sample.id)?.position==start}}
            assertEquals(afterError,s.requests.get())
            val first=retryAndMeasure()
            until{ui.runOnIdle{Playback.running.value!!.let{p->
                p.source?.video==s.url && p.engine.isPlaying && p.engine.currentPosition in start+150..start+4000 &&
                    listOf(C.TRACK_TYPE_VIDEO,C.TRACK_TYPE_AUDIO).all{type->p.engine.currentTracks.groups.any{it.type==type && it.isSelected}}
            }}}
            assertTrue(s.requests.get()>afterError);s.healthy()
            assertEquals(c,runBlocking{dao.card(c.id)});assertEquals(schedule,runBlocking{dao.schedule(c.id)})
            assertEquals(1,runBlocking{dao.history().first().count{it.id==Sample.id}})
            log("manualRetry firstPlayingMs=$first posMs="+ui.runOnIdle{Playback.running.value!!.engine.currentPosition}+" savedPosition=$start tracks=audio,video history=1 cardAndScheduleEqual=true")
        }
        // The same lesson also has a real UI-downloaded pack. Invalidate only this test file
        // AFTER a successful pack open, so the failure is from the player, not the pack verifier.
        ui.openTab("Thư viện")
        ui.onNodeWithTag(LIBRARY_LIST).performScrollToNode(hasText("Học gói"))
        until{present("Sẵn sàng học offline")}
        click("Học gói")
        until{ui.runOnIdle{Playback.running.value?.let{it.source?.video?.startsWith("file:")==true && it.engine.isPlaying}==true}}
        val pack=ui.runOnIdle{Playback.running.value!!.source!!}
        val f=File(requireNotNull(android.net.Uri.parse(pack.video).path))
        val backup=File(f.parentFile,"test-preserved-video")
        check(f.renameTo(backup))
        try {
            ui.runOnIdle{Playback.running.value!!.open(pack,start)}
            expect("Không đọc được media cục bộ. Kiểm tra lại tệp trong bài.",true)
        } finally {check(backup.renameTo(f))}
        val first=retryAndMeasure()
        until{ui.runOnIdle{Playback.running.value!!.let{it.source===pack && it.engine.isPlaying && it.engine.currentPosition in start+150..start+4000}}}
        assertEquals(c,runBlocking{dao.card(c.id)});assertEquals(schedule,runBlocking{dao.schedule(c.id)})
        assertEquals(1,runBlocking{dao.packs().first().size})
        log("localRetry samePack=true firstPlayingMs=$first positionMs="+ui.runOnIdle{Playback.running.value!!.engine.currentPosition})

    }
    @Test fun refreshExpiredLink(){
        val id="fixture_dd1"
        val refresh="Lấy liên kết phát mới"
        PlayerFixtureOrigin(ctx).use { expired ->
            PlayerFixtureOrigin(ctx).use { healthy ->
                expired.mode=410
                val resolves=AtomicInteger()
                val requested=java.util.concurrent.CopyOnWriteArrayList<String>()
                lateinit var desk:Desk
                val cardId=runBlocking { dao.save(Card(source=id,title="Fixture lesson",start=start,end=6000,
                    sentence="A ticket.",lo=2,hi=8,gloss="Vé.",createdDay=today())) }
                try {
                    val card=runBlocking{dao.card(cardId)}
                    val schedule=runBlocking{dao.schedule(cardId)}
                    ui.runOnUiThread {
                        desk=Desk(ui.activity.application,resolveSource={ key ->
                            requested+=key
                            val url=if(resolves.incrementAndGet()==1) expired.url else healthy.url
                            Sample.read(ctx).copy(id=key,video=url,audio=null)
                        }){ _,_->emptyList() }
                        ui.activity.setContent{App(desk)}
                        desk.open(id,start)
                    }
                    expect("Liên kết media không còn khả dụng (HTTP 410).",true)
                    val initial=expired.requests.get()
                    assertEquals(1,resolves.get());assertEquals(0,healthy.requests.get())
                    log("goneInitialGets=$initial resolves=1")
                    assertEquals("HTTP 410 must not reload the same URL in the background",1,initial)
                    click(retry)
                    until{expired.requests.get()>initial}
                    expect("Liên kết media không còn khả dụng (HTTP 410).",true)
                    val afterRetry=expired.requests.get()
                    assertEquals(1,resolves.get());assertEquals(0,healthy.requests.get())
                    log("expired persistent=true staleGets=$afterRetry resolvesBeforeRefresh=1")
                    assertEquals("Explicit retry may make one more request to the old URL",2,afterRetry)
                    assertTrue("Persistent 410 must offer an explicit fresh link",present(refresh))
                    val engine=ui.runOnIdle{Playback.running.value!!.engine}
                    val first=AtomicLong(-1)
                    val listener=object:Player.Listener {
                        override fun onIsPlayingChanged(isPlaying:Boolean) {
                            if(isPlaying)first.compareAndSet(-1,engine.currentPosition)
                        }
                    }
                    ui.runOnIdle{engine.addListener(listener)}
                    try {
                        click(refresh)
                        until{first.get()>=0}
                        until{ui.runOnIdle{
                            engine.isPlaying && engine.currentPosition>first.get() && engine.currentMediaItem?.mediaId==id &&
                                listOf(C.TRACK_TYPE_AUDIO,C.TRACK_TYPE_VIDEO).all{t->engine.currentTracks.groups.any{it.type==t && it.isSelected}}
                        }}
                    } finally { ui.runOnIdle{engine.removeListener(listener)} }
                    assertTrue("First playing position ${first.get()}",first.get() in start-100..start+500)
                    assertEquals(listOf(id,id),requested.toList());assertEquals(2,resolves.get())
                    assertEquals(afterRetry,expired.requests.get());assertTrue(healthy.requests.get()>0)
                    assertEquals(card,runBlocking{dao.card(cardId)});assertEquals(schedule,runBlocking{dao.schedule(cardId)})
                    assertEquals(1,runBlocking{dao.history().first().count{it.id==id}})
                    log("freshLink additionalResolve=1 sameLesson=true oldGetsUnchanged=true firstPlayingMs=${first.get()} tracks=audio,video cardAndScheduleEqual=true")
                    expired.healthy();healthy.healthy()
                } finally { runBlocking { dao.delete(cardId) } }
            }
        }
    }

    private fun deniedLesson(id:String,policy:LinkRefreshPolicy=LinkRefreshPolicy(),resolve:(Int)->String):Pair<Desk,AtomicInteger>{
        val resolves=AtomicInteger()
        lateinit var desk:Desk
        ui.runOnUiThread {
            desk=Desk(ui.activity.application,resolveSource={ key ->
                check(key==id)
                Sample.read(ctx).copy(id=key,video=resolve(resolves.incrementAndGet()),audio=null)
            },linkRefresh=policy){ _,_->emptyList() }
            ui.activity.setContent{App(desk)}
            desk.open(id,start)
        }
        return desk to resolves
    }

    /** Waits for [engine] to play [url] again and returns the position it first played from. */
    private fun firstPlaying(engine:Player,id:String,url:String,act:()->Unit):Long{
        val first=AtomicLong(-1)
        val listener=object:Player.Listener {
            override fun onIsPlayingChanged(isPlaying:Boolean) {
                if(isPlaying)first.compareAndSet(-1,engine.currentPosition)
            }
        }
        ui.runOnIdle{engine.addListener(listener)}
        try {
            act()
            until{first.get()>=0}
            until{ui.runOnIdle{
                engine.isPlaying && engine.currentPosition>first.get() && engine.currentMediaItem?.mediaId==id &&
                    Playback.running.value?.source?.video==url &&
                    listOf(C.TRACK_TYPE_AUDIO,C.TRACK_TYPE_VIDEO).all{t->engine.currentTracks.groups.any{it.type==t && it.isSelected}}
            }}
        } finally { ui.runOnIdle{engine.removeListener(listener)} }
        return first.get()
    }

    /** An expired link is denied (HTTP 403), as after a reinstall; a fresh one plays on without a tap. */
    @Test fun deniedLinkRefreshesOnItsOwn(){
        val id="fixture_dd6"
        PlayerFixtureOrigin(ctx).use { denied ->
            PlayerFixtureOrigin(ctx).use { healthy ->
                denied.mode=403
                val (_,resolves)=deniedLesson(id){ n -> if(n==1) denied.url else healthy.url }
                until{ui.runOnIdle{Playback.running.value?.engine?.playerError!=null}}
                val engine=ui.runOnIdle{Playback.running.value!!.engine}
                val first=firstPlaying(engine,id,healthy.url) {
                    until{present(REFRESHING_LINK)}
                    ui.onNodeWithText(REFRESHING_LINK).assertIsDisplayed()
                }
                assertTrue("First playing position $first",first in start-100..start+500)
                assertEquals(2,resolves.get())
                assertEquals("The denied URL is not asked again",1,denied.requests.get())
                assertTrue(healthy.requests.get()>0)
                assertFalse(present(REFRESHING_LINK))
                assertFalse(present("Thử lại"))
                assertEquals(1,runBlocking{dao.history().first().count{it.id==id}})
                log("deniedAuto http=403 resolves=2 deniedGets=1 firstPlayingMs=$first")
                denied.healthy();healthy.healthy()
            }
        }
    }

    /** A source that keeps denying is asked a limited number of times; then the learner sees why and can retry. */
    @Test fun deniedLinkStopsAfterItsAttemptsAndOffersRetry(){
        val id="fixture_dd7"
        val spent=DENIED_SPENT
        PlayerFixtureOrigin(ctx).use { denied ->
            PlayerFixtureOrigin(ctx).use { healthy ->
                denied.mode=403
                val fresh=java.util.concurrent.atomic.AtomicBoolean(false)
                val (desk,resolves)=deniedLesson(id){ if(fresh.get()) healthy.url else denied.url }
                expect(spent,false)
                // Let a further attempt show itself if the budget did not hold.
                Thread.sleep(6000)
                assertEquals("One resolve to open and two automatic attempts",3,resolves.get())
                assertEquals(3,denied.requests.get())
                ui.onNodeWithText(spent).assertIsDisplayed()
                assertFalse(present(REFRESHING_LINK))
                val engine=ui.runOnIdle{Playback.running.value!!.engine}
                assertTrue("Play must stay usable after a denied link",ui.runOnIdle{desk.canTogglePlay(engine)})
                assertTrue("An enabled Play control",ui.onAllNodes((hasText(PLAY_LABEL) or hasContentDescription(PLAY_LABEL)) and
                    hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty())
                fresh.set(true)
                val first=firstPlaying(engine,id,healthy.url) { click("Thử lại") }
                assertTrue("First playing position $first",first in start-100..start+500)
                assertEquals(4,resolves.get())
                assertEquals(3,denied.requests.get())
                assertFalse(present(spent))
                assertEquals(1,runBlocking{dao.history().first().count{it.id==id}})
                log("deniedSpent http=403 resolves=3 deniedGets=3 retryResolves=4 firstPlayingMs=$first")
                denied.healthy();healthy.healthy()
            }
        }
    }

    /** Captions published while a denied link waits out its backoff replace the Video, not the failed item. */
    @Test fun deniedLinkRefreshFollowsCaptionsPublishedMeanwhile(){
        val id="fixture_dd8"
        PlayerFixtureOrigin(ctx).use { denied ->
            PlayerFixtureOrigin(ctx).use { healthy ->
                denied.mode=403
                val (_,resolves)=deniedLesson(id,LinkRefreshPolicy(listOf(3_000L,4_000L))){ n -> if(n==1) denied.url else healthy.url }
                until{present(REFRESHING_LINK)}
                val engine=ui.runOnIdle{Playback.running.value!!.engine}
                val first=firstPlaying(engine,id,healthy.url) {
                    ui.runOnIdle {
                        // As prepareCaptions does: a new Video for the same lesson, the media item untouched.
                        val current=checkNotNull(Playback.activeSource.value)
                        assertEquals(1,resolves.get())
                        Playback.activeSource.value=current.copy(title=current.title+" ")
                    }
                }
                assertTrue("First playing position $first",first in start-100..start+500)
                assertEquals(2,resolves.get())
                assertEquals(1,denied.requests.get())
                log("deniedCaptions resolves=2 deniedGets=1 firstPlayingMs=$first")
                denied.healthy();healthy.healthy()
            }
        }
    }

    /** Leaving the player while a denied link waits out its backoff keeps the learner where they went. */
    @Test fun leavingDuringDeniedLinkBackoffStopsTheRefresh(){
        val id="fixture_dd9"
        PlayerFixtureOrigin(ctx).use { denied ->
            PlayerFixtureOrigin(ctx).use { healthy ->
                denied.mode=403
                val (desk,resolves)=deniedLesson(id,LinkRefreshPolicy(listOf(3_000L,4_000L))){ n -> if(n==1) denied.url else healthy.url }
                until{present(REFRESHING_LINK)}
                val left=ui.runOnIdle { desk.back(); desk.page }
                assertTrue("Back leaves the player",left!="watch")
                // Longer than the first backoff: a pending refresh would reopen the lesson by now.
                Thread.sleep(5000)
                val engine=ui.runOnIdle{Playback.running.value!!.engine}
                assertEquals(left,ui.runOnIdle{desk.page})
                assertEquals("No fresh link after leaving",1,resolves.get())
                assertEquals(1,denied.requests.get())
                assertFalse(ui.runOnIdle{engine.isPlaying})
                // The mini-player's Play is the learner's own request: it fetches a fresh link where they are.
                val first=firstPlaying(engine,id,healthy.url) {
                    ui.onAllNodes((hasText(PLAY_LABEL) or hasContentDescription(PLAY_LABEL)) and hasClickAction() and isEnabled())
                        .onFirst().performClick()
                }
                assertTrue("First playing position $first",first in start-100..start+500)
                assertEquals(2,resolves.get())
                assertEquals("Play from the mini-player keeps the learner's page",left,ui.runOnIdle{desk.page})
                log("deniedLeft page=$left resolves=1 miniPlayResolves=2 firstPlayingMs=$first")
                denied.healthy();healthy.healthy()
            }
        }
    }

    /** Text shared into the app while a denied link waits out its backoff keeps the learner on the share. */
    @Test fun sharingDuringDeniedLinkBackoffStopsTheRefresh(){
        val id="fixture_dd10"
        PlayerFixtureOrigin(ctx).use { denied ->
            PlayerFixtureOrigin(ctx).use { healthy ->
                denied.mode=403
                val (desk,resolves)=deniedLesson(id,LinkRefreshPolicy(listOf(3_000L,4_000L))){ n -> if(n==1) denied.url else healthy.url }
                until{present(REFRESHING_LINK)}
                val shared=ui.runOnIdle { desk.receiveSharedText("not a video link"); desk.page }
                assertTrue("A share leaves the player",shared!="watch")
                // Longer than the first backoff: a pending refresh would reopen the lesson by now.
                Thread.sleep(5000)
                assertEquals(shared,ui.runOnIdle{desk.page})
                assertEquals("No fresh link after the share",1,resolves.get())
                assertEquals(1,denied.requests.get())
                assertFalse(ui.runOnIdle{Playback.running.value!!.engine.isPlaying})
                log("deniedShared page=$shared resolves=1")
                denied.healthy();healthy.healthy()
            }
        }
    }

    @Test fun refreshExpiredQuizSampleKeepsTheSavedEnd(){
        val id="fixture_dd3"
        val end=6000L
        PlayerFixtureOrigin(ctx).use { expired ->
            PlayerFixtureOrigin(ctx).use { healthy ->
                expired.mode=410
                val resolves=AtomicInteger()
                val cardId=runBlocking{dao.save(Card(source=id,title="Quiz media fixture",start=start,end=end,
                    sentence="A ticket.",lo=2,hi=8,gloss="Vé.",createdDay=today()))}
                val saved=checkNotNull(runBlocking{dao.card(cardId)})
                val schedule=runBlocking{dao.schedule(cardId)}
                try {
                    ui.runOnUiThread {
                        val desk=Desk(ui.activity.application,resolveSource={ key ->
                            check(key==id)
                            val url=if(resolves.incrementAndGet()==1) expired.url else healthy.url
                            Sample.read(ctx).copy(id=key,video=url,audio=null)
                        }){ _,_->emptyList() }
                        desk.page="quiz"
                        ui.activity.setContent{App(desk)}
                    }
                    // Room's first emission may arrive after the quiz route's first frame.
                    // Wait for this saved card and its unique actionable control, not any quiz.
                    val prompt=hasText(saved.cloze())
                    val listen=hasText("Nghe mẫu") and hasClickAction() and isEnabled()
                    log("quizSample phase=await-card")
                    ui.waitUntil(10_000) {
                        ui.onAllNodes(prompt).fetchSemanticsNodes().size==1 &&
                            ui.onAllNodes(listen).fetchSemanticsNodes().size==1
                    }
                    log("quizSample phase=card-ready")
                    ui.onNode(listen).performScrollTo().assertIsDisplayed().performClick()
                    assertEquals(0,resolves.get())
                    assertEquals(0,expired.requests.get())
                    ui.onNode(hasText("Ở lại") and hasClickAction()).assertIsDisplayed().performClick()
                    ui.onNodeWithText("Mở nguồn trực tuyến?").assertDoesNotExist()
                    assertEquals(0,resolves.get())
                    assertEquals(0,expired.requests.get())
                    click("Nghe mẫu")
                    ui.onNode(hasText("Mở YouTube") and hasClickAction()).assertIsDisplayed().performClick()
                    expect("Liên kết media không còn khả dụng (HTTP 410).",true)
                    assertEquals(1,resolves.get()); assertEquals(1,expired.requests.get())
                    val player=ui.runOnIdle{requireNotNull(Playback.running.value).engine}
                    // The study display can be toggled even while the media URL is expired.
                    val study=if(present("Bật chế độ Học")) listOf("Bật chế độ Học","Tắt chế độ Học") else listOf("Tắt chế độ Học","Bật chế độ Học")
                    study.forEach { click(it) }
                    click("Lấy liên kết phát mới")
                    until{ui.runOnIdle{ player.isPlaying && player.currentPosition in start until end &&
                        player.currentTracks.groups.any{it.isSelected && it.type==C.TRACK_TYPE_AUDIO} }}
                    until{ui.runOnIdle{ !player.isPlaying && player.currentPosition>=end }}
                    val stopped=ui.runOnIdle{player.currentPosition}
                    log("quizFreshLink HTTP410 oldGets=${expired.requests.get()} resolves=${resolves.get()} stoppedMs=$stopped expectedEndMs=$end")
                    assertTrue("Expected the new source to stop at the same saved cue, was $stopped",stopped in end..end+500)
                    assertTrue(ui.runOnIdle{player.playbackState==Player.STATE_READY && !player.playWhenReady})
                    assertEquals(1,expired.requests.get()); assertEquals(2,resolves.get())
                    assertTrue(healthy.requests.get()>0)
                    assertEquals(saved,runBlocking{dao.card(cardId)})
                    assertEquals(schedule,runBlocking{dao.schedule(cardId)})
                    expired.healthy(); healthy.healthy()
                } finally { runBlocking { dao.delete(cardId) } }
            }
        }
    }

    @Test fun rejectedRefreshDoesNotOfferTheSameRequestAgain(){
        val id="fixture_dd2"
        val refresh="Lấy liên kết phát mới"
        PlayerFixtureOrigin(ctx).use { expired ->
            expired.mode=410
            val resolves=AtomicInteger()
            lateinit var desk:Desk
            ui.runOnUiThread {
                desk=Desk(ui.activity.application,resolveSource={ key ->
                    check(key==id)
                    if(resolves.incrementAndGet()>1)throw SourceDenied(429)
                    Sample.read(ctx).copy(id=key,video=expired.url,audio=null)
                }){ _,_->emptyList() }
                ui.activity.setContent{App(desk)}
                desk.open(id,start)
            }
            expect("Liên kết media không còn khả dụng (HTTP 410).",true)
            val player=ui.runOnIdle{Playback.running.value!!.engine}
            val item=ui.runOnIdle{player.currentMediaItem}
            val gets=expired.requests.get()
            assertEquals(1,resolves.get())
            assertTrue(gets>0)
            click(refresh)
            until{resolves.get()==2}
            until{present("Đóng")}
            assertFalse("A denied refresh must not offer the same resolution again",present(refresh))
            assertFalse("Do not prepare the same expired URL after a denied refresh",present(retry))
            assertFalse("A denied refresh must not become a generic retry",present("Thử lại"))
            ui.onNodeWithText("Nguồn đang giới hạn lượt truy cập (HTTP 429). Hãy quay lại sau.").assertIsDisplayed()
            ui.onNode(hasText("Đóng") and hasClickAction()).performClick()
            assertFalse("Dismissing the explanation does not clear the failed-item guard",present(refresh))
            assertFalse(present(retry))
            // Play on the footer or the strip would prepare the failed item again; the same guard holds.
            if(ui.onAllNodes(hasText(PLAY_LABEL) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) click(PLAY_LABEL)
            ui.runOnIdle{desk.togglePlay(player)}
            ui.waitForIdle();Thread.sleep(1500)
            assertEquals("Play must not request the expired URL after a denied refresh",gets,expired.requests.get())
            assertNotNull(ui.runOnIdle{player.playerError})
            assertEquals(Player.STATE_IDLE,ui.runOnIdle{player.playbackState})
            assertEquals(2,resolves.get())
            assertEquals(gets,expired.requests.get())
            assertSame(item,ui.runOnIdle{player.currentMediaItem})
            assertEquals(start,runBlocking{dao.lesson(id)}?.position)
            log("refreshDenied=429 resolves=2 expiredGetsUnchanged=true actionsAfterDismiss=0 checkpointMs=$start")
            expired.healthy()
        }
    }

    @Test fun offline(){
        assertEquals(1,Settings.Global.getInt(ctx.contentResolver,"airplane_mode_on"))
        until{cm.activeNetwork==null};sample()
        // Reserved name, no live source and no resolver operation. Loopback itself stays usable in airplane mode.
        source("https://olt-player-fixture.invalid/video.mp4")
        expect("Thiết bị không có kết nối mạng để phát media.",true)
    }
    @Test fun bufferingStatusFollowsPlaybackWithoutMaskingTheSourceError(){
        val waiting=hasTestTag("playback-buffering-status") and hasText("Đang đệm video…")
        val live=SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.LiveRegion,
            androidx.compose.ui.semantics.LiveRegionMode.Polite
        )
        fun absent(){ui.onNode(waiting).assertDoesNotExist()}
        fun visible(){ui.onNode(waiting and live).assertExists().assertIsDisplayed()}
        sample()
        val e=ui.runOnIdle{requireNotNull(Playback.running.value).engine}
        until{ui.runOnIdle{e.isPlaying}}
        absent()
        val media=ctx.assets.open("sample/video.mp4").use{it.readBytes()}
        PartialTlsOrigin(ctx,media,0,"/buffer-test.mp4").use { origin ->
            val response=origin.expect(PartialTlsOrigin.Mode.HOLD_THEN_FULL)
            try {
                ui.runOnIdle {
                    requireNotNull(Playback.running.value).open(
                        Sample.read(ctx).copy(video=origin.url,audio=null),0L
                    )
                }
                assertTrue(response.prefixSent.await(5,java.util.concurrent.TimeUnit.SECONDS))
                until{ui.runOnIdle{e.playbackState==Player.STATE_BUFFERING && e.playWhenReady}}
                log("bufferingStatus media=BUFFERING playRequested=true originHasWithheldBody=true")
                visible()
                ui.runOnIdle{e.pause()}
                assertTrue(ui.runOnIdle{e.playbackState==Player.STATE_BUFFERING && !e.playWhenReady})
                absent()
                ui.runOnIdle{e.play()}
                assertTrue(ui.runOnIdle{e.playbackState==Player.STATE_BUFFERING && e.playWhenReady})
                visible()
                response.cut.countDown()
                until{ui.runOnIdle{e.isPlaying && e.currentTracks.groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}}}
                absent()
                assertEquals(1,origin.requests.get())
                origin.healthy()
                log("bufferingStatus visible=true polite=true hiddenOnPause=true visibleAfterPlay=true hiddenOnPlaying=true requests=1")
            } finally { response.cut.countDown() }
        }
        PlayerFixtureOrigin(ctx).use { denied->
            denied.mode=403
            source(denied.url)
            expect("Nguồn media từ chối truy cập (HTTP 403).",false)
            absent()
            assertEquals(1,denied.requests.get())
            denied.healthy()
            log("bufferingStatus hiddenOnDenial=true http=403 requests=1")
        }
    }

    // The title stays in the app bar, so the list's first cue is what shows it scrolled away; the
    // pinned card may show the same line as the playing cue. A lazy row that left composition has
    // no node at all, which also counts as not shown.
    private fun firstCueHidden(){
        val first=ui.onAllNodes(hasText("Buffering fixture cue 1") and hasAnyAncestor(hasScrollToIndexAction()))
        if(first.fetchSemanticsNodes().isNotEmpty()) first.onFirst().assertIsNotDisplayed()
    }

    @Test fun bufferingStatusStaysVisibleWhenTranscriptIsScrolled(){
        val waiting=hasTestTag("playback-buffering-status") and hasText("Đang đệm video…")
        val live=SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.LiveRegion,
            androidx.compose.ui.semantics.LiveRegionMode.Polite
        )
        sample()
        val e=ui.runOnIdle{requireNotNull(Playback.running.value).engine}
        val fixture=Sample.read(ctx).let { lesson ->
            lesson.copy(id="fixture_f1_long",title="Fixture for a long transcript",
                en=checkNotNull(lesson.en).copy(lines=List(60){ i ->
                    Line(i*150L,(i+1)*150L,"Buffering fixture cue ${i+1}")
                }),vi=null)
        }
        ui.runOnIdle{requireNotNull(Playback.running.value).open(fixture,0L)}
        until{present(fixture.title) && ui.runOnIdle{e.isPlaying && e.currentMediaItem?.mediaId==fixture.id}}
        click("Bật chế độ Học")
        val list=ui.onNode(hasScrollToIndexAction())
        val deep=ui.onNodeWithText("Buffering fixture cue 50")
        list.performScrollToIndex(50)
        deep.assertIsDisplayed()
        firstCueHidden()
        ui.onNode(waiting).assertDoesNotExist()
        val media=ctx.assets.open("sample/video.mp4").use{it.readBytes()}
        PartialTlsOrigin(ctx,media,0,"/deep-buffer.mp4").use { origin ->
            val exchange=origin.expect(PartialTlsOrigin.Mode.HOLD_THEN_FULL)
            try {
                ui.runOnIdle {
                    requireNotNull(Playback.running.value).open(fixture.copy(video=origin.url,audio=null),0L)
                }
                assertTrue(exchange.prefixSent.await(5,java.util.concurrent.TimeUnit.SECONDS))
                until{ui.runOnIdle{e.playbackState==Player.STATE_BUFFERING && e.playWhenReady}}
                deep.assertIsDisplayed()
                firstCueHidden()
                log("deepBuffer cue=50 visible=true firstCueVisible=false media=BUFFERING playRequested=true")
                ui.onNode(waiting and live).assertExists().assertIsDisplayed()
                exchange.cut.countDown()
                until{ui.runOnIdle{e.isPlaying && e.currentTracks.groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}}}
                ui.onNode(waiting).assertDoesNotExist()
                deep.assertIsDisplayed()
                assertEquals(1,origin.requests.get())
                origin.healthy()
                log("deepBuffer pinned=true polite=true hiddenOnPlaying=true cueRetained=true requests=1")
            } finally { exchange.cut.countDown() }
        }
    }

}
