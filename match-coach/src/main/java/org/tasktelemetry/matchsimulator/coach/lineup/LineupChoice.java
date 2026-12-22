package org.tasktelemetry.matchsimulator.coach.lineup;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.config.AssessmentBand;
import org.tasktelemetry.matchsimulator.coach.config.AssessmentConfig;
import org.tasktelemetry.matchsimulator.coach.config.BandResponse;
import org.tasktelemetry.matchsimulator.coach.config.BandResponses;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.lineup.FallbackStarterPicker.FallbackStarters;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;

public final class LineupChoice {

    private final AssessmentConfig assessment;
    private final BandResponses bandResponses;
    private final FeasibleFormations feasibleFormations;
    private final TeamStrength teamStrength;
    private final FormationPicker formationPicker;
    private final StarterPicker starterPicker;
    private final FallbackStarterPicker fallbackStarterPicker;
    private final BenchPicker benchPicker;
    private final DraftTeamBuilder draftTeamBuilder;

    public LineupChoice(CoachConfig config) {
        Objects.requireNonNull(config, "coach configuration must not be null");
        RosterRanking ranking = new RosterRanking();
        this.assessment = config.assessment();
        this.bandResponses = config.bandResponses();
        this.feasibleFormations = new FeasibleFormations(config.formations());
        this.teamStrength = new TeamStrength(ranking);
        this.formationPicker = new FormationPicker();
        this.starterPicker = new StarterPicker(ranking);
        this.fallbackStarterPicker = new FallbackStarterPicker(config.formations(), starterPicker, ranking);
        this.benchPicker = new BenchPicker(config.maximumBenchSize(), ranking);
        this.draftTeamBuilder = new DraftTeamBuilder();
    }

    public PreMatchDecision decide(Squad own, Squad opponent, MatchSide side) {
        SideSelection free = SideSelection.free();
        return decide(own, opponent, side, free);
    }

    public PreMatchDecision decide(Squad own, Squad opponent, MatchSide side, SideSelection selection) {
        Objects.requireNonNull(own, "own squad must not be null");
        Objects.requireNonNull(opponent, "opponent squad must not be null");
        Objects.requireNonNull(side, "match side must not be null");
        Objects.requireNonNull(selection, "side selection must not be null");
        PreMatchDecision decision = decideLineup(own, opponent, side, selection);
        return withStrengthFactorOf(selection, decision);
    }

    private PreMatchDecision decideLineup(Squad own, Squad opponent, MatchSide side, SideSelection selection) {
        Optional<LineupDraft> draft = selection.humanLineup();
        if (draft.isPresent()) {
            return decideFromDraft(own, opponent, side, selection, draft.get());
        }
        List<Player> available = listAvailable(own, selection);
        List<Formation> feasible = listFeasibleFormations(available);
        if (feasible.isEmpty()) {
            return decideWithOutOfPositionStarters(own, opponent, side, available);
        }
        return decideWithNaturalStarters(own, opponent, side, available, feasible);
    }

    private PreMatchDecision withStrengthFactorOf(SideSelection selection, PreMatchDecision decision) {
        Team team = decision.team().withStrengthFactor(selection.strengthFactor());
        return new PreMatchDecision(team, decision.evaluation(), decision.band(), decision.formation(),
                decision.rosterOrder());
    }

    private List<Player> listAvailable(Squad own, SideSelection selection) {
        return selection.availableAmong(own.players());
    }

    private List<Formation> listFeasibleFormations(List<Player> available) {
        return feasibleFormations.amongPlayers(available);
    }

    private PreMatchDecision decideWithNaturalStarters(Squad own, Squad opponent, MatchSide side,
            List<Player> available, List<Formation> feasible) {
        Assessment assessment = assess(available, opponent, side);
        Formation formation = pickFormation(feasible, assessment.response());
        PlayStyle style = chooseStyle(assessment.response(), formation);
        Team team = buildTeam(own, available, formation, style);
        return new PreMatchDecision(team, assessment.evaluation(), assessment.band(), formation, own.players());
    }

