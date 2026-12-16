package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.transition.MovementPlanner;
import org.tasktelemetry.matchsimulator.league.transition.MovementProfile;
import org.tasktelemetry.matchsimulator.league.transition.SeasonMovements;

public final class ManagementApprovalUpdater {

    private final ManagementProfile profile;
    private final MatchApprovalRule matchRule;
    private final StandingsApprovalRule standingsRule;
    private final StreakApprovalRule streakRule;
    private final MilestoneApprovalRule milestoneRule;
    private final MovementPlanner movementPlanner;
    private final PodiumSelector podiumSelector;
    private final LeadersApprovalRule leadersRule;
    private final FinancesApprovalRule financesRule;

    public ManagementApprovalUpdater(ManagementProfile profile, MatchApprovalRule matchRule,
            StandingsApprovalRule standingsRule, StreakApprovalRule streakRule,
            MilestoneApprovalRule milestoneRule, MovementPlanner movementPlanner) {
        this(profile, matchRule, standingsRule, streakRule, milestoneRule, movementPlanner,
                PodiumSelector.standard(), leadersRuleOf(profile));
    }

    public ManagementApprovalUpdater(ManagementProfile profile, MatchApprovalRule matchRule,
            StandingsApprovalRule standingsRule, StreakApprovalRule streakRule,
            MilestoneApprovalRule milestoneRule, MovementPlanner movementPlanner,
            PodiumSelector podiumSelector, LeadersApprovalRule leadersRule) {
        this.profile = Objects.requireNonNull(profile, "management profile must not be null");
        this.matchRule = Objects.requireNonNull(matchRule, "match approval rule must not be null");
        this.standingsRule = Objects.requireNonNull(standingsRule, "standings approval rule must not be null");
        this.streakRule = Objects.requireNonNull(streakRule, "streak approval rule must not be null");
        this.milestoneRule = Objects.requireNonNull(milestoneRule, "milestone approval rule must not be null");
        this.movementPlanner = Objects.requireNonNull(movementPlanner, "movement planner must not be null");
        this.podiumSelector = Objects.requireNonNull(podiumSelector, "podium selector must not be null");
        this.leadersRule = Objects.requireNonNull(leadersRule, "leaders approval rule must not be null");
        this.financesRule = financesRuleOf(this.profile);
    }

    public static ManagementApprovalUpdater standard() {
        ManagementProfile profile = ManagementProfile.defaults();
        MatchImpactProfile matchImpact = profile.matchImpact();
        SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
        ExpectedResultModel expectedResultModel = new ExpectedResultModel(matchImpact);
        MatchApprovalRule matchRule = new MatchApprovalRule(strengthMeter, expectedResultModel, matchImpact);
        ExpectedPositionRanker positionRanker = new ExpectedPositionRanker(strengthMeter);
        StandingsImpactProfile standingsImpact = profile.standingsImpact();
        MovementProfile movementProfile = MovementProfile.defaults();
        SeasonObjectiveRule objectiveRule = new SeasonObjectiveRule(positionRanker, standingsImpact, movementProfile);
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        StandingsApprovalRule standingsRule = new StandingsApprovalRule(objectiveRule, standingsCalculator,
                standingsImpact);
        StreakApprovalRule streakRule = new StreakApprovalRule(profile.streak());
        MilestoneProfile milestones = profile.milestones();
        CupObjectiveRule cupObjectiveRule = new CupObjectiveRule(strengthMeter, expectedResultModel, milestones);
        MilestoneSurpriseCalculator surpriseCalculator = new MilestoneSurpriseCalculator(positionRanker,
                movementProfile, milestones.surprise());
        MilestoneApprovalRule milestoneRule = new MilestoneApprovalRule(milestones, cupObjectiveRule,
                surpriseCalculator);
        MovementPlanner movementPlanner = new MovementPlanner();
        PodiumSelector podiumSelector = PodiumSelector.standard();
        LeadersApprovalRule leadersRule = leadersRuleOf(profile);
        return new ManagementApprovalUpdater(profile, matchRule, standingsRule, streakRule, milestoneRule,
                movementPlanner, podiumSelector, leadersRule);
    }

    private static LeadersApprovalRule leadersRuleOf(ManagementProfile profile) {
        Objects.requireNonNull(profile, "management profile must not be null");
        LeadersImpactProfile leadersImpact = profile.leadersImpact();
        return new LeadersApprovalRule(leadersImpact);
    }

    private static FinancesApprovalRule financesRuleOf(ManagementProfile profile) {
        FinancesImpactProfile financesImpact = profile.financesImpact();
        return new FinancesApprovalRule(financesImpact);
    }

