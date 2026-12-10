package org.openlearntube

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.text.Normalizer

/**
 * One meaning offered for a looked-up word. [base] and [relation] name the headword a form borrows
 * this meaning and its [ipa] from, such as "rule" and "dạng chia của rule" for "rules".
 */
data class Entry(
    val gloss:String,
    val ipa:String,
    val source:String,
    val note:String,
    val pos:String="",
    val base:String?=null,
    val relation:String?=null,
    /** Rare, archaic, poetic or religious; listed after everyday meanings. */
    val marginal:Boolean=false,
    /**
     * A line such as "Số nhiều của street" whose headword's meanings are listed instead. It stays
     * so cards saved with it, and the spelling's own pronunciation, still match; it is never offered.
     */
    val pointer:Boolean=false,
    /** What a verb meaning takes after it in the lexicon's examples; empty when they say too little. */
    val usage:Set<Complement> = emptySet(),
)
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
        }
        // A headword a form points to, such as "rule" for "rules", is read by its lower-cased spelling.
        return resolveSenses(key) { word ->
            (if(word==key) raw else entry(Normalizer.normalize(word.lowercase(Locale.ROOT),Normalizer.Form.NFC)))
                ?.let(::parseSenses).orEmpty()
        }
    }
}
