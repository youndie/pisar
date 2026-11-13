package io.github.youndie.pisar.store

import org.tartarus.snowball.SnowballStemmer
import org.tartarus.snowball.ext.EnglishStemmer
import org.tartarus.snowball.ext.RussianStemmer
import java.text.Normalizer
import java.util.Locale

/**
 * Words to their stems for the search index (B-21): what research §1.5 calls "a second indexed column of
 * text stemmed in Kotlin at write time", the setup RQ9's answer chose (B-11). Snowball's Russian stemmer
 * for a Cyrillic word, its English one for a Latin word — a call mixes both — and a number as it is.
 * Not thread-safe: Snowball's stemmers keep state; the store calls it under its own lock.
 */
internal class Stems {
    private val russian = RussianStemmer()
    private val english = EnglishStemmer()

    /** The words of [text], lower-cased, ё read as е. */
    fun words(text: String): List<String> =
        WORD
            .findAll(Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT).replace('ё', 'е'))
            .map { it.value }
            .toList()

    fun of(text: String): List<String> = words(text).map(::stem)

    fun stem(word: String): String =
        when {
            word.any {
                Character.UnicodeScript.of(
                    it.code,
                ) == Character.UnicodeScript.CYRILLIC
            } -> snowball(russian, word)

            word.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN } -> snowball(english, word)

            else -> word
        }

    private fun snowball(
        stemmer: SnowballStemmer,
        word: String,
    ): String {
        stemmer.current = word
        stemmer.stem()
        return stemmer.current
    }

    private companion object {
        val WORD = Regex("[\\p{L}\\p{N}]+")
    }
}
