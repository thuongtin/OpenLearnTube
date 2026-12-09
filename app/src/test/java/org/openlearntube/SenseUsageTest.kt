package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Which complement a verb meaning takes, read from the lexicon's examples, and how it orders meanings. */
class SenseUsageTest {
    private fun sense(gloss:String,vararg examples:String)=JSONObject().put("glosses",JSONArray().put(gloss)).put("tags",JSONArray())
        .put("examples",JSONArray().apply { examples.forEach { put(JSONObject().put("text",it).put("translation","")) } })
    private fun entry(vararg senses:JSONObject)=JSONObject().put("word","provide").put("pos","verb")
        .put("senses",JSONArray().apply { senses.forEach { put(it) } }).put("ipa",JSONArray()).put("sourceUrl","")

    // The two bundled "provide" verbs, as the lexicon stores them.
    private val provide=JSONArray()
        .put(entry(sense("Chuẩn bị đầy đủ, dự phòng.","to provide for entertainment","to provide against an attack"),
            sense("Cung cấp, chu cấp; lo cái ăn, cái mặc cho."),
            sense("Lo liệu cho.","to provide for a large family")))
        .put(entry(sense("Cung cấp, kiếm cho.","to provide someone with something","to provide something for (to) somebody"),
            sense("Quy định.","to provide that"),
            sense("; (tôn giáo) (+ to) Chỉ định, bổ nhiệm (ai vào một thánh chức có lộc).")))
        .toString()
    private val entries=parseSenses(provide).map { Entry(it.gloss,it.ipa,it.source,it.note,it.pos,marginal=marginal(it.gloss,it.tags),usage=it.usage) }
    private fun words(sentence:String)=sentence.split(' ')

    @Test fun examplesShowWhatAMeaningTakes() {
        assertEquals(setOf(Complement("for"),Complement("against")),
            usageOf("provide",listOf("to provide for entertainment","to provide against an attack")))
        // Inflected spellings and capitals count; "with" after the object does not hide it.
        assertEquals(setOf(Complement.OBJECT),usageOf("provide",listOf("She Provides someone with food","providing them")))
        assertEquals(setOf(Complement.OBJECT,Complement("that")),usageOf("supply",listOf("it supplied the town","to supply that")))
    }

    @Test fun oneExampleSaysTooLittle() {
        assertEquals(emptySet<Complement>(),usageOf("provide",listOf("to provide for a large family")))
        // Examples without the headword, or with nothing telling after it, do not count.
        assertEquals(emptySet<Complement>(),usageOf("provide",listOf("to provide","they arrive","to provide and serve")))
    }

    @Test fun onlyAClearDirectObjectIsRead() {
        assertEquals(Complement.OBJECT,complementAt(words("Grammar provides a system of rules"),1))
        assertEquals(Complement.OBJECT,complementAt(words("we provide them"),1))
        // "that" may be a determiner or open a clause; a preposition or the sentence end says nothing.
        assertNull(complementAt(words("The law provides that everyone votes"),2))
        assertNull(complementAt(words("They provide for their family"),1))
        assertNull(complementAt(words("We provide"),1))
        assertNull(complementAt(words("Grammar provides structure"),1))
    }

    @Test fun aDirectObjectPutsMeaningsWithoutOneLater() {
        val next=complementAt(words("Grammar provides a system of rules"),1)
        val ranked=rankSenses(entries,listOf("verb"),next)
        assertEquals("Cung cấp, chu cấp; lo cái ăn, cái mặc cho.",ranked.first().gloss)
        // "provide for", "provide against" is kept, after every verb meaning that may take an object.
        assertEquals(listOf("Cung cấp, chu cấp; lo cái ăn, cái mặc cho.","Lo liệu cho.","Cung cấp, kiếm cho.","Quy định.",
            "Chuẩn bị đầy đủ, dự phòng.","(tôn giáo) (+ to) Chỉ định, bổ nhiệm (ai vào một thánh chức có lộc)."),ranked.map { it.gloss })
    }

    @Test fun withoutADirectObjectTheStoredOrderStays() {
        val stored=rankSenses(entries,listOf("verb"))
        assertEquals("Chuẩn bị đầy đủ, dự phòng.",stored.first().gloss)
        assertEquals(stored,rankSenses(entries,listOf("verb"),complementAt(words("They provide for their family"),1)))
        assertEquals(stored,rankSenses(entries,listOf("verb"),Complement("for")))
    }

    @Test fun aNounMeaningIsNeverMovedByAnObject() {
        val noun=Entry("Sự dự phòng.","","","","noun",usage=setOf(Complement("for")))
        assertFalse(noun.unfitFor(Complement.OBJECT))
        assertTrue(noun.copy(pos="verb").unfitFor(Complement.OBJECT))
        assertFalse(noun.copy(pos="verb",usage=emptySet()).unfitFor(Complement.OBJECT))
    }

    @Test fun separatorsLeftAtTheStartOfAMeaningGo() {
        assertEquals("(tôn giáo) (+ to) Chỉ định.",tidyGloss("; (tôn giáo) (+ to) Chỉ định."))
        assertEquals("Chỉ định; bổ nhiệm.",tidyGloss(" ;, :Chỉ định; bổ nhiệm."))
        assertEquals("Cung cấp.",tidyGloss("Cung cấp."))
        assertTrue(entries.none { it.gloss.startsWith(";") })
    }

    @Test fun tidyingKeepsTheRestOfAMeaning(): Unit = runBlocking {
        val text=Arb.list(Arb.element(listOf(' ',';',',',':','a','(',')','.','đ','ư')),0..12).map { it.joinToString("") }
        checkAll(2000,PropTestConfig(seed=20261210),text) { raw ->
            val tidy=tidyGloss(raw)
            assertTrue(raw.endsWith(tidy))
            assertFalse(tidy.firstOrNull() in listOf(' ',';',',',':'))
            assertEquals(tidy,tidyGloss(tidy))
            // Only leading separators go.
            assertEquals(raw.trimStart(' ',';',',',':'),tidy)
        }
    }

    @Test fun anObjectOnlyMovesVerbsWhoseExamplesNeverTakeOne(): Unit = runBlocking {
        val complements=listOf(Complement.OBJECT,Complement("for"),Complement("against"),Complement("that"))
        val usage=Arb.list(Arb.element(complements),0..3).map { it.toSet() }
        val meaning=Arb.bind(Arb.element("verb","noun"),usage,Arb.boolean()) { pos,u,rare ->
            Entry("m","","","",pos,marginal=rare,usage=u)
        }
        checkAll(1000,PropTestConfig(seed=20261210),Arb.list(meaning,0..8),Arb.element(complements).orNull(),
            Arb.element(listOf("verb"),listOf("noun","verb")).orNull()) { list,next,expected ->
            val numbered=list.mapIndexed { i,e -> e.copy(gloss="m$i") }
            val ranked=rankSenses(numbered,expected,next)
            val plain=rankSenses(numbered,expected)
            // Nothing is added or dropped.
            assertEquals(plain.toSet(),ranked.toSet())
            assertEquals(numbered.size,ranked.size)
            // Meanings that fit the object keep their relative order, and so do those that do not.
            assertEquals(plain.filterNot { it.unfitFor(next) },ranked.filterNot { it.unfitFor(next) })
            assertEquals(plain.filter { it.unfitFor(next) },ranked.filter { it.unfitFor(next) })
            if(next!=Complement.OBJECT) assertEquals(plain,ranked)
        }
    }
}
