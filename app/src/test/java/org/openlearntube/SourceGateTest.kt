package org.openlearntube

import org.junit.Assert.*
import org.junit.Test

class SourceGateTest {
    @Test fun descriptiveMetadataIsNotPlaybackStatus() {
        assertNull(SourceGate.classify("""{"playabilityStatus":{"status":"OK"},"metadata":{"status":"LOGIN_REQUIRED","title":"LOGIN_REQUIRED"}}"""))
        assertNull(SourceGate.classify("""{"metadata":{"description":"LOGIN_REQUIRED"}}"""))
        assertEquals(Gate.LEGACY_MARKER,SourceGate.classify("""{"metadata":{},"unknown":{"status":"LOGIN_REQUIRED"}}""")?.gate)
    }
    @Test fun decisiveDenialsAreNotSwallowed() {
        for(status in listOf("LOGIN_REQUIRED","AGE_CHECK_REQUIRED")) {
            val obj="""{"playabilityStatus":{"status":"$status"},"metadata":{"status":"OK"}}"""
            for(input in listOf(obj,"""{"playerResponse":$obj}""","<script>var ytInitialPlayerResponse = $obj;</script>"))
                assertEquals(status,SourceGate.classify(input)?.gate?.name)
        }
        assertEquals(Gate.LEGACY_MARKER,SourceGate.classify("""text "status":"LOGIN_REQUIRED" """)?.gate)
        for(code in listOf(401,403,429)) assertEquals(Gate.HTTP,SourceGate.http(code)?.gate)
        assertNull(SourceGate.http(200))
    }
    private val refs=listOf("en","vi").map{CaptionRef(it,false,true,"fixture")}
    private val video=Video("fixture","title","media","audio",true,null,null,pendingCaptions=refs)
    @Test fun deniedCaptionDoesNotDenyResolvedMediaOrTryAnotherLanguage() {
        val calls=mutableListOf<String>()
        val v=loadOptionalCaptions(video){calls+=it.language;throw SourceDenied(429)}
        assertEquals(listOf("en"),calls);assertEquals(setOf("en","vi"),v.unloadedCaptions);assertNull(v.en)
        assertEquals(video.video,v.video);assertEquals(video.audio,v.audio);assertTrue(v.pendingCaptions.isEmpty())
        assertEquals(setOf("en","vi"),v.rateLimitedCaptions)
        assertSame(v,loadOptionalCaptions(v){error("unexpected retry")})
        val forbidden=loadOptionalCaptions(video){throw SourceDenied(403)}
        assertEquals(setOf("en","vi"),forbidden.unloadedCaptions)
        assertTrue(forbidden.rateLimitedCaptions.isEmpty())
    }
    @Test fun absentEnglishIsNotAnEnglishLoadFailure() {
        val viOnly=video.copy(pendingCaptions=refs.filter{it.language=="vi"})
        val failed=loadOptionalCaptions(viOnly){throw java.io.IOException()}
        assertNull(failed.en);assertEquals(setOf("vi"),failed.unloadedCaptions)
    }
    @Test fun missingOrDeniedTranslationKeepsEnglishAndMedia() {
        val en=Track("en",false,listOf(Line(0,1000,"Example")))
        for(status in listOf(null,403,429)){
            val v=loadOptionalCaptions(video){if(it.language=="en")en else if(status!=null)throw SourceDenied(status) else null}
            assertEquals(if(status==429)setOf("vi") else emptySet<String>(),v.rateLimitedCaptions)
            assertEquals(setOf("vi"),v.unloadedCaptions);assertSame(en,v.en);assertNull(v.vi);assertEquals("media",v.video)
        }
        val plain=video.copy(pendingCaptions=emptyList())
        assertSame(plain,loadOptionalCaptions(plain){error("no track to fetch")})
    }
}
