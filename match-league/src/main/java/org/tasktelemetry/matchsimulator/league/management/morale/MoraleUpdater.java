package org.tasktelemetry.matchsimulator.league.management.morale;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.CupObjectiveRule;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositionRanker;
import org.tasktelemetry.matchsimulator.league.management.ExpectedResultModel;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.MatchApprovalRule;
import org.tasktelemetry.matchsimulator.league.management.MatchImpactProfile;
import org.tasktelemetry.matchsimulator.league.management.MatchOutcome;
import org.tasktelemetry.matchsimulator.league.management.MilestoneApprovalRule;
import org.tasktelemetry.matchsimulator.league.management.MilestoneProfile;
import org.tasktelemetry.matchsimulator.league.management.MilestoneSurpriseCalculator;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjectiveRule;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.management.StandingsApprovalRule;
import org.tasktelemetry.matchsimulator.league.management.StandingsImpactProfile;
import org.tasktelemetry.matchsimulator.league.management.StreakApprovalRule;
import org.tasktelemetry.matchsimulator.league.management.StreakStep;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.transition.MovementProfile;

public final class MoraleUpdater {

    private final MoraleProfile profile;
    private final MatchApprovalRule matchRule;
    private final StandingsApprovalRule standingsRule;
    private final StreakApprovalRule streakRule;
    private final MilestoneApprovalRule milestoneRule;

    public MoraleUpdater(MoraleProfile profile, MatchApprovalRule matchRule, StandingsApprovalRule standingsRule,
            StreakApprovalRule streakRule, MilestoneApprovalRule milestoneRule) {
        this.profile = Objects.requireNonNull(profile, "morale profile must not be null");
        this.matchRule = Objects.requireNonNull(matchRule, "match approval rule must not be null");
        this.standingsRule = Objects.requireNonNull(standingsRule, "standings approval rule must not be null");
        this.streakRule = Objects.requireNonNull(streakRule, "streak approval rule must not be null");
        this.milestoneRule = Objects.requireNonNull(milestoneRule, "milestone approval rule must not be null");
    }

    public static MoraleUpdater standard() {
        MoraleProfile moraleProfile = MoraleProfile.defaults();
        ManagementProfile management = ManagementProfile.defaults();
        MatchImpactProfile matchImpact = management.matchImpact();
        SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
        ExpectedResultModel expectedResultModel = new ExpectedResultModel(matchImpact);
        MatchApprovalRule matchRule = new MatchApprovalRule(strengthMeter, expectedResultModel, matchImpact);
        ExpectedPositionRanker positionRanker = new ExpectedPositionRanker(strengthMeter);
        StandingsImpactProfile standingsImpact = management.standingsImpact();
        MovementProfile movementProfile = MovementProfile.defaults();
        SeasonObjectiveRule objectiveRule = new SeasonObjectiveRule(positionRanker, standingsImpact, movementProfile);
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        StandingsApprovalRule standingsRule = new StandingsApprovalRule(objectiveRule, standingsCalculator,
                standingsImpact);
        StreakApprovalRule streakRule = new StreakApprovalRule(management.streak());
        MilestoneProfile milestones = management.milestones();
        CupObjectiveRule cupObjectiveRule = new CupObjectiveRule(strengthMeter, expectedResultModel, milestones);
        MilestoneSurpriseCalculator surpriseCalculator = new MilestoneSurpriseCalculator(positionRanker,
                movementProfile, milestones.surprise());
        MilestoneApprovalRule milestoneRule = new MilestoneApprovalRule(milestones, cupObjectiveRule,
                surpriseCalculator);
        return new MoraleUpdater(moraleProfile, matchRule, standingsRule, streakRule, milestoneRule);
    }

