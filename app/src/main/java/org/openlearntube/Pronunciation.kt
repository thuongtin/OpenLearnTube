package org.openlearntube

/**
 * Marks of the dictionary respelling (enPR), such as "sĭsʹtəm" or "ă'bō": breve and macron
 * vowels, the respelling stress primes and the tie bars over "oo". IPA written between slashes
 * or brackets is trusted as IPA even when it uses one of these letters.
 */
private val RESPELLING=Regex("[ĭĕăŏŭēāōīūǎâäîôûʹ′'͝͞]")
/** Symbols only IPA uses, such as the stress marks ˈ and ˌ; a bare transcription with one is IPA. */
private val IPA_ONLY=Regex("[ˈˌɪɛæʌɑɒɔʊʃʒθðŋɹɾɜɐɚɝːɡᵊ]")
private fun respelling(text:String)=RESPELLING.containsMatchIn(text) && !IPA_ONLY.containsMatchIn(text)

private fun phonemic(text:String)=text.length>2 && text.startsWith('/') && text.endsWith('/')
private fun phonetic(text:String)=text.length>2 && text.startsWith('[') && text.endsWith(']')

/**
 * The pronunciation to show for a headword, from the transcriptions the dictionary lists for it,
 * without its delimiters so every screen can write it the same way as /…/.
 *
 * Phonemic IPA between slashes comes first, then bare IPA, then phonetic IPA between brackets;
 * order within each kind is the dictionary's. A respelling is never chosen, so "system" reads
 * /ˈsɪstəm/ rather than "sĭsʹtəm". Empty when nothing listed is IPA.
 */
internal fun pickIpa(texts:List<String>):String {
    val written=texts.map(String::trim).filter(String::isNotEmpty)
    val bare=written.filter { !phonemic(it) && !phonetic(it) && it.none { c -> c=='/' || c=='[' || c==']' } && !respelling(it) }
    val choice=written.firstOrNull(::phonemic) ?: bare.firstOrNull() ?: written.firstOrNull(::phonetic) ?: return ""
    return ipaCore(choice)
}

/** A transcription without its slashes or brackets. */
internal fun ipaCore(text:String)=text.trim().trim('/','[',']').trim()

/** How a pronunciation is written on every screen: between slashes. */
internal fun ipaLine(core:String)="/${ipaCore(core)}/"
