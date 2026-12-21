package org.tasktelemetry.matchsimulator.android.dugout

import org.tasktelemetry.matchsimulator.dugout.DugoutView
import org.tasktelemetry.matchsimulator.dugout.FormationProposal
import org.tasktelemetry.matchsimulator.dugout.MoveReply
import org.tasktelemetry.matchsimulator.summary.report.MomentReadingView

data class DugoutState(
    val view: DugoutView,
    val proposal: FormationProposal?,
    val lastReply: MoveReply?,
    val reading: MomentReadingView? = null,
) {

    fun afterMove(newView: DugoutView, reply: MoveReply): DugoutState = copy(view = newView, lastReply = reply)
}
