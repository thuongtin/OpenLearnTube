package org.openlearntube

/**
 * Where the quiz stands among the saved sentences, as "Câu x / y". The quiz wraps past the last
 * sentence, so [index] counts questions asked and the position restarts at 1 on each pass.
 */
internal fun quizProgress(index:Int,total:Int):String {
    require(total>0) { "A quiz needs at least one saved sentence" }
    return "Câu ${index.mod(total)+1} / $total"
}
