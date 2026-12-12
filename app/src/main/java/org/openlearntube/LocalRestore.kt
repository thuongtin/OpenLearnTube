package org.openlearntube

import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.*
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.Callable

/** OLT v1 is a bounded logical document, never a SQLite database, SQL, URI or filesystem archive. */
internal object LocalRestore {
    private const val LIMIT = 4 * 1024 * 1024
    private const val MAX_ROWS = 20000
    private const val MAX_TEXT = 64 * 1024
    private val header = byteArrayOf(79, 76, 84, 82, 1, 2)
    data class Table(val name: String, val columns: String, val types: String, val order: String)
    val tables = listOf(
        Table("Bookmark", "id,title", "ss", "id"),
        Table("Lesson", "id,title,position,opened", "ssii", "id"),
        Table("CaptionTrack", "source,language,auto,format", "ssis", "source,language"),
        Table("Cue", "source,language,ordinal,start,end,text", "ssiiis", "source,language,ordinal"),
        Table("Card", "id,source,title,start,end,sentence,lo,hi,gloss,createdDay", "issiisiisi", "id"),
        Table("ReviewState", "card,due,streak,days,ease,revision", "iiiidi", "card"),
        Table("ReviewEvent", "id,card,revision,quality,day,at", "iiiiii", "id"),
        Table("OfflinePack", "source,kind,directory,title", "ssss", "source,kind")
    )
    data class Receipt(val counts: List<Int>, val digest: String) {
        fun display() = tables.zip(counts).joinToString(" · ") { (t,n) -> "${t.name}: $n" } + "\nSHA-256: $digest" +
            (if (counts.last() > 0) "\nGói offline chỉ nằm trên máy này, không thuộc tài liệu khôi phục nên không tính vào SHA-256." else "")
    }
    class Occupied : IllegalStateException()
    private fun hash(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b)
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun first(db: SupportSQLiteDatabase, sql: String) = db.query(sql).use { it.moveToFirst() }
    private fun counts(db: SupportSQLiteDatabase) = tables.map { t ->
        db.query("SELECT count(*) FROM ${t.name}").use { it.moveToFirst(); val n=it.getLong(0); require(n in 0..MAX_ROWS.toLong()); n.toInt() }
    }
    // Canonical order/encoding is shared with the local converter. Compare against rows read back
    // from SQLite, not just the bytes accepted by the parser. The digest is not a signature.
    // Offline packs are device-local media state that an OLT v1 document never carries, so the
    // digest always encodes them as zero rows. Import stays strict; inspecting a library that
    // has downloaded packs reports their count beside a digest that still matches the document.
    private val notesHeader=byteArrayOf(79,76,84,82,1,5)
    private fun layout(notes:Boolean)=if(!notes) tables else tables.map {
        if(it.name=="Card") it.copy(columns=it.columns+",note",types=it.types+"s") else it
    }
    private fun receipt(db: SupportSQLiteDatabase, allowPacks: Boolean = false): Receipt {
        val ns=counts(db); require(ns.dropLast(1).sum() <= MAX_ROWS && (allowPacks || ns.last()==0))
        val bytes=ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            for ((k,t) in layout(first(db,"SELECT 1 FROM Card WHERE note<>'' LIMIT 1")).withIndex()) {
                if (t.name=="OfflinePack") { out.writeInt(0); continue }
                out.writeInt(ns[k])
                db.query("SELECT ${t.columns} FROM ${t.name} ORDER BY ${t.order}").use { c ->
                    while(c.moveToNext()) for ((i,type) in t.types.withIndex()) {
                        when(type) {
                            'i' -> out.writeLong(c.getLong(i))
                            'd' -> out.writeDouble(c.getDouble(i))
                            else -> { val b=c.getString(i).toByteArray(Charsets.UTF_8); require(b.size<=MAX_TEXT);out.writeInt(b.size);out.write(b) }
                        }
                        require(bytes.size()<=LIMIT)
                    }
                }
            }
        }
        return Receipt(ns,hex(hash(bytes.toByteArray())))
    }
    fun inspect(room: StudyDb): Receipt = room.runInTransaction(Callable { receipt(room.openHelper.writableDatabase, allowPacks = true) })
    private fun readBounded(input:InputStream):ByteArray {
        val out=ByteArrayOutputStream(); val buf=ByteArray(8192)
        while(true){val n=input.read(buf); if(n<0)break;require(n>0 && out.size()+n<=LIMIT+38);out.write(buf,0,n)}
        return out.toByteArray()
    }
    private val sourceId=Regex("[A-Za-z0-9_-]{1,128}")
    private fun validate(t:String,r:Array<Any>) {
        fun n(i:Int)=r[i] as Long
        fun s(i:Int)=r[i] as String
        fun id(i:Int)=sourceId.matches(s(i))
        fun key(i:Int)=n(i) in 1 until Long.MAX_VALUE
        fun small(i:Int)=n(i) in 0 until Int.MAX_VALUE.toLong()
        fun span(a:Int,b:Int)=n(a)>=0 && n(b)>n(a)
        fun lang(i:Int)=s(i)=="en" || s(i)=="vi"
        require(when(t) {
            "Bookmark" -> id(0)
            "Lesson" -> id(0) && n(2)>=0 && n(3)>=0
            "CaptionTrack" -> id(0) && lang(1) && n(2) in 0..1 && s(3)=="ttml"
            "Cue" -> id(0) && lang(1) && small(2) && span(3,4) && s(5).isNotBlank()
            "Card" -> key(0) && id(1) && span(3,4) && n(6)>=0 && n(6)<n(7) && n(7)<=s(5).length && n(9)>=0
            "ReviewState" -> key(0) && n(1)>=0 && small(2) && small(3) && (r[4] as Double).let { it.isFinite() && it>=1.3 } && small(5)
            "ReviewEvent" -> key(0) && key(1) && small(2) && n(3) in listOf(2L,3L,5L) && n(4)>=0 && n(5)>=0
            else -> false
        })
    }
    fun import(room:StudyDb,input:InputStream):Receipt {
        val wire=readBounded(input)
        require(wire.size>=38)
        val notes=wire.copyOfRange(0,6).contentEquals(notesHeader)
        require(notes || wire.copyOfRange(0,6).contentEquals(header))
        val body=wire.copyOfRange(38,wire.size);val expected=hash(body)
        require(MessageDigest.isEqual(wire.copyOfRange(6,38),expected))
        return room.runInTransaction(Callable {
            val db=room.openHelper.writableDatabase
            if(tables.any { first(db,"SELECT 1 FROM ${it.name} LIMIT 1") })throw Occupied()
            var total=0
            DataInputStream(ByteArrayInputStream(body)).use { data ->
                for(t in layout(notes)){
                    val count=data.readInt();require(count in 0..MAX_ROWS-total && (t.name!="OfflinePack" || count==0));total+=count
                    val insert="INSERT INTO ${t.name} (${t.columns}) VALUES ("+t.types.map{"?"}.joinToString(",")+")"
                    repeat(count){
                        val row=Array<Any>(t.types.length) { i -> when(t.types[i]){
                            'i' -> data.readLong()
                            'd' -> data.readDouble()
                            else -> {val n=data.readInt();require(n in 0..minOf(MAX_TEXT,data.available()));val b=ByteArray(n);data.readFully(b);Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString()}
                        } }
                        validate(t.name,row);db.execSQL(insert,row)
                    }
                }
                require(data.read()==-1)
            }
            require(!first(db,"PRAGMA foreign_key_check"))
            require(!first(db,"SELECT 1 FROM Cue c LEFT JOIN CaptionTrack t ON t.source=c.source AND t.language=c.language WHERE t.source IS NULL LIMIT 1"))
            require(!first(db,"SELECT 1 FROM Card c LEFT JOIN ReviewState s ON s.card=c.id WHERE s.card IS NULL LIMIT 1"))
            require(!first(db,"SELECT 1 FROM ReviewEvent e JOIN ReviewState s ON e.card=s.card WHERE e.revision>=s.revision LIMIT 1"))
            require(db.query("PRAGMA integrity_check(1)").use { it.moveToFirst() && it.getString(0)=="ok" })
            receipt(db).also { require(it.digest==hex(expected)) }
        })
    }
}
