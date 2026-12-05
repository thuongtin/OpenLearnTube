package org.openlearntube

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import java.io.File
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.text.Normalizer

data class Entry(val gloss:String,val ipa:String,val source:String,val note:String)
class Dictionary(private val ctx:Context) {
    private val db by lazy {
        val file = File(ctx.noBackupFilesDir,"en-vi-72c1f2a1.sqlite")
        synchronized(Dictionary::class.java) {
            if(!file.exists()) {
                val tmp=File(file.parentFile,file.name+".part")
                try {
                    val digest=MessageDigest.getInstance("SHA-256")
                    ctx.assets.open("dictionary/en-vi.archive").use { input ->
                        DigestInputStream(GZIPInputStream(input),digest).use { src -> tmp.outputStream().use { src.copyTo(it) } }
                    }
                    check(digest.digest().joinToString("") { "%02x".format(it) }=="72c1f2a11a9d2ee48e76987476d994764dde4fea4d9b43329dc1dedf1bec1f3f")
                    check(tmp.renameTo(file))
                } finally { tmp.delete() }
            }
        }
        SQLiteDatabase.openDatabase(file.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
    }
    // Share the same verified materialization as lookup, including its retry on a failed lazy initializer.
    internal fun prepare() { check(db.isOpen) }
    fun lookup(term:String):List<Entry> {
        val key=Normalizer.normalize(term.trim().lowercase(Locale.ROOT),Normalizer.Form.NFC)
        fun entry(word:String):String? =
            db.rawQuery("SELECT data FROM entries WHERE word=?",arrayOf(word)).use { if(it.moveToFirst()) it.getString(0) else null }
        // Prefer a literal entry if the bundled lexicon has one; normalize only on a miss.
        val raw=entry(key) ?: run {
            val laidOut=collapseStudyWhitespace(key)
            sequenceOf(laidOut,laidOut.replace('’','\''),laidOut.replace('\'','’'))
                .distinct().filter{it!=key}.mapNotNull(::entry).firstOrNull()
        } ?: return emptyList()
        val arr=JSONArray(raw)
        return buildList {
            for(i in 0 until arr.length()) {
                val e=arr.getJSONObject(i); val ipa=e.optJSONArray("ipa")?.optJSONObject(0)?.optString("text").orEmpty()
                val senses=e.getJSONArray("senses")
                for(j in 0 until senses.length()) {
                    val g=senses.getJSONObject(j).getJSONArray("glosses")
                    for(k in 0 until g.length()) add(Entry(g.getString(k),ipa,e.optString("sourceUrl"),e.optString("editorialNote")))
                }
            }
        }.distinct()
    }
}
