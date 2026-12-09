package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SubscriptionImportTest {
    private val idChars=('0'..'9')+('A'..'Z')+('a'..'z')+'_'+'-'
    private val ids=Arb.list(Arb.element(idChars),22..22).map { "UC"+it.joinToString("") }
    // Titles exercise every CSV special: commas, quotes, line breaks and Vietnamese text.
    private val titles=Arb.list(Arb.element(listOf("BBC",","," ","\"","\n","\r\n","Tiếng Anh","học","x","'","😀")),1..8)
        .map { it.joinToString("").trim().ifEmpty { "x" } }
    private val channels=Arb.list(Arb.bind(ids,titles) { id,title -> ImportedChannel(id,title) },0..25)

    private fun field(s:String)=if(s.any { it==',' || it=='"' || it=='\n' || it=='\r' }) "\"" + s.replace("\"","\"\"") + "\"" else s

    @Test fun takeoutFileWithLocalizedHeader() {
        val text="\uFEFFID kênh,URL kênh,Tiêu đề kênh\r\n" +
            "UCHaHD477h-FeBbVh9Sh7syA,http://www.youtube.com/channel/UCHaHD477h-FeBbVh9Sh7syA,BBC Learning English\r\n" +
            ",http://www.youtube.com/channel/UCz4tgANd4yy8Oe0iXCdSWfA,\"Rachel's English, \"\"US\"\"\"\r\n" +
            "not a channel,,Broken\r\n" +
            "\r\n"
        assertEquals(ImportedList(listOf(ImportedChannel("UCHaHD477h-FeBbVh9Sh7syA","BBC Learning English"),
            ImportedChannel("UCz4tgANd4yy8Oe0iXCdSWfA","Rachel's English, \"US\"")),1),SubscriptionImport.parse(text))
    }

    @Test fun newPipeExportKeepsOnlyYoutube() {
        val text="""{"app_version":"0.27.6","app_version_int":1002,"subscriptions":[
            {"service_id":0,"url":"https://www.youtube.com/channel/UCHaHD477h-FeBbVh9Sh7syA","name":"BBC Learning English"},
            {"service_id":1,"url":"https://soundcloud.com/someone","name":"Someone"},
            {"service_id":0,"url":"https://www.youtube.com/@handleonly","name":"Handle"},
            {"service_id":0,"url":"https://www.youtube.com/channel/UCHaHD477h-FeBbVh9Sh7syA","name":"Duplicate"}]}"""
        assertEquals(ImportedList(listOf(ImportedChannel("UCHaHD477h-FeBbVh9Sh7syA","BBC Learning English")),2),SubscriptionImport.parse(text))
    }

    @Test fun unknownFilesAreRefused() {
        for(text in listOf("","\uFEFF","{}","{\"subscriptions\":3}","[1,2]x","{broken")) {
            assertThrows(text,ImportFormatException::class.java) { SubscriptionImport.parse(text) }
        }
    }

    @Test fun takeoutRoundTripsAnyChannelList() { runBlocking {
        checkAll(PropTestConfig(seed=20261209),channels,Arb.boolean(),Arb.boolean(),Arb.int(0..2)) { list,bom,crlf,idColumn ->
            val eol=if(crlf) "\r\n" else "\n"
            val rows=list.map { c ->
                // Takeout always fills the ID; older exports may only carry it in the URL.
                val id=if(idColumn==0) "" else c.id
                listOf(id,"http://www.youtube.com/channel/${c.id}",c.name).joinToString(",",transform=::field)
            }
            val text=(if(bom) "\uFEFF" else "")+(listOf("Channel Id,Channel Url,Channel Title")+rows).joinToString(eol)+eol
            if(list.isEmpty()) assertThrows(ImportFormatException::class.java) { SubscriptionImport.parse(text) }
            else assertEquals(ImportedList(list.distinctBy { it.id },0),SubscriptionImport.parse(text))
        }
    } }

    @Test fun newPipeRoundTripsAnyChannelList() { runBlocking {
        val services=Arb.list(Arb.int(0..3),0..25)
        checkAll(PropTestConfig(seed=20261209),channels,services) { list,serviceIds ->
            val rows=list.mapIndexed { i,c -> Triple(serviceIds.getOrElse(i) { 0 },c.id,c.name) }
            val json=JSONObject().put("subscriptions",JSONArray(rows.map { (service,id,title) ->
                JSONObject().put("service_id",service).put("url","https://www.youtube.com/channel/$id").put("name",title)
            }))
            val expected=rows.filter { it.first==0 }.map { ImportedChannel(it.second,it.third) }.distinctBy { it.id }
            assertEquals(ImportedList(expected,rows.count { it.first!=0 }),SubscriptionImport.parse(json.toString()))
        }
    } }

    @Test fun csvMatchesAReferenceWriter() { runBlocking {
        val cells=Arb.list(Arb.list(Arb.string(0..12),1..5),1..8)
        checkAll(PropTestConfig(seed=20261209,iterations=2000),cells) { table ->
            val text=table.joinToString("\r\n") { row -> row.joinToString(",") { "\"" + it.replace("\"","\"\"") + "\"" } }
            assertEquals(table,SubscriptionImport.csv(text))
        }
    } }

    @Test fun arbitraryTextNeverEscapesTheFormatError() { runBlocking {
        checkAll(PropTestConfig(seed=20261209,iterations=2000),Arb.string(0..200)) { text ->
            try {
                val found=SubscriptionImport.parse(text)
                found.channels.forEach { assert(ChannelRef.id.matches(it.id) && it.name.isNotBlank()) }
            } catch(_:ImportFormatException) {}
        }
    } }
}