    private PreMatchDecision decideWithOutOfPositionStarters(Squad own, Squad opponent, MatchSide side,
            List<Player> available) {
        requireEnoughPlayersForAFormation(available);
        Assessment assessment = assess(available, opponent, side);
        FallbackStarters fallback = pickFallbackStarters(available, assessment.response());
        PlayStyle style = chooseStyle(assessment.response(), fallback.formation());
        Team team = buildTeamWithFallbackStarters(own, available, fallback, style);
        return new PreMatchDecision(team, assessment.evaluation(), assessment.band(), fallback.formation(),
                own.players());
    }

    private PreMatchDecision decideFromDraft(Squad own, Squad opponent, MatchSide side, SideSelection selection,
            LineupDraft draft) {
        List<Player> available = listAvailable(own, selection);
        Assessment assessment = assess(available, opponent, side);
        PlayStyle style = styleOfDraft(draft, assessment.response());
        Team team = buildTeamFromDraft(own, selection, draft, style);
        return new PreMatchDecision(team, assessment.evaluation(), assessment.band(), draft.formation(),
                own.players());
    }

    private void requireEnoughPlayersForAFormation(List<Player> available) {
        if (available.size() < Team.STARTERS_COUNT) {
            throw feasibleFormations.noFeasibleFormation();
        }
    }

    private Assessment assess(List<Player> available, Squad opponent, MatchSide side) {
        double evaluation = evaluate(available, opponent, side);
        AssessmentBand band = classify(evaluation);
        BandResponse response = respondTo(band);
        return new Assessment(evaluation, band, response);
    }

    private double evaluate(List<Player> available, Squad opponent, MatchSide side) {
        double ownStrength = teamStrength.of(available);
        double opponentStrength = teamStrength.of(opponent);
        double fieldBonus = fieldBonusOf(side);
        return ownStrength - opponentStrength + fieldBonus;
    }

    private double fieldBonusOf(MatchSide side) {
        double weight = assessment.homeFieldWeight();
        return switch (side) {
            case HOME -> weight;
            case AWAY -> -weight;
        };
    }

    private AssessmentBand classify(double evaluation) {
        return assessment.bandOf(evaluation);
    }

    private BandResponse respondTo(AssessmentBand band) {
        return bandResponses.responseOf(band);
    }

    private Formation pickFormation(List<Formation> feasible, BandResponse response) {
        return formationPicker.pickClosestToGrade(feasible, response.formationGrade());
    }

    private PlayStyle styleOfDraft(LineupDraft draft, BandResponse response) {
        Optional<PlayStyle> chosenByUser = draft.style();
        if (chosenByUser.isPresent()) {
            return chosenByUser.get();
        }
        return chooseStyle(response, draft.formation());
    }

    private PlayStyle chooseStyle(BandResponse response, Formation formation) {
        boolean isMoreOffensiveThanBand = formation.grade() > response.formationGrade();
        return isMoreOffensiveThanBand ? PlayStyle.DEFENSIVE : response.style();
    }

    private Team buildTeam(Squad own, List<Player> available, Formation formation, PlayStyle style) {
        List<Player> starters = starterPicker.pick(available, formation);
        List<Player> bench = benchPicker.pick(available, starters);
        return new Team(own.name(), style, starters, bench);
    }

    private FallbackStarters pickFallbackStarters(List<Player> available, BandResponse response) {
        int targetGrade = response.formationGrade();
        return fallbackStarterPicker.pick(available, targetGrade);
    }

    private Team buildTeamWithFallbackStarters(Squad own, List<Player> available, FallbackStarters fallback,
            PlayStyle style) {
        List<Player> bench = benchPicker.pick(available, fallback.starters());
        return new Team(own.name(), style, fallback.starters(), bench, fallback.startingSectors());
    }

    private Team buildTeamFromDraft(Squad own, SideSelection selection, LineupDraft draft, PlayStyle style) {
        List<Player> unavailable = selection.unavailable();
        return draftTeamBuilder.build(own, unavailable, draft, style);
    }

    private record Assessment(double evaluation, AssessmentBand band, BandResponse response) {
    }
}