    public LeagueMorale afterRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        requireClosedRound(season);
        List<MatchResult> lastRound = season.closedResults().getLast();
        int previousRounds = season.closedRoundCount() - 1;
        LeagueMorale updated = season.morale();
        for (MatchResult result : lastRound) {
            LeagueMorale afterHome = afterLeagueMatchOf(season, updated, result, result.home(), previousRounds);
            updated = afterLeagueMatchOf(season, afterHome, result, result.away(), previousRounds);
        }
        return updated;
    }

    public LeagueMorale afterCupTurn(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        CupTurnResult turn = lastClosedCupTurn(season);
        LeagueMorale updated = season.morale();
        for (CupTie tie : turn.ties()) {
            LeagueMorale afterHome = afterCupTieOf(season, updated, turn, tie, tie.home());
            updated = afterCupTieOf(season, afterHome, turn, tie, tie.away());
        }
        return updated;
    }

    private LeagueMorale afterLeagueMatchOf(Season season, LeagueMorale morale, MatchResult result, String team,
            int previousRounds) {
        TeamMorale current = morale.moraleOf(team);
        MatchOutcome outcome = matchRule.outcomeOf(result, team);
        StreakStep streakStep = streakRule.advance(current.winningStreak(), current.losingStreak(), outcome);
        List<ApprovalChange> changes = collectRoundChanges(season, result, team, outcome, streakStep,
                previousRounds);
        TeamMorale updated = applyClosing(current, changes, streakStep);
        return morale.with(team, updated);
    }

    private LeagueMorale afterCupTieOf(Season season, LeagueMorale morale, CupTurnResult turn, CupTie tie,
            String team) {
        TeamMorale current = morale.moraleOf(team);
        MatchOutcome outcome = matchRule.outcomeOf(tie, team);
        StreakStep streakStep = streakRule.advance(current.winningStreak(), current.losingStreak(), outcome);
        List<ApprovalChange> changes = collectCupChanges(season, turn, tie, team, outcome, streakStep);
        TeamMorale updated = applyClosing(current, changes, streakStep);
        return morale.with(team, updated);
    }

    private List<ApprovalChange> collectRoundChanges(Season season, MatchResult result, String team,
            MatchOutcome outcome, StreakStep streakStep, int previousRounds) {
        League league = season.league();
        Stream<ApprovalChange> matchChange = matchRule.ofLeagueMatch(league, result, team).stream();
        Stream<ApprovalChange> marginChange = matchRule.ofGoalMargin(result, team).stream();
        String opponent = opponentOf(result.home(), result.away(), team);
        Stream<ApprovalChange> surpriseChange = standingsRule
                .ofMatchSurprise(season, team, opponent, outcome, previousRounds).stream();
        Stream<ApprovalChange> streakChanges = streakStep.changes().stream();
        Stream<ApprovalChange> standingsChange = standingsRule.ofStandings(season, team).stream();
        return Stream.of(matchChange, marginChange, surpriseChange, streakChanges, standingsChange)
                .flatMap(changes -> changes)
                .toList();
    }

    private List<ApprovalChange> collectCupChanges(Season season, CupTurnResult turn, CupTie tie, String team,
            MatchOutcome outcome, StreakStep streakStep) {
        League league = season.league();
        Cup cup = season.cup();
        Stream<ApprovalChange> tieChange = cupTieChangeOf(league, cup, turn, tie, team);
        Stream<ApprovalChange> marginChange = matchRule.ofGoalMargin(tie, team).stream();
        String opponent = opponentOf(tie.home(), tie.away(), team);
        int previousRounds = season.closedRoundCount();
        Stream<ApprovalChange> surpriseChange = standingsRule
                .ofMatchSurprise(season, team, opponent, outcome, previousRounds).stream();
        Stream<ApprovalChange> milestone = milestoneRule.ofCupTurn(league, cup, turn, team).stream();
        Stream<ApprovalChange> cupObjective = milestoneRule.ofCupObjective(league, cup, turn, tie, team).stream();
        Stream<ApprovalChange> streakChanges = streakStep.changes().stream();
        return Stream.of(tieChange, marginChange, surpriseChange, milestone, cupObjective, streakChanges)
                .flatMap(changes -> changes)
                .toList();
    }

    private Stream<ApprovalChange> cupTieChangeOf(League league, Cup cup, CupTurnResult turn, CupTie tie,
            String team) {
        if (isCupFinal(cup, turn)) {
            return Stream.empty();
        }
        return matchRule.ofCupTie(league, tie, team).stream();
    }

    private TeamMorale applyClosing(TeamMorale current, List<ApprovalChange> changes, StreakStep streakStep) {
        TeamMorale applied = current.applying(changes, profile);
        return applied.withStreaks(streakStep.winningStreak(), streakStep.losingStreak());
    }

    private boolean isCupFinal(Cup cup, CupTurnResult turn) {
        return turn.turn() == cup.turnCount();
    }

    private String opponentOf(String home, String away, String team) {
        return home.equals(team) ? away : home;
    }

    private void requireClosedRound(Season season) {
        if (season.closedRoundCount() == 0) {
            throw new IllegalStateException("the morale is updated after a closed round, but none is closed");
        }
    }

    private CupTurnResult lastClosedCupTurn(Season season) {
        List<CupTurnResult> closedTurns = season.cup().closedTurns();
        if (closedTurns.isEmpty()) {
            throw new IllegalStateException("the morale is updated after a closed cup turn, but none is closed");
        }
        return closedTurns.getLast();
    }
}
