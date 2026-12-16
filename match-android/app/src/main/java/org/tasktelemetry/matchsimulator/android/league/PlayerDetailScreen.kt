package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTab
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.ContractView
import org.tasktelemetry.matchsimulator.league.presentation.NegotiationView
import org.tasktelemetry.matchsimulator.league.presentation.PastRatingsView
import org.tasktelemetry.matchsimulator.league.presentation.PlayerDetailView
import org.tasktelemetry.matchsimulator.league.presentation.PlayerSkillView
import org.tasktelemetry.matchsimulator.league.presentation.SaleSectionView
import org.tasktelemetry.matchsimulator.league.presentation.TransferSectionView

private data class SkillColors(val text: Color, val bar: Color)

@Composable
fun PlayerDetailScreen(player: PlayerDetailView, controls: LeagueControls, renewalResponse: String = "") {
    val doneLabel = stringResource(R.string.league_done)
    val starsDescription = stringResource(R.string.dugout_stars_description, player.stars(), player.maxStars())
    val starsText = starsOf(player.stars(), player.maxStars())
    val starsModifier = Modifier.semantics { contentDescription = starsDescription }
    val keyColors = SkillColors(MatchTheme.colors.boardText, MaterialTheme.colorScheme.primary)
    val otherColors = SkillColors(MatchTheme.colors.mutedText, MatchTheme.colors.mutedText)
    ScreenColumn {
        val boardModifier = Modifier.weight(1f).fillMaxWidth()
        TitleBar(player.name(), null)
        Text(player.roleLabel(), style = MaterialTheme.typography.bodyLarge)
        Text(player.ageLine(), style = MaterialTheme.typography.bodyLarge)
        StatusLine(player.statusLine())
        Text(
            starsText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = starsModifier,
        )
        DetailLine(player.ratingLine())
        PastRatings(player.pastRatings())
        DetailLine(player.growthLine())
        DetailLine(player.resilienceLine())
        ContractLines(player.contract(), renewalResponse)
        RetroBoard(modifier = boardModifier) {
            val scrollModifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
            Column(modifier = scrollModifier) {
                TransferSection(player.transfer(), controls)
                SaleSection(player.sale(), controls)
                NegotiationSection(player.negotiation(), controls)
                SkillGroup(player.keySkillsTitle(), player.keySkills(), keyColors)
                SkillGroup(player.otherSkillsTitle(), player.otherSkills(), otherColors)
            }
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DetailLine(line: String) {
    if (line.isBlank()) {
        return
    }
    Text(line, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun PastRatings(pastRatings: PastRatingsView) {
    val lines = pastRatings.lines()
    if (lines.isEmpty()) {
        return
    }
    Text(pastRatings.title(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    lines.forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun StatusLine(status: String) {
    if (status.isBlank()) {
        return
    }
    Text(status, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun SkillGroup(title: String, skills: List<PlayerSkillView>, colors: SkillColors) {
    if (skills.isEmpty()) {
        return
    }
    val titleModifier = Modifier.padding(vertical = MatchTheme.dimensions.smallSpacing)
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = colors.text,
        modifier = titleModifier,
    )
    skills.forEach { skill -> SkillRow(skill, colors) }
}

@Composable
private fun SkillRow(skill: PlayerSkillView, colors: SkillColors) {
    val dimensions = MatchTheme.dimensions
    val description = stringResource(R.string.league_skill_description, skill.label(), skill.value(), skill.maxValue())
    val rowModifier = Modifier
        .fillMaxWidth()
        .padding(vertical = dimensions.smallSpacing)
        .semantics(mergeDescendants = true) { contentDescription = description }
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        val labelModifier = Modifier.width(dimensions.skillLabelWidth)
        val valueModifier = Modifier.width(dimensions.skillValueWidth)
        val valueText = skill.value().toString()
        Text(
            skill.label(),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = labelModifier,
        )
        val barModifier = Modifier.weight(1f)
        SkillBar(skill, colors.bar, barModifier)
        Text(
            valueText,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = valueModifier,
        )
    }
}

@Composable
private fun SkillBar(skill: PlayerSkillView, barColor: Color, modifier: Modifier) {
    val colors = MatchTheme.colors
    val trackModifier = modifier
        .padding(horizontal = MatchTheme.dimensions.smallSpacing)
        .height(MatchTheme.dimensions.skillBarHeight)
        .background(colors.tileShade)
    val fillFraction = fillFractionOf(skill)
    val fillModifier = Modifier
        .fillMaxWidth(fillFraction)
        .fillMaxHeight()
        .background(barColor)
    Box(modifier = trackModifier) {
        Box(modifier = fillModifier)
    }
}

private fun fillFractionOf(skill: PlayerSkillView): Float {
    if (skill.maxValue() <= 0) {
        return 0f
    }
    val fraction = skill.value().toFloat() / skill.maxValue()
    return fraction.coerceIn(0f, 1f)
}

@Composable
private fun ContractLines(contract: ContractView, renewalResponse: String) {
    DetailLine(contract.contractLine())
    DetailLine(contract.expiryLine())
    DetailLine(renewalResponse)
}

@Composable
private fun TransferSection(transfer: TransferSectionView, controls: LeagueControls) {
    if (transfer.priceLine().isBlank()) {
        return
    }
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = spacing) {
        DetailLine(transfer.priceLine())
        DetailLine(transfer.sellerLine())
        DetailLine(transfer.listedLine())
        DetailLine(transfer.contractLine())
        DetailLine(transfer.salaryNowLine())
        DetailLine(transfer.totalLine())
        StatusLine(transfer.refusalLine())
        PurchaseTile(transfer, controls)
    }
}

@Composable
private fun PurchaseTile(transfer: TransferSectionView, controls: LeagueControls) {
    if (!transfer.purchaseOffered()) {
        return
    }
    var confirming by remember { mutableStateOf(false) }
    if (!confirming) {
        RetroTile(transfer.purchaseLabel(), { confirming = true }, Modifier.fillMaxWidth())
        return
    }
    val confirmLabel = stringResource(R.string.league_lineup_confirm)
    val cancelLabel = stringResource(R.string.league_cancel)
    RetroTile(confirmLabel, controls::buyPlayer, Modifier.fillMaxWidth())
    RetroTile(cancelLabel, { confirming = false }, Modifier.fillMaxWidth())
}

@Composable
private fun SaleSection(sale: SaleSectionView, controls: LeagueControls) {
    if (!hasSaleToShow(sale)) {
        return
    }
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = spacing) {
        DetailLine(sale.listedLine())
        StatusLine(sale.refusalLine())
        SaleOffer(sale, controls)
        WithdrawTile(sale, controls)
    }
}

private fun hasSaleToShow(sale: SaleSectionView): Boolean =
    sale.saleOffered() || sale.listed() || sale.refusalLine().isNotBlank()

@Composable
private fun SaleOffer(sale: SaleSectionView, controls: LeagueControls) {
    if (!sale.saleOffered()) {
        return
    }
    var choosing by remember(sale.listed()) { mutableStateOf(false) }
    if (!choosing) {
        val saleLabel = stringResource(R.string.league_sale_button)
        RetroTile(saleLabel, { choosing = true }, Modifier.fillMaxWidth())
        return
    }
    sale.options().forEach { option ->
        RetroTile(option.label(), { controls.listPlayer(option.percent()) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun WithdrawTile(sale: SaleSectionView, controls: LeagueControls) {
    if (!sale.listed() || sale.withdrawLabel().isBlank()) {
        return
    }
    RetroTile(sale.withdrawLabel(), controls::withdrawPlayer, Modifier.fillMaxWidth())
}

@Composable
private fun NegotiationSection(negotiation: NegotiationView, controls: LeagueControls) {
    if (!hasTalksToShow(negotiation)) {
        return
    }
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = spacing) {
        val title = stringResource(R.string.league_negotiation_title)
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        DetailLine(negotiation.moodLine())
        DetailLine(negotiation.requestLine())
        TermTabs(negotiation, controls)
        OfferTiles(negotiation, controls)
        negotiation.motiveLines().forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
        DetailLine(negotiation.reopenLine())
        ReopenTile(negotiation, controls)
    }
}

private fun hasTalksToShow(negotiation: NegotiationView): Boolean =
    negotiation.moodLine().isNotBlank() || negotiation.reopenLine().isNotBlank()

@Composable
private fun TermTabs(negotiation: NegotiationView, controls: LeagueControls) {
    val options = negotiation.termOptions()
    if (options.isEmpty()) {
        return
    }
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = arrangement) {
        val tabModifier = Modifier.weight(1f)
        options.forEach { option ->
            RetroTab(
                option.label(),
                option.selected(),
                { controls.selectTerm(option.years()) },
                tabModifier,
                negotiation.offerEnabled(),
            )
        }
    }
}

@Composable
private fun OfferTiles(negotiation: NegotiationView, controls: LeagueControls) {
    val years = negotiation.selectedYears()
    negotiation.offerOptions().forEach { offer ->
        RetroTile(
            offer.label(),
            { controls.offerRenewal(years, offer.amountThousands()) },
            Modifier.fillMaxWidth(),
            negotiation.offerEnabled(),
        )
    }
}

@Composable
private fun ReopenTile(negotiation: NegotiationView, controls: LeagueControls) {
    if (!negotiation.reopenEnabled()) {
        return
    }
    RetroTile(negotiation.reopenLabel(), controls::reopenTalks, Modifier.fillMaxWidth())
}
