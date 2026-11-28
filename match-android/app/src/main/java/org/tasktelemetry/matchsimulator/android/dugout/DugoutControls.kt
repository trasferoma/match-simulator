package org.tasktelemetry.matchsimulator.android.dugout

import org.tasktelemetry.matchsimulator.engine.event.Deployment
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle

interface DugoutControls {

    fun requestDugout()

    fun substitute(leavingNumber: Int, enteringNumber: Int)

    fun proposeFormation(target: Deployment)

    fun confirmProposal()

    fun dropProposal()

    fun changeStyle(style: PlayStyle)

    fun undoMoves()

    fun resume()
}
