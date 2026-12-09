package org.openlearntube

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performScrollTo

/**
 * performScrollTo for a control that may sit in a fixed bar instead of a scrolling page, such as
 * the lesson's app bar actions. A node with no scrolling ancestor is already where it stays.
 */
fun SemanticsNodeInteraction.scrollIntoView():SemanticsNodeInteraction {
    var parent=fetchSemanticsNode().parent
    while(parent!=null) {
        if(parent.config.contains(SemanticsActions.ScrollBy)) return performScrollTo()
        parent=parent.parent
    }
    return this
}
