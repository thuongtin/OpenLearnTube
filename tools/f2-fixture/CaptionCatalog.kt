package org.openlearntube

import android.content.Context
import java.io.File

/** Disposable resolver output only. The app still fetches/parses captions, renders and bookmarks. */
internal object CaptionCatalog {
    fun resolve(ctx:Context,id:String):Video {
        val kind=when(id){
            "F2autoEN001"->"auto"
            "F2onlyVI001"->"vi"
            "F2noText001"->"none"
            "F2failed001"->"failed"
            "F2limit0001"->"limited"
            else->error("Unknown lab fixture")
        }
        if(kind=="vi") {
            val barrier=File(ctx.cacheDir,"f2-ime-block")
            val started=File(ctx.cacheDir,"f2-ime-started")
            if(barrier.isFile) {
                started.writeText("1")
                val deadline=android.os.SystemClock.elapsedRealtime()+12000
                while(barrier.isFile && android.os.SystemClock.elapsedRealtime()<deadline) Thread.sleep(20)
                check(!barrier.isFile) { "Search IME fixture resolver did not release" }
            }
        }
        fun inline(lang:String,auto:Boolean)=CaptionRef(lang,auto,false,
            ctx.assets.open("sample/$lang.ttml").bufferedReader().use{it.readText()})
        val refs=when(kind){
            "auto"->listOf(inline("en",true))
            "vi"->listOf(inline("vi",false))
            "limited"->{
                val port=File(ctx.cacheDir,"f2-port").readText().toInt()
                listOf("en","vi").map{CaptionRef(it,false,true,"https://localhost:$port/$it.ttml")}
            }
            "failed"->{
                val port=File(ctx.cacheDir,"f2-port").readText().toInt()
                listOf(CaptionRef("en",false,true,"https://localhost:$port/en.ttml"))
            }
            else->emptyList()
        }
        return Video(id,"F2: $kind","asset:///sample/video.mp4",null,false,null,null,pendingCaptions=refs)
    }
}
