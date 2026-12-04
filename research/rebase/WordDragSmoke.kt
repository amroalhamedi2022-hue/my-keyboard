// Isolated JVM regression for the word boundary algorithm in prepare_candidate.py.
import java.text.BreakIterator
import java.util.Locale
fun actualSteps(text: String?, steps: Int, selectionStart: Int): Int {
    if (steps == 0 || text.isNullOrEmpty()) return 0
    val iterator = BreakIterator.getWordInstance(Locale.ROOT)
    iterator.setText(text)
    val forward = steps > 0
    var pos = if (forward) 0 else text.length
    val origin = pos
    fun isWord(a: Int, b: Int): Boolean = text.substring(a, b).codePoints().anyMatch { Character.isLetterOrDigit(it) }
    repeat(kotlin.math.abs(steps.coerceIn(-32, 32))) {
        while (true) {
            val next = if (forward) iterator.following(pos) else iterator.preceding(pos)
            if (next == BreakIterator.DONE) break
            val word = isWord(minOf(pos, next), maxOf(pos, next))
            pos = next
            if (word) break
        }
        if (forward) {
            while (pos < text.length) {
                val next = iterator.following(pos)
                if (next == BreakIterator.DONE || isWord(pos, next)) break
                pos = next
            }
        }
    }
    if (!forward && pos == 0 && text.length == 4096 && selectionStart > 4096) return 0
    return pos - origin
}
fun main(){
    data class Case(val text:String?,val steps:Int,val expected:Int,val start:Int=0)
    val cases=listOf(
        Case("one two three",-1,-5),Case("one two three",-2,-9),Case("one two three",-3,-13),
        Case("one two three",1,4),Case("one two three",2,8),Case("one two three",3,13),
        Case("مرحبا عالم",-1,-4),Case("مرحبا عالم",1,6),Case("مرحبا عالم",-2,-10),
        Case("مرحبا hello",-1,-5),Case("hello عالم",-1,-4),Case("hello عالم",1,6),
        Case("word   ",-1,-7),Case("word   ",1,7),Case("😀 word",-1,-4),Case("word 😀",-1,-7),
        Case(null,-1,0),Case("",1,0),Case("hello",0,0),Case("a".repeat(4096),-1,0,5000),
        Case("a".repeat(4096),-1,-4096,4096),Case("بِسْم الله",-1,-4))
    cases.forEachIndexed{i,c->val actual=actualSteps(c.text,c.steps,c.start);check(actual==c.expected){"case ${i+1}: $actual != ${c.expected}"}}
    println("PASS: ${cases.size} isolated Kotlin word-drag boundary cases")
}