    public ManagementApproval afterRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        String userTeam = userTeamOf(season);
        requireClosedRound(season);
        MatchResult userResult = userResultOfLastRound(season, userTeam);
        MatchOutcome outcome = outcomeOfLeagueMatch(userResult, userTeam);
        StreakStep streakStep = advanceStreak(season, outcome);
        List<ApprovalChange> changes = collectRoundChanges(season, userResult, outcome, streakStep, userTeam);
        ManagementApproval afterClosing = applyClosing(season, changes, streakStep);
        ManagementApproval afterFinances = addFinancesChanges(season, afterClosing, userTeam);
        return addSeasonEndChanges(season, afterFinances, userTeam);
    }

    public ManagementApproval afterCupTurn(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        String userTeam = userTeamOf(season);
        CupTurnResult turn = lastClosedCupTurn(season);
        Optional<CupTie> userTie = userTieOf(turn, userTeam);
        return userTie
                .map(tie -> closeCupTurnOfTheUser(season, turn, tie, userTeam))
                .orElseGet(season::managementApproval);
    }

    private ManagementApproval closeCupTurnOfTheUser(Season season, CupTurnResult turn, CupTie userTie,
            String userTeam) {
        MatchOutcome outcome = outcomeOfCupTie(userTie, userTeam);
        StreakStep streakStep = advanceStreak(season, outcome);
        List<ApprovalChange> changes = collectCupChanges(season, turn, userTie, outcome, streakStep, userTeam);
        return applyClosing(season, changes, streakStep);
    }

    private List<ApprovalChange> collectRoundChanges(Season season, MatchResult userResult,
            MatchOutcome outcome, StreakStep streakStep, String userTeam) {
        League league = season.league();
        Stream<ApprovalChange> matchChange = matchRule.ofLeagueMatch(league, userResult, userTeam).stream();
        Stream<ApprovalChange> marginChange = matchRule.ofGoalMargin(userResult, userTeam).stream();
        String home = userResult.home();
        String away = userResult.away();
        String opponent = opponentOf(home, away, userTeam);
        int previousRounds = season.closedRoundCount() - 1;
        Stream<ApprovalChange> surpriseChange = standingsRule
                .ofMatchSurprise(season, userTeam, opponent, outcome, previousRounds).stream();
        Stream<ApprovalChange> streakChanges = streakStep.changes().stream();
        Stream<ApprovalChange> standingsChange = standingsRule.ofStandings(season, userTeam).stream();
        return Stream.of(matchChange, marginChange, surpriseChange, streakChanges, standingsChange)
                .flatMap(changes -> changes)
                .toList();
    }

    private List<ApprovalChange> collectCupChanges(Season season, CupTurnResult turn, CupTie userTie,
            MatchOutcome outcome, StreakStep streakStep, String userTeam) {
        Stream<ApprovalChange> tieChange = cupTieChangeOf(season, turn, userTie, userTeam);
        Stream<ApprovalChange> marginChange = matchRule.ofGoalMargin(userTie, userTeam).stream();
        String home = userTie.home();
        String away = userTie.away();
        String opponent = opponentOf(home, away, userTeam);
        int previousRounds = season.closedRoundCount();
        Stream<ApprovalChange> surpriseChange = standingsRule
                .ofMatchSurprise(season, userTeam, opponent, outcome, previousRounds).stream();
        League league = season.league();
        Cup cup = season.cup();
        Stream<ApprovalChange> milestone = milestoneRule.ofCupTurn(league, cup, turn, userTeam).stream();
        Stream<ApprovalChange> cupObjective = milestoneRule.ofCupObjective(league, cup, turn, userTie, userTeam).stream();
        Stream<ApprovalChange> streakChanges = streakStep.changes().stream();
        return Stream.of(tieChange, marginChange, surpriseChange, milestone, cupObjective, streakChanges)
                .flatMap(changes -> changes)
                .toList();
    }

    private Stream<ApprovalChange> cupTieChangeOf(Season season, CupTurnResult turn, CupTie userTie,
            String userTeam) {
        if (isCupFinal(season.cup(), turn)) {
            return Stream.empty();
        }
        return matchRule.ofCupTie(season.league(), userTie, userTeam).stream();
    }

    private ManagementApproval applyClosing(Season season, List<ApprovalChange> changes, StreakStep streakStep) {
        ManagementApproval current = season.managementApproval();
        ManagementApproval applied = current.applying(changes, profile);
        return applied.withStreaks(streakStep.winningStreak(), streakStep.losingStreak());
    }

    private ManagementApproval addFinancesChanges(Season season, ManagementApproval approval, String userTeam) {
        List<ApprovalChange> changes = financesRule.ofFinances(season, userTeam);
        ManagementApproval updated = approval;
        for (ApprovalChange change : changes) {
            updated = updated.applyingBeyondDropLimit(change, profile);
        }
        return updated;
    }

    private ManagementApproval addSeasonEndChanges(Season season, ManagementApproval approval,
            String userTeam) {
        if (!season.isOver()) {
            return approval;
        }
        ManagementApproval afterMilestone = addSeasonEndMilestone(season, approval, userTeam);
        ManagementApproval afterLeaders = addLeadersBonuses(season, afterMilestone, userTeam);
        return applySeasonObjectiveFloor(season, afterLeaders, userTeam);
    }

    private ManagementApproval applySeasonObjectiveFloor(Season season, ManagementApproval approval, String userTeam) {
        if (!standingsRule.seasonObjectiveReached(season, userTeam)) {
            return approval;
        }
        int floorTenths = seasonObjectiveFloorOf(season, userTeam);
        int maximumTenths = profile.scale().maximumTenths();
        int attainableFloorTenths = Math.min(floorTenths, maximumTenths);
        int raiseTenths = attainableFloorTenths - approval.valueTenths();
        if (raiseTenths <= 0) {
            return approval;
        }
        List<String> arguments = List.of();
        ApprovalChange change = new ApprovalChange(ApprovalReason.SEASON_OBJECTIVES_FLOOR, raiseTenths, arguments);
        return approval.applyingSeasonEnd(change, profile);
    }

    private int seasonObjectiveFloorOf(Season season, String userTeam) {
        League league = season.league();
        Cup cup = season.cup();
        boolean cupObjectiveSatisfied = milestoneRule.cupObjectiveSatisfied(league, cup, userTeam);
        return cupObjectiveSatisfied ? ManagementProfile.ALL_OBJECTIVES_FLOOR_TENTHS
                : ManagementProfile.LEAGUE_OBJECTIVE_FLOOR_TENTHS;
    }

    private ManagementApproval addSeasonEndMilestone(Season season, ManagementApproval approval,
            String userTeam) {
        if (!everySeriesHasOneGroup(season.league())) {
            return approval;
        }
        SeasonMovements movements = movementPlanner.plan(season);
        League league = season.league();
        Optional<ApprovalChange> milestone = milestoneRule.ofSeasonEnd(league, movements, userTeam);
        return milestone.map(change -> approval.applyingSeasonEnd(change, profile))
                .orElse(approval);
    }

    private ManagementApproval addLeadersBonuses(Season season, ManagementApproval approval, String userTeam) {
        League league = season.league();
        SeasonPodiums podiums = podiumSelector.select(league, season.tallies(), season.closedRoundCount());
        List<ApprovalChange> bonuses = leadersRule.ofSeasonEnd(podiums, league, userTeam);
        ManagementApproval updated = approval;
        for (ApprovalChange bonus : bonuses) {
            updated = updated.applyingSeasonEnd(bonus, profile);
        }
        return updated;
    }

    private boolean everySeriesHasOneGroup(League league) {
        List<String> divisions = league.groups().stream()
                .map(LeagueGroup::division)
                .toList();
        long distinctDivisions = divisions.stream()
                .distinct()
                .count();
        return distinctDivisions == divisions.size();
    }

    private StreakStep advanceStreak(Season season, MatchOutcome outcome) {
        ManagementApproval current = season.managementApproval();
        return streakRule.advance(current, outcome);
    }

    private MatchOutcome outcomeOfLeagueMatch(MatchResult result, String userTeam) {
        return matchRule.outcomeOf(result, userTeam);
    }

    private MatchOutcome outcomeOfCupTie(CupTie tie, String userTeam) {
        return matchRule.outcomeOf(tie, userTeam);
    }

    private boolean isCupFinal(Cup cup, CupTurnResult turn) {
        return turn.turn() == cup.turnCount();
    }

    private String userTeamOf(Season season) {
        return season.league().userTeam()
                .orElseThrow(() -> new IllegalArgumentException(
                        "the season league has no user team to update the approval for"));
    }

    private void requireClosedRound(Season season) {
        if (season.closedRoundCount() == 0) {
            throw new IllegalStateException("the approval is updated after a closed round, but none is closed");
        }
    }

    private MatchResult userResultOfLastRound(Season season, String userTeam) {
        List<List<MatchResult>> closedRounds = season.closedResults();
        List<MatchResult> lastRound = closedRounds.getLast();
        return lastRound.stream()
                .filter(result -> isPlayedBy(result, userTeam))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the user team " + userTeam
                        + " has no result in the last closed round"));
    }

    private CupTurnResult lastClosedCupTurn(Season season) {
        List<CupTurnResult> closedTurns = season.cup().closedTurns();
        if (closedTurns.isEmpty()) {
            throw new IllegalStateException("the approval is updated after a closed cup turn, but none is closed");
        }
        return closedTurns.getLast();
    }

    private Optional<CupTie> userTieOf(CupTurnResult turn, String userTeam) {
        return turn.ties().stream()
                .filter(tie -> tie.home().equals(userTeam) || tie.away().equals(userTeam))
                .findFirst();
    }

    private boolean isPlayedBy(MatchResult result, String team) {
        return result.home().equals(team) || result.away().equals(team);
    }

    private String opponentOf(String home, String away, String userTeam) {
        return home.equals(userTeam) ? away : home;
    }
}
