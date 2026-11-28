package org.tasktelemetry.matchsimulator.android.dugout

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.dugout.FormationProposal

@Composable
fun FormationProposalDialog(proposal: FormationProposal, onConfirm: () -> Unit, onDrop: () -> Unit) {
    val title = stringResource(R.string.dugout_proposal_title)
    val confirmLabel = stringResource(R.string.dugout_proposal_confirm)
    val dropLabel = stringResource(R.string.dugout_proposal_drop)
    AlertDialog(
        onDismissRequest = onDrop,
        title = { Text(title) },
        text = { Text(proposal.text()) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDrop) { Text(dropLabel) } },
    )
}
