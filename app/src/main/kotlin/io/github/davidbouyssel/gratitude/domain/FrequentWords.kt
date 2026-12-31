package io.github.davidbouyssel.gratitude.domain

import java.text.BreakIterator
import java.util.Locale

/** Words found in several gratitudes. Computed on the fly, never stored. */
object FrequentWords {
    private const val MIN_LETTERS = 4
    private const val MIN_IDEOGRAMS = 2

    fun of(texts: List<String>, limit: Int = 8): List<Count<String>> =
        texts.flatMap { words(it).toSet() } // One text counts once, however often it repeats the word.
            .groupingBy { it }.eachCount()
            .filterValues { it >= 2 }
            .map { Count(it.key, it.value) }
            .sortedWith(compareByDescending<Count<String>> { it.count }.thenBy { it.key })
            .take(limit)

    internal fun words(text: String): List<String> {
        val iterator = BreakIterator.getWordInstance().apply { setText(text) }
        val result = mutableListOf<String>()
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            // "l'amitié", "dell'amico": keep what follows the last apostrophe.
            val word = text.substring(start, end).lowercase(Locale.ROOT).split('\'', '’').last()
            if (isMeaningful(word)) result += word
            start = end
            end = iterator.next()
        }
        return result
    }

    private fun isMeaningful(word: String): Boolean {
        if (word.isEmpty() || !word.all { it.isLetter() || it == '-' || Character.getType(it) == Character.NON_SPACING_MARK.toInt() }) return false
        val minimum = if (word.any(::isEastAsian)) MIN_IDEOGRAMS else MIN_LETTERS
        return word.length >= minimum && word !in commonWords
    }

    private fun isEastAsian(char: Char) = when (Character.UnicodeScript.of(char.code)) {
        Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA,
        Character.UnicodeScript.KATAKANA, Character.UnicodeScript.HANGUL,
        -> true
        else -> false
    }

    /** Grammar words long enough to pass the length filter, and "thank you" itself, in the app languages. */
    private val commonWords: Set<String> = """
        thank thanks grateful gratitude that this these those with from have been were they them their there then than
        what when where which while your yours mine ours about after again also because before being both could does
        doing down during each even every into just like made make many more most much only other over same should some
        such through today very well will would
        merci gratitude reconnaissant reconnaissante pour dans avec cette celui celle ceux elle elles nous vous leur
        leurs mais plus sans sous être avoir était étaient sont aussi avait avons avez même mêmes notre votre tout tous
        toute toutes très comme quand quoi dont chez entre alors après avant encore moins aujourd hui fait faire bien quel quelle voir
        grazie grato grata gratitudine della delle degli dello dall dalla alla alle allo agli nella nelle negli sono
        stato stata essere avere anche come quando quello quella questo questa questi queste molto tutto tutti tutta
        tutte perché loro nostro vostro oggi dopo prima ancora cosa cose
        danke dankbar dankbarkeit dass eine einen einem einer eines meine meinen meinem meiner dein deine sein seine
        ihre ihren unser unsere nicht auch aber oder wenn weil haben hatte wurde werden sind über unter nach noch sehr
        schon diese dieser dieses heute mich dich sich euch durch gegen ohne wofür dafür hast habe bist etwas mehr immer
        gracias agradecido agradecida gratitud para pero porque como cuando donde este esta estos estas esto ella ellos
        ellas nosotros nuestro nuestra vuestro sobre entre hasta desde todo todos toda todas mucho mucha muchos muchas
        haber sido estar está también quién hoy muy
        obrigado obrigada gratidão você vocês mais porque quando onde esse essa isso isto dele dela deles delas nosso
        nossa meus minha minhas seus suas sobre até desde muito muita muitos muitas também hoje quem pela pelo pelas pelos
        感谢 感恩 谢谢 我们 你们 他们 她们 今天 因为 所以 一个 这个 那个 可以 没有 非常 自己
        ありがとう 感謝 です ます した こと もの これ それ あれ ため よう から まで して いる ある くれ くれた 今日 とても
        감사 감사합니다 고마워 고맙습니다 오늘 그리고 하지만 정말 너무 나의 우리 있는 있어서 해서 것이
    """.trim().split(Regex("\\s+")).toSet()
}
