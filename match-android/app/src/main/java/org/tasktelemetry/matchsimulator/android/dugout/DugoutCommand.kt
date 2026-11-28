package org.tasktelemetry.matchsimulator.android.dugout

import org.tasktelemetry.matchsimulator.dugout.DugoutDesk
import org.tasktelemetry.matchsimulator.engine.event.Deployment
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle

sealed interface DugoutCommand {

    data object Resume : DugoutCommand

    sealed interface OnDesk : DugoutCommand {

        fun applyTo(desk: DugoutDesk, state: DugoutState): DugoutState?
    }

    data class Substitute(val leavingNumber: Int, val enteringNumber: Int) : OnDesk {

        override fun applyTo(desk: DugoutDesk, state: DugoutState): DugoutState {
            val reply = desk.substitute(leavingNumber, enteringNumber)
            val view = desk.view()
            return state.afterMove(view, reply)
        }
    }

    data class ProposeFormation(val target: Deployment) : OnDesk {

        override fun applyTo(desk: DugoutDesk, state: DugoutState): DugoutState {
            val proposal = desk.proposeFormation(target)
            return state.copy(proposal = proposal)
        }
    }

    data object ConfirmProposal : OnDesk {

        override fun applyTo(desk: DugoutDesk, state: DugoutState): DugoutState? {
            val proposal = state.proposal ?: return null
            val reply = desk.confirm(proposal)
            val view = desk.view()
            return state.copy(proposal = null).afterMove(view, reply)
        }
    }

    data object DropProposal : OnDesk {

        override fun applyTo(desk: DugoutDesk, state: DugoutState): DugoutState = state.copy(proposal = null)
    }

    data class ChangeStyle(val style: PlayStyle) : OnDesk {

        override fun applyTo(desk: DugoutDesk, state: DugoutState): DugoutState {
            val reply = desk.changeStyle(style)
            val view = desk.view()
            return state.afterMove(view, reply)
        }
    }

    data object Undo : OnDesk {

        override fun applyTo(desk: DugoutDesk, state: DugoutState): DugoutState {
            val reply = desk.undo()
            val view = desk.view()
            return state.afterMove(view, reply)
        }
    }
}
