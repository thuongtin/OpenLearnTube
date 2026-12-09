package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class QuizChoicesTest {
    // Excerpts of the bundled EN-VI senses (en-vi-72c1f2a1), copied verbatim.
    private val bundled = mapOf(
        "train" to listOf("Xe lửa.", "Đoàn; đoàn tuỳ tùng.", "Dòng, dãy, chuỗi, hạt.", "Dạy, dạy dỗ, rèn luyện, huấn luyện; đào tạo.", "Đi xe lửa."),
        "ticket" to listOf("Vé.", "Giấy (giấy phép, giấy mời... ).", "Bông, phiếu.", "Thẻ, biển.", "Phát vé, phát phiếu."),
        "water" to listOf("Nước.", "Tặng nước (cho động vật).", "Như pee, đi đái."),
        "car" to listOf("Xe ô tô; xe.", "Toa (xe lửa, xe điện).", "Buồng thang máy.", "Xe, xa."),
        "automobile" to listOf("Xe ô tô."),
        "big" to listOf("To, lớn.", "Quan trọng.", "Hào hiệp, phóng khoáng, rộng lượng."),
        "large" to listOf("Rộng, lớn, to.", "Rộng rãi.", "Rộng lượng, hào phóng."),
        "cat" to listOf("Con mèo.", "Thú thuộc giống mèo (sư tử, hổ, báo...)."),
        "sister" to listOf("Chị, em gái.", "Nữ tu sĩ, ni cô."),
        "apple" to listOf("Quả táo, quả táo tây. [từ thế kỷ IX]", "Thứ gì đó giống với quả táo (tây), như quả địa cầu, quả bóng hay bầu ngực."),
        "sofa" to listOf("Ghế xôfa, ghế trường kỷ."),
        "couch" to listOf("Trường kỷ, đi văng.", "Giường."),
        "vehicle" to listOf("Xe, xe cộ.", "Phương tiện giao thông và vận tải (nói chung)"),
        "bicycle" to listOf("Xe đạp.", "Đi xe đạp."),
        "jacket" to listOf("Áo vét tông (đành ông), áo vét (đàn bà).", "Cái bao, áo giữ nhiệt (bọc máy... ).",
            "Bìa bọc sách; (từ Mỹ, nghĩa Mỹ) bìa tài liệu chính thức.", "Da, bộ lông (súc vật); vỏ (khoai tây).",
            "Mặc áo vét tông cho, mặc áo vét cho.", "Bọc, bao.", "Sửa cho một trận."),
        "walk" to listOf("Sự đi bộ; sự bước.", "Sự dạo chơi.", "Cách đi, cách bước, dáng đi.", "Quãng đường (đi bộ).",
            "Đường, đường đi dạo chơi.", "Đường đi, vòng đi thường lệ.", "Cuộc đi bộ thi.",
            "Tầng lớp xã hội; nghề nghiệp; (từ Mỹ, nghĩa Mỹ) ngành, lĩnh vực hoạt động.", "Bãi rào (chăn nuôi); sân nuôi (gà vịt).",
            "Đi, đi bộ.", "Đi tản bộ.", "Hiện ra, xuất hiện (ma).", "Sống, ăn ở, cư xử.", "Đi, đi bộ, đi lang thang.",
            "Cùng đi với; bắt đi; tập cho đi, dắt đi, dẫn đi."),
        "mountain" to listOf("Núi.", "Núi, đống to."),
        "atmosphere" to listOf("Quyển khí.", "Không khí (nghĩa đen) & bóng.", "Atmôfe (đơn vị)."),
        "ambience" to listOf("Môi trường, không khí của một địa điểm."),
        "odour" to listOf(
            "Mùi (nghĩa đen) & (nghĩa bóng).", "Mùi thơm, hương thơm.", "Hơi hướng, dấu vết.", "Tiếng tăm.", "Cảm tình.",
            "(số nhiều) chất thơm, nước hoa.",
        ),
        "backstage" to listOf("Ở sau sân khấu, ở hậu trường (nghĩa đen) & (nghĩa bóng)."),
        "adding" to listOf("Dạng phân từ hiện tại và danh động từ (gerund) của add."),
        "abandoning" to listOf(
            "Dạng phân từ hiện tại và danh động từ (gerund) của abandon",
            "Việc ai hay cái gì đó bị bỏ rơi, từ bỏ, bỏ mặc.",
        ),
        "added" to listOf("Quá khứ và phân từ quá khứ của add"),
        "ezine" to listOf("Viết tắt của Electronic Magazine (Tạp chí điện tử)."),
        "yours" to listOf(
            "Cái của anh, cái của chị, cái của ngài, cái của mày; cái của các anh, cái của các chị, cái của các ngài, cái của chúng mày.",
            "Thân mến.",
        ),
        "sadden" to listOf("Làm (ai) buồn rầu, làm (ai) buồn bã."),
        "depress" to listOf(
            "Làm chán nản, làm ngã lòng; làm buồn, làm sầu não, làm phiền muộn.", "Làm giảm (giá), làm giảm sút; làm chậm trễ, làm đình trệ.",
            "Làm yếu đi, làm suy nhược.", "Ấn xuống, nén xuống, kéo xuống, đẩy xuống, hạ xuống.",
        ),
        "c" to listOf("100 (chữ số La Mã).", "Trăm đô la.", "Đô.", "Số lượng thứ ba đã biết.", "Côcain.",
            "Người thứ ba, vật thứ ba (trong giả thiết).", "Vật hình c."),
        "c/n" to listOf("Từ viết tắt từ chữ đầu với cách đọc từng chữ cái của credit note (“giấy báo có”)."),
        "c/ns" to listOf("Số nhiều của C/N"),
        "hundred" to listOf("Trăm.", "Trăm; hàng trăm.", "Hạt, khu vực (ở Anh)."),
        "jamming" to listOf("Dạng phân từ hiện tại và danh động từ (gerund) của jam."),
        "jam" to listOf("Mứt lỏng.", "Sự kẹp chặt, sự ép chặt.", "Đám đông chen chúc, đám đông tắc nghẽn.",
            "Làm tắc nghẽn (đường xá... ).", "Làm mắc kẹt, kẹt chặt, hãm kẹt lại; chêm, chèn."),
        "jam." to listOf("Dạng viết tắt của James"),
        "obstruct" to listOf("Làm tắc, làm bế tắc, làm nghẽn.", "Ngăn, che, lấp, che khuất.", "Cản trở, gây trở ngại.", "Làm tắc."),
        "apts." to listOf("Số nhiều của apt."),
        "apt." to listOf("Dạng viết tắt của apartment"),
        "apt" to listOf("Có khuynh hướng hay, dễ.", "Có khả năng, có thể.", "Thích hợp, đúng."),
        "apartment" to listOf("Căn phòng, buồng.", "Căn hộ: dãy buồng ở một tầng (cho một gia đình)."),
        "center" to listOf("(như) centre."),
        "centre" to listOf("Điểm giữa, tâm; trung tâm; trung khu; trung ương.", "Nhân vật trung tâm.", "Trung phong (bóng đá).", "Phái giữa."),
        "cafe" to listOf("Xem café"),
        "café" to listOf("Tiệm cà phê.", "Quán ăn.", "Tiệm rượu.", "Hộp đêm.", "Cà phê."),
        "add" to listOf("(+ up, together) cộng.", "Thêm vào, làm tăng thêm.", "Nói thêm.", "Kế vào, tính vào, gộp vào."),
        "hard copy" to listOf("Dạng in trên giấy của một tài liệu, trái ngược với phiên bản kỹ thuật số"),
    )
    private val lookups = mutableListOf<String>()
    private val dictionary: suspend (String) -> List<String>? = { lookups += it; bundled[it].orEmpty() }
    private var next = 1L
    private fun card(word: String, gloss: String, sentence: String = "Say $word now.") =
        sentence.indexOf(word).let { Card(id = next++, source = "s", title = "t", start = 0, end = 1, sentence = sentence,
            lo = it, hi = it + word.length, gloss = gloss, createdDay = 0) }
    private fun choices(target: Card, all: List<Card>, senses: suspend (String) -> List<String>? = dictionary) =
        runBlocking { QuizChoices.choices(target, all, senses) }

    @Test fun learnerGlossesForUnrelatedWordsMakeAQuestion() {
        val pickUp = card("pick up", "đón (ai đó)", "I'll pick up my sister at the station at six.")
        val ticket = card("ticket", "vé"); val train = card("train", "tàu hỏa"); val apple = card("apple", "quả táo")
        val got = choices(pickUp, listOf(pickUp, ticket, train, apple))
        assertEquals(3, got.size)
        assertTrue(pickUp.gloss in got)
        assertEquals(got, choices(pickUp, listOf(apple, train, ticket, pickUp)))
    }

    @Test fun synonymsAndSharedWordsAreNeverDistractors() {
        val car = card("car", "xe hơi"); val automobile = card("automobile", "ô tô")
        val big = card("big", "to"); val large = card("large", "rộng")
        val water = card("water", "nước"); val cat = card("cat", "con mèo")
        // "ô tô" repeats a bundled sense of car word for word, and "rộng" one of big's ("rộng lượng").
        assertEquals(setOf(car.gloss, water.gloss, cat.gloss), choices(car, listOf(car, automobile, water, cat)).toSet())
        assertEquals(setOf(big.gloss, water.gloss, cat.gloss), choices(big, listOf(big, large, water, cat)).toSet())
        assertTrue(choices(car, listOf(car, automobile, water)).isEmpty())
        // A distractor that repeats a whole word of the answer is rejected; a shared letter run is not.
        val train = card("train", "Xe lửa."); val bus = card("bus", "xe"); val coach = card("coach", "xe buýt")
        assertTrue(choices(train, listOf(train, bus, water)).isEmpty())
        assertEquals(setOf(train.gloss, coach.gloss, water.gloss), choices(train, listOf(train, coach, water)).toSet())
        val carriage = card("carriage", "toa tàu")
        assertEquals(setOf(big.gloss, carriage.gloss, cat.gloss), choices(big, listOf(big, carriage, cat)).toSet())
    }

    @Test fun synonymsSharingOnlyADictionarySenseAreNeverDistractors() {
        // The saved glosses share no word; only the bundled senses do ("ghế trường kỷ" and "trường kỷ").
        val sofa = card("sofa", "ghế sô pha"); val couch = card("couch", "ghế dài")
        val water = card("water", "Nước."); val cat = card("cat", "Con mèo.")
        assertTrue(choices(sofa, listOf(sofa, couch, water)).isEmpty())
        assertTrue(choices(couch, listOf(couch, sofa, water)).isEmpty())
        assertEquals(setOf(sofa.gloss, water.gloss, cat.gloss), choices(sofa, listOf(sofa, couch, water, cat)).toSet())
    }

    @Test fun sharedUsageLabelsAreNotSharedMeanings() {
        // jacket and walk share only the dictionary label "(từ Mỹ, nghĩa Mỹ)", never a translation.
        val jacket = card("jacket", "áo vét"); val walk = card("walk", "đi bộ"); val mountain = card("mountain", "núi")
        assertEquals(setOf(jacket.gloss, walk.gloss, mountain.gloss), choices(jacket, listOf(jacket, walk, mountain)).toSet())
        // A saved gloss copied with its label keeps the label on screen but not in the comparison.
        val walkLabelled = card("walk", "(từ Mỹ, nghĩa Mỹ) ngành")
        assertEquals(setOf(jacket.gloss, walkLabelled.gloss, mountain.gloss), choices(jacket, listOf(jacket, walkLabelled, mountain)).toSet())
        assertEquals(setOf("bìa bọc sách", "bìa tài liệu chính thức"), QuizChoices.fragments("Bìa bọc sách; (từ Mỹ, nghĩa Mỹ) bìa tài liệu chính thức."))
        assertEquals(setOf("ngựa"), QuizChoices.fragments("(nghĩa bóng; thông tục...) Ngựa ((cũng))."))
        // A qualifier that is not a usage label still counts, so a carriage of a train stays close to a train.
        assertEquals(setOf("toa", "xe lửa", "xe điện"), QuizChoices.fragments("Toa (xe lửa, xe điện)."))
        assertTrue(QuizChoices.fragments("(viết tắt)").isEmpty())
    }

    @Test fun aDroppedUsageLabelStillEndsTheMeaningBeforeIt() {
        // "Không khí (nghĩa đen) & bóng." still yields "không khí", which ambience repeats word for word.
        assertTrue("không khí" in QuizChoices.fragments("Không khí (nghĩa đen) & bóng."))
        val mountain = card("mountain", "Núi."); val cat = card("cat", "Con mèo.")
        for (gloss in listOf("Không khí (nghĩa đen) & bóng.", "Quyển khí.")) {
            val atmosphere = card("atmosphere", gloss); val ambience = card("ambience", "Môi trường, không khí của một địa điểm.")
            assertTrue(gloss, choices(atmosphere, listOf(atmosphere, ambience, mountain)).isEmpty())
            assertTrue(gloss, choices(ambience, listOf(ambience, atmosphere, mountain)).isEmpty())
            assertEquals(gloss, setOf(atmosphere.gloss, mountain.gloss, cat.gloss), choices(atmosphere, listOf(atmosphere, ambience, mountain, cat)).toSet())
        }
    }

    @Test fun aLiteralAndFigurativeNoteIsNotASharedMeaning() {
        // Both words end a sense with "(nghĩa đen) & (nghĩa bóng)"; the "&" between the labels is no meaning.
        assertEquals(setOf("mùi"), QuizChoices.fragments("Mùi (nghĩa đen) & (nghĩa bóng)."))
        assertEquals(setOf("ở sau sân khấu", "ở hậu trường"), QuizChoices.fragments("Ở sau sân khấu, ở hậu trường (nghĩa đen) & (nghĩa bóng)."))
        assertEquals(setOf("không khí"), QuizChoices.fragments("Không khí ((nghĩa đen) & (nghĩa bóng))."))
        assertTrue(QuizChoices.fragments("&").isEmpty())
        val odour = card("odour", "Mùi."); val backstage = card("backstage", "Ở sau sân khấu."); val mountain = card("mountain", "Núi.")
        assertEquals(setOf(odour.gloss, backstage.gloss, mountain.gloss), choices(odour, listOf(odour, backstage, mountain)).toSet())
        assertEquals(setOf(odour.gloss, backstage.gloss, mountain.gloss), choices(backstage, listOf(odour, backstage, mountain)).toSet())
    }

    @Test fun inflectionNotesAreNotSharedMeanings() {
        // Thousands of forms share "Dạng phân từ hiện tại và danh động từ (gerund) của ..."; only the word after it is kept.
        assertEquals(setOf("add"), QuizChoices.fragments("Dạng phân từ hiện tại và danh động từ (gerund) của add."))
        assertEquals(setOf("adapt"), QuizChoices.fragments("Động từ chia ở ngôi thứ ba số ít của adapt"))
        assertEquals(setOf("marihuana"), QuizChoices.fragments("Cách viết khác : marihuana."))
        val adding = card("adding", "thêm vào"); val abandoning = card("abandoning", "từ bỏ"); val cat = card("cat", "Con mèo.")
        assertEquals(setOf(adding.gloss, abandoning.gloss, cat.gloss), choices(adding, listOf(adding, abandoning, cat)).toSet())
        assertEquals(setOf(adding.gloss, abandoning.gloss, cat.gloss), choices(abandoning, listOf(adding, abandoning, cat)).toSet())
        // Two forms of one word still clash through the word they point at, and "từ bỏ" is a bundled sense of abandoning.
        val note = card("added", "Quá khứ và phân từ quá khứ của add")
        assertEquals(setOf(note.gloss, abandoning.gloss, cat.gloss), choices(note, listOf(note, adding, abandoning, cat)).toSet())
        val quit = card("quit", "từ bỏ, thôi")
        assertTrue(choices(quit, listOf(quit, abandoning, cat)).isEmpty())
    }

    @Test fun aReferenceNoteBringsInTheSensesOfItsWord() {
        assertEquals(listOf(listOf("add")), QuizChoices.references("Quá khứ và phân từ quá khứ của add"))
        assertEquals(listOf(listOf("marihuana.", "marihuana")), QuizChoices.references("Cách viết khác : marihuana."))
        assertEquals(listOf(listOf("electronic magazine")), QuizChoices.references("Viết tắt của Electronic Magazine (Tạp chí điện tử)."))
        assertTrue(QuizChoices.references("Cái của anh, cái của chị.").isEmpty())
        assertTrue(QuizChoices.pointsOnly("Số nhiều của C/N"))
        assertFalse(QuizChoices.pointsOnly("Viết tắt của Electronic Magazine (Tạp chí điện tử)."))
        // "added" is only a pointer to add, so "Thêm vào, làm tăng thêm." is a right answer and never a distractor.
        val added = card("added", "Quá khứ và phân từ quá khứ của add"); val add = card("add", "Thêm vào, làm tăng thêm.")
        val cat = card("cat", "Con mèo."); val mountain = card("mountain", "Núi.")
        assertTrue(choices(added, listOf(added, add, cat)).isEmpty())
        assertEquals(setOf(added.gloss, cat.gloss, mountain.gloss), choices(added, listOf(added, add, cat, mountain)).toSet())
        // The same holds the other way round: a saved note pointing at the target is not a distractor for it.
        assertEquals(setOf(add.gloss, cat.gloss, mountain.gloss), choices(add, listOf(add, added, cat, mountain)).toSet())
        // A pointer to a word the dictionary cannot translate, or cannot read, leaves nothing to compare: fill-in.
        val unknown = card("zzz", "Quá khứ và phân từ quá khứ của qqq")
        assertTrue(choices(unknown, listOf(unknown, cat, mountain)).isEmpty())
        assertTrue(choices(added, listOf(added, cat, mountain)) { if (it == "add") null else bundled[it].orEmpty() }.isEmpty())
        // The whole headword "C/N" is read before its first letter: "c" also means "Trăm đô la.", "c/n" does not.
        assertEquals(listOf(listOf("c/n"), listOf("c")), QuizChoices.references("Số nhiều của C/N"))
        val notes = card("c/ns", "Số nhiều của C/N"); val hundred = card("hundred", "Trăm.")
        assertEquals(setOf(notes.gloss, hundred.gloss, mountain.gloss), choices(notes, listOf(notes, hundred, mountain)).toSet())
        // cat is still vetoed there: its bundled sense "báo" is a word of "giấy báo có", the translation c/n points at.
        assertTrue(choices(notes, listOf(notes, hundred, cat)).isEmpty())
        // "của jam." may be the verb jam or jam. (James): both are read, so "Làm tắc." is never a distractor for jamming.
        val jamming = card("jamming", "Dạng phân từ hiện tại và danh động từ (gerund) của jam.")
        val obstruct = card("obstruct", "Làm tắc.")
        assertTrue(choices(jamming, listOf(jamming, obstruct, mountain)).isEmpty())
        assertEquals(setOf(jamming.gloss, hundred.gloss, mountain.gloss), choices(jamming, listOf(jamming, obstruct, hundred, mountain)).toSet())
        // "Số nhiều của apt." reads apt. (apartment) and apt, so "Căn hộ." is not a distractor for apts.
        val apts = card("apts.", "Số nhiều của apt."); val flat = card("flat", "Căn hộ.")
        assertTrue(choices(apts, listOf(apts, flat, mountain)).isEmpty())
        assertEquals(setOf(apts.gloss, hundred.gloss, mountain.gloss), choices(apts, listOf(apts, flat, hundred, mountain)).toSet())
        // A dictionary alias points at its word too, from either side of the question.
        assertEquals(listOf(listOf("centre.", "centre")), QuizChoices.references("(như) centre."))
        assertEquals(listOf(listOf("café")), QuizChoices.references("Xem café"))
        val center = card("center", "(như) centre."); val centre = card("centre", "Trung tâm.")
        val cafe = card("cafe", "Xem café"); val shop = card("café", "Tiệm cà phê.")
        val water = card("water", "Nước.")
        assertTrue(choices(center, listOf(center, centre, water)).isEmpty())
        assertEquals(setOf(center.gloss, water.gloss, mountain.gloss), choices(center, listOf(center, centre, water, mountain)).toSet())
        assertEquals(setOf(centre.gloss, water.gloss, mountain.gloss), choices(centre, listOf(centre, center, water, mountain)).toSet())
        assertTrue(choices(cafe, listOf(cafe, shop, mountain)).isEmpty())
        assertEquals(setOf(shop.gloss, water.gloss, mountain.gloss), choices(shop, listOf(shop, cafe, water, mountain)).toSet())
        // A lead word before a real translation keeps it: "Xem được" still means "xem được", and nothing is read for it.
        assertTrue("xem được" in QuizChoices.fragments("Xem được, vừa vừa"))
        assertFalse(QuizChoices.pointsOnly("Xem được, vừa vừa"))
        // Notes pointing at each other end after a bounded number of reads.
        val loop = mapOf("x" to listOf("Số nhiều của y"), "y" to listOf("Số nhiều của x"))
        val ring = card("x", "Số nhiều của y")
        lookups.clear()
        assertEquals(3, choices(ring, listOf(ring, cat, mountain)) { lookups += it; loop[it] ?: bundled[it].orEmpty() }.size)
        assertTrue(lookups.size <= 4)
    }

    @Test fun aReferenceNoteKeepsItsTranslation() {
        // "Viết tắt của Electronic Magazine (Tạp chí điện tử)." still says ezine means "tạp chí điện tử".
        assertEquals(setOf("electronic magazine", "tạp chí điện tử"), QuizChoices.fragments("Viết tắt của Electronic Magazine (Tạp chí điện tử)."))
        val ezine = card("ezine", "Tạp chí trực tuyến"); val magazine = card("electronic magazine", "Tạp chí điện tử")
        val mountain = card("mountain", "Núi."); val cat = card("cat", "Con mèo.")
        assertTrue(choices(ezine, listOf(ezine, magazine, mountain)).isEmpty())
        assertEquals(setOf(ezine.gloss, mountain.gloss, cat.gloss), choices(ezine, listOf(ezine, magazine, mountain, cat)).toSet())
    }

    @Test fun onlyWholeGrammarNotesArePointers() {
        // "Cái của anh" is a translation of yours, not a note; neither is "Dạng in trên giấy của một tài liệu".
        val gloss = "Cái của anh, cái của chị, cái của ngài, cái của mày; cái của các anh, cái của các chị, cái của các ngài, cái của chúng mày."
        assertTrue("cái của anh" in QuizChoices.fragments(gloss))
        assertTrue("dạng in trên giấy của một tài liệu" in QuizChoices.fragments("Dạng in trên giấy của một tài liệu, trái ngược với phiên bản kỹ thuật số"))
        val yours = card("yours", gloss); val cat = card("cat", "Con mèo."); val mountain = card("mountain", "Núi.")
        assertEquals(setOf(yours.gloss, cat.gloss, mountain.gloss), choices(yours, listOf(yours, cat, mountain)).toSet())
    }

    @Test fun anObjectSlotMatchesTheWordsWrittenOut() {
        val slot = QuizChoices.SLOT
        assertEquals(setOf("cho $slot mượn"), QuizChoices.fragments("Cho (ai) mượn."))
        assertEquals(setOf("đánh"), QuizChoices.fragments("Đánh (ai)."))
        assertTrue(QuizChoices.overlaps("làm $slot buồn bã", "làm ai đó buồn bã"))
        assertTrue(QuizChoices.overlaps("làm buồn bã", "làm $slot buồn bã"))
        assertTrue(QuizChoices.overlaps("buồn bã", "làm $slot buồn bã"))
        // The slot may also hold nothing: depress "làm buồn" is inside sadden "làm (ai) buồn rầu".
        assertTrue(QuizChoices.overlaps("làm buồn", "làm $slot buồn rầu"))
        // A slot alone never makes two meanings meet: "cho $slot mượn" and "cho ai đó ăn" differ after the slot.
        assertTrue(!QuizChoices.overlaps("cho $slot mượn", "cho ai đó ăn"))
        val sadden = card("sadden", "Làm (ai) buồn rầu, làm (ai) buồn bã."); val upset = card("upset", "Làm ai đó buồn bã.")
        val mountain = card("mountain", "Núi."); val cat = card("cat", "Con mèo.")
        assertTrue(choices(sadden, listOf(sadden, upset, mountain)).isEmpty())
        assertTrue(choices(upset, listOf(upset, sadden, mountain)).isEmpty())
        assertEquals(setOf(sadden.gloss, mountain.gloss, cat.gloss), choices(sadden, listOf(sadden, upset, mountain, cat)).toSet())
        val depress = card("depress", "Làm chán nản.")
        assertTrue(choices(sadden, listOf(sadden, depress, cat)).isEmpty())
        assertEquals(setOf(sadden.gloss, mountain.gloss, cat.gloss), choices(sadden, listOf(sadden, depress, mountain, cat)).toSet())
        assertTrue(choices(depress, listOf(depress, sadden, cat)).isEmpty())
    }

    @Test fun aCompatiblePairIsFoundWhicheverCandidateIsVettedFirst() {
        // "xe" clashes with both other glosses, but "xe lửa" and "xe đạp" are a valid pair in every order.
        repeat(12) {
            val ticket = card("ticket", "vé")
            val vehicle = card("vehicle", "xe"); val train = card("train", "xe lửa"); val bicycle = card("bicycle", "xe đạp")
            val got = choices(ticket, listOf(ticket, vehicle, train, bicycle))
            assertEquals("target id ${ticket.id}", setOf(ticket.gloss, train.gloss, bicycle.gloss), got.toSet())
        }
    }

    @Test fun twoGlossesOfTheSameWordOrMeaningAreNotBothOffered() {
        val ticket = card("ticket", "Vé.")
        val train = card("train", "Xe lửa."); val trainAlternate = card("train", "Tàu hỏa.")
        val water = card("water", "Nước."); val drink = card("drink", "nước uống")
        assertTrue(choices(ticket, listOf(ticket, train, trainAlternate)).isEmpty())
        assertTrue(choices(ticket, listOf(ticket, water, drink)).isEmpty())
        assertEquals(setOf(ticket.gloss, train.gloss, water.gloss), choices(ticket, listOf(ticket, train, trainAlternate, water)).toSet())
        // The same word with different case or spacing is the target, never its own distractor.
        val other = card("Ticket", "phiếu", "Ticket please.")
        assertTrue(choices(ticket, listOf(ticket, other, train)).isEmpty())
    }

    @Test fun blankUnreadableOrSelfOverlappingInputsFallBackToFillIn() {
        val water = card("water", "Nước."); val cat = card("cat", "Con mèo.")
        for (gloss in listOf("", "  ", "...", "[ghi chú]")) {
            val blank = card("ticket", gloss)
            assertTrue(gloss, choices(blank, listOf(blank, water, cat)).isEmpty())
            assertTrue(gloss, choices(water, listOf(water, blank, cat)).isEmpty())
        }
        val ticket = card("ticket", "vé hoặc nước.")
        assertTrue(choices(ticket, listOf(ticket, water, cat)).isEmpty())
        val plain = card("ticket", "Vé.")
        assertTrue(choices(plain, listOf(plain, water, cat)) { null }.isEmpty())
        assertTrue(choices(plain, listOf(plain, water, cat)) { if (it == "cat") null else bundled[it] }.isEmpty())
    }

    @Test fun savedLabelsStayVerbatimAndDecomposedTextStillMatches() {
        val ticket = card("ticket", "  Vé.  ")
        val train = card("train", "Xe lửa."); val water = card("water", "Nước.")
        assertEquals(setOf(ticket.gloss, train.gloss, water.gloss), choices(ticket, listOf(ticket, train, water)).toSet())
        val confused = card("apple", "Quả táo, quả táo tây. [từ thế kỷ IX]"); val ball = card("ball", "Quả bóng.")
        assertTrue(choices(confused, listOf(confused, ball, water)).isEmpty())
        assertEquals(3, choices(confused, listOf(confused, train, water)).size)
    }

    @Test fun aLargeNotebookIsLookedUpOnlyUpToTheCap() {
        val target = card("ticket", "vé")
        val noise = (1..500).map { card("w$it", "xe") }
        lookups.clear()
        assertTrue(choices(target, listOf(target) + noise).isEmpty())
        // The first "xe" is vetted; every later duplicate is dropped before any dictionary read.
        assertEquals(2, lookups.size)
        val many = (1..500).map { card("w$it", "nghĩa số $it") }
        lookups.clear()
        assertEquals(3, choices(target, listOf(target) + many).size)
        assertTrue(lookups.size <= 1 + QuizChoices.MAX_CANDIDATES)
    }

    private val pieces = listOf("xe", "lửa", "vé", "nước", "to", "lớn", "rộng", "con", "mèo", "quả", "táo", "đón", "chị", "em", "gái", "tàu")
    private val glossArb = Arb.list(Arb.element(pieces), 0..3).map { it.joinToString(" ") }
        .let { one -> Arb.list(one, 1..2).map { it.joinToString(", ") } }

    @Test fun propertyEveryOfferedQuestionHasExactlyOneDefensibleAnswer(): Unit = runBlocking {
        val words = (1..8).map { "w$it" }
        var offered = 0; var fillIn = 0
        checkAll(400, PropTestConfig(seed = 20261209),
            Arb.list(Arb.element(words), 3..12), Arb.list(glossArb, 12..12), Arb.list(Arb.set(glossArb, 0..3), 8..8), Arb.long(1L..12L)) { owners, glosses, senseSets, pick ->
            val dict = words.zip(senseSets).toMap()
            val cards = owners.mapIndexed { i, w -> Card(id = i + 1L, source = "s", title = "t", start = 0, end = 1,
                sentence = "$w.", lo = 0, hi = w.length, gloss = glosses[i], createdDay = 0) }
            val target = cards[((pick - 1) % cards.size).toInt()]
            val senses: suspend (String) -> List<String>? = { dict[it]?.toList() }
            val got = QuizChoices.choices(target, cards, senses)
            assertEquals(got, QuizChoices.choices(target, cards.reversed(), senses))
            // Oracle: the oldest card of each other word whose saved and bundled meanings both stay clear
            // of the target's, in both directions. Fewer cards than the lookup cap, so every one is seen.
            fun meanings(card: Card) = QuizChoices.fragments(card.gloss) + dict[card.word()].orEmpty().flatMap { QuizChoices.fragments(it) }
            val targetMeanings = meanings(target)
            val vetted = cards.filter { it.word() != target.word() }.sortedBy { it.id }.distinctBy { it.word() }
                .filter { QuizChoices.fragments(it.gloss).isNotEmpty() && !QuizChoices.conflict(meanings(it), targetMeanings) }
            val pairExists = vetted.indices.any { i -> (i + 1 until vetted.size).any { j ->
                !QuizChoices.conflict(QuizChoices.fragments(vetted[i].gloss), QuizChoices.fragments(vetted[j].gloss)) } }
            assertEquals(pairExists && QuizChoices.fragments(target.gloss).isNotEmpty(), got.isNotEmpty())
            if (got.isEmpty()) { fillIn++; return@checkAll }
            offered++
            assertEquals(3, got.size)
            assertEquals(1, got.count { it == target.gloss })
            val distractors = got.filter { it != target.gloss }
            distractors.forEach { d -> assertTrue(vetted.any { it.gloss == d }) }
            assertFalse(QuizChoices.conflict(QuizChoices.fragments(distractors[0]), QuizChoices.fragments(distractors[1])))
        }
        // Both outcomes must actually occur, or the property says nothing.
        println("offered=$offered fillIn=$fillIn")
        assertTrue(offered >= 20 && fillIn >= 20)
    }

    @Test fun propertyFragmentsAreNormalizedAndOverlapIsSymmetric(): Unit = runBlocking {
        checkAll(300, PropTestConfig(seed = 7), glossArb, glossArb) { a, b ->
            QuizChoices.fragments(a).forEach { assertEquals(it, collapseStudyWhitespace(normalizeStudyText(it))); assertTrue(it.isNotEmpty()) }
            assertEquals(QuizChoices.fragments(a), QuizChoices.fragments(a.uppercase()))
            val fa = QuizChoices.fragments(a); val fb = QuizChoices.fragments(b)
            assertEquals(QuizChoices.conflict(fa, fb), QuizChoices.conflict(fb, fa))
            if (fa.isNotEmpty()) assertTrue(QuizChoices.conflict(fa, fa))
        }
    }
}
