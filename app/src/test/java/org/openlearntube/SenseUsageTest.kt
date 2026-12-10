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

    @Test fun anOptionalWordIsReadAsLeftOut() {
        // "to wring [out] water" shows wring taking water; "for (to) somebody" reads "for somebody".
        assertEquals(setOf(Complement.OBJECT),usageOf("wring",listOf("to wring [out] water","to wring [out] clothes")))
        assertEquals(setOf(Complement.OBJECT,Complement("for")),
            usageOf("provide",listOf("to provide something for (to) somebody","to provide (for) a family","to provide for a family")))
    }

    @Test fun aPassiveExampleSaysNothingAboutTheObject() {
        assertEquals(emptySet<Complement>(),usageOf("beset",listOf("to be beset with foes on every side","to be beset with cares")))
        assertEquals(emptySet<Complement>(),usageOf("wring",listOf("the clothes were wrung out","it got badly wrung out")))
        // A progressive is not passive: "is providing for" still shows "for".
        assertEquals(setOf(Complement("for")),usageOf("provide",listOf("he is providing for them","we were providing for all")))
    }

    @Test fun aParticleBeforeAnotherWordIsReadWithIt() {
        // "heap up stones" takes stones; "up" alone would make it look like a verb without an object.
        assertEquals(emptySet<Complement>(),usageOf("heap",listOf("to heap up stones","to heap up riches")))
        assertEquals(setOf(Complement.OBJECT),usageOf("give",listOf("to give back the book","to give up the fight")))
        // A particle at the end, or before a phrase of its own, still shows what the verb takes.
        assertEquals(setOf(Complement("away")),usageOf("run",listOf("to run away","to run away from home")))
        assertEquals(setOf(Complement("up")),usageOf("heap",listOf("to heap up","it heaped up and spilled")))
        // "come back home" says nothing, so one telling example is too few.
        assertEquals(emptySet<Complement>(),usageOf("come",listOf("to come back home","to come back")))
        // A preposition before its own object stays a preposition: "provide for a family".
        assertEquals(setOf(Complement("for")),usageOf("provide",listOf("to provide for a family","to provide for them")))
    }

    @Test fun aClauseAfterTheVerbIsNotAnObject() {
        assertNull(complementAt(words("We agree the proposal is reasonable"),1))
        assertNull(complementAt(words("I think the new plan isn't fair"),1))
        assertNull(complementAt(words("They say the team will win."),1))
        assertEquals(Complement.OBJECT,complementAt(words("Grammar provides a system of rules"),1))
        assertEquals(Complement.OBJECT,complementAt(words("Grammar provides a system that is simple"),1))
        assertEquals(Complement.OBJECT,complementAt(words("They gave the kids a book"),1))
    }

    @Test fun aDegreePhraseIsNotAnObject() {
        assertNull(complementAt(words("They swim a lot"),1))
        assertNull(complementAt(words("They rest a little."),1))
        assertNull(complementAt(words("We talked a great deal yesterday"),1))
        assertNull(complementAt(words("It helps a little bit"),1))
        // "of" makes the phrase an amount of something the verb takes.
        assertEquals(Complement.OBJECT,complementAt(words("They drink a lot of water"),1))
        assertEquals(Complement.OBJECT,complementAt(words("Grammar provides a little of everything"),1))
        assertEquals(Complement.OBJECT,complementAt(words("They swim a race"),1))
    }

    @Test fun aMannerPhraseIsNotAnObject() {
        assertNull(complementAt(words("They jump this way"),1))
        assertNull(complementAt(words("They jump the same way."),1))
        assertNull(complementAt(words("We walked a long distance"),1))
        assertEquals(Complement.OBJECT,complementAt(words("They learn the way of the sea"),1))
        assertEquals(Complement.OBJECT,complementAt(words("We eat a little bit of bread"),1))
    }

    @Test fun anExampleThatMayHaveAnObjectKeepsTheMeaningOpen() {
        // "sniff up fresh air" may take air as its object, so two "at" examples do not make the
        // smelling meaning one without an object.
        assertEquals(emptySet<Complement>(),
            usageOf("sniff",listOf("to sniff at a flower","to sniff up fresh air","to sniff at someone's calves")))
        assertEquals(setOf(Complement("at")),usageOf("sniff",listOf("to sniff at a flower","to sniff at someone's calves")))
        // A particle before a determiner shows the object outright: "give back the book".
        assertEquals(setOf(Complement("for"),Complement.OBJECT),usageOf("give",listOf("to give for charity","to give back the book")))
        // Unless the phrase says when: "come back the next day" shows nothing about an object.
        assertEquals(emptySet<Complement>(),usageOf("come",listOf("to come back the next day","to come in")))
    }

    @Test fun anAdjunctAfterADeterminerNeverReadsAsAnObject(): Unit = runBlocking {
        val determiners=listOf("a","the","this","that","every","some","another")
        val between=listOf("","same ","long ","whole ","great ","good ")
        checkAll(500,PropTestConfig(seed=20261210),Arb.element(determiners),Arb.element(between),Arb.element(mannerWords.toList()),
            Arb.element(listOf("","more","today",".","and then"))) { d,b,m,a ->
            val sentence="they jump $d $b$m $a".replace("  "," ").replace(" .",".").trim()
            if(d!="that") assertNull(sentence,complementAt(words(sentence),1))
            // With "of" after it, an amount of something is what the verb takes.
            if(d!="that" && m!="little") assertEquals(Complement.OBJECT,complementAt(words("they eat $d $b$m of bread"),1))
        }
    }

    @Test fun aDegreePhraseNeverReadsAsAnObject(): Unit = runBlocking {
        val phrases=listOf("a lot","a little","a bit","a little bit","a great deal","a good deal","a whole lot","a tad")
        val after=listOf("",".","more","today","and then","harder")
        checkAll(300,PropTestConfig(seed=20261210),Arb.element(phrases),Arb.element(after)) { p,a ->
            assertNull(complementAt(words("they swim $p $a".replace(" .",".").trim()),1))
        }
    }

    @Test fun aPhraseFollowedByAVerbNeverReadsAsAnObject(): Unit = runBlocking {
        val determiners=listOf("a","the","this","my","their","some","every")
        val between=listOf("","new ","whole ")
        val nouns=listOf("proposal","plan","team","rules","answer")
        val verbs=listOf("is","are","was","were","will","can","must","has","did","isn't","won't","can't")
        checkAll(500,PropTestConfig(seed=20261210),Arb.element(determiners),Arb.element(between),Arb.element(nouns),Arb.element(verbs)) { d,b,n,v ->
            assertNull(complementAt(words("we agree $d $b$n $v right".replace("  "," ")),1))
        }
    }

    @Test fun aTimePhraseIsNotAnObject() {
        assertNull(complementAt(words("I rest every afternoon"),1))
        assertNull(complementAt(words("They swim every day."),1))
        assertNull(complementAt(words("We met this morning"),1))
        assertNull(complementAt(words("He left the next day"),1))
        assertEquals(Complement.OBJECT,complementAt(words("We wring the towel out"),1))
        assertEquals(Complement.OBJECT,complementAt(words("They beset the city"),1))
    }

    @Test fun aDeterminerBeforeATimeWordNeverReadsAsAnObject(): Unit = runBlocking {
        val determiners=listOf("a","the","this","every","each","last","some","many","another")
        val between=listOf("","next ","whole ","single ","other ")
        checkAll(500,PropTestConfig(seed=20261210),Arb.element(determiners),Arb.element(between),Arb.element(timeWords.toList())) { d,b,t ->
            assertNull(complementAt(words("they swim $d $b$t".replace("  "," ").trim()),1))
        }
    }

    @Test fun repeatedMeaningsAreOfferedOnce() {
        val base=Entry("Số.","","src","","noun")
        val merged=mergeRepeats(listOf(base.copy(usage=setOf(Complement("of"))),base.copy(gloss="Đếm."),
            base.copy(usage=setOf(Complement.OBJECT)),base.copy(ipa="other")))
        // The first place stays, a line with another pronunciation stays apart, and the usages join.
        assertEquals(listOf("Số.","Đếm.","Số."),merged.map { it.gloss })
        assertEquals(setOf(Complement("of"),Complement.OBJECT),merged[0].usage)
        // A line that shows nothing leaves the meaning without evidence, so it is never put later.
        assertEquals(emptySet<Complement>(),mergeRepeats(listOf(base.copy(usage=setOf(Complement("of"))),base)).single().usage)
    }

    @Test fun mergingKeepsEveryChoiceAndNeverMakesOneUnfit(): Unit = runBlocking {
        val complements=listOf(Complement.OBJECT,Complement("for"),Complement("of"))
        val line=Arb.bind(Arb.element("a","b","c"),Arb.element("verb","noun"),Arb.list(Arb.element(complements),0..2)) { g,pos,u ->
            Entry(g,"","","",pos,usage=u.toSet())
        }
        checkAll(1000,PropTestConfig(seed=20261210),Arb.list(line,0..8)) { lines ->
            val merged=mergeRepeats(lines)
            val keys=lines.map { it.copy(usage=emptySet()) }
            assertEquals(keys.distinct(),merged.map { it.copy(usage=emptySet()) })
            for(m in merged) {
                val same=lines.filter { it.copy(usage=emptySet())==m.copy(usage=emptySet()) }
                // Unfit only when every repeat was unfit on its own.
                if(m.unfitFor(Complement.OBJECT)) assertTrue(same.all { it.unfitFor(Complement.OBJECT) })
            }
        }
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
        // Only separators go: a meaning that starts with "s" keeps it.
        assertEquals("sự ngược đãi",tidyGloss("sự ngược đãi"))
        assertEquals("so sánh hơn của able",tidyGloss("so sánh hơn của able"))
        assertEquals("sự ngược đãi",tidyGloss("; sự ngược đãi"))
        assertEquals("able",formOf(tidyGloss("so sánh hơn của able"))?.base)
        assertTrue(entries.none { it.gloss.startsWith(";") })
    }

    @Test fun tidyingKeepsTheRestOfAMeaning(): Unit = runBlocking {
        val text=Arb.list(Arb.element(listOf(' ',';',',',':','a','s','S','\\','(',')','.','đ','ư')),0..12).map { it.joinToString("") }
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
