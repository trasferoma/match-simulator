package org.tasktelemetry.matchsimulator.android.dugout

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.RetroDialog
import org.tasktelemetry.matchsimulator.dugout.FormationProposal

@Composable
fun FormationProposalDialog(proposal: FormationProposal, onConfirm: () -> Unit, onDrop: () -> Unit) {
    val title = stringResource(R.string.dugout_proposal_title)
    val confirmLabel = stringResource(R.string.dugout_proposal_confirm)
    val dropLabel = stringResource(R.string.dugout_proposal_drop)
    RetroDialog(title, proposal.text(), confirmLabel, onConfirm, dropLabel, onDrop)
}
