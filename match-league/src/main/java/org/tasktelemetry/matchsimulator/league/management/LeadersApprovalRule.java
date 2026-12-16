package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class LeadersApprovalRule {

    private static final int WINNER_POSITION = 1;
    private static final List<ApprovalChange> NO_CHANGES = List.of();

    private final LeadersImpactProfile profile;

    public LeadersApprovalRule(LeadersImpactProfile profile) {
        this.profile = Objects.requireNonNull(profile, "leaders impact profile must not be null");
    }

    public List<ApprovalChange> ofSeasonEnd(SeasonPodiums podiums, League league, String userTeam) {
        Objects.requireNonNull(podiums, "season podiums must not be null");
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(userTeam, "user team must not be null");
        LeagueGroup userGroup = groupOfTheUserTeam(league, userTeam);
        Optional<GroupPodium> podium = findPodiumOf(userGroup, podiums);
        return podium
                .map(groupPodium -> changesOf(groupPodium, league, userTeam))
                .orElse(NO_CHANGES);
    }

    private Optional<GroupPodium> findPodiumOf(LeagueGroup group, SeasonPodiums podiums) {
        return podiums.podiumOf(group.division(), group.index());
    }

    private List<ApprovalChange> changesOf(GroupPodium podium, League league, String userTeam) {
        Stream<ApprovalChange> scorerChanges = changesOfScorers(podium, league, userTeam);
        Stream<ApprovalChange> goalkeeperChanges = changesOfGoalkeepers(podium, league, userTeam);
        return Stream.concat(scorerChanges, goalkeeperChanges).toList();
    }

    private Stream<ApprovalChange> changesOfScorers(GroupPodium podium, League league, String userTeam) {
        return podium.scorers().stream()
                .filter(row -> isOfTheTeam(league, row.playerId(), userTeam))
                .map(this::changeOfScorer)
                .flatMap(Optional::stream);
    }

    private Stream<ApprovalChange> changesOfGoalkeepers(GroupPodium podium, League league, String userTeam) {
        return podium.goalkeepers().stream()
                .filter(row -> isOfTheTeam(league, row.playerId(), userTeam))
                .map(this::changeOfGoalkeeper)
                .flatMap(Optional::stream);
    }

    private Optional<ApprovalChange> changeOfScorer(ScorerRow row) {
        OptionalInt bonusTenths = profile.scorerBonusTenthsOf(row.position());
        ApprovalReason reason = isWinner(row.position())
                ? ApprovalReason.SCORERS_WINNER
                : ApprovalReason.SCORERS_PODIUM;
        List<String> arguments = argumentsOf(row.player(), row.position(), row.goals());
        return changeOf(reason, bonusTenths, arguments);
    }

    private Optional<ApprovalChange> changeOfGoalkeeper(GoalkeeperRow row) {
        OptionalInt bonusTenths = profile.goalkeeperBonusTenthsOf(row.position());
        ApprovalReason reason = isWinner(row.position())
                ? ApprovalReason.GOALKEEPERS_WINNER
                : ApprovalReason.GOALKEEPERS_PODIUM;
        List<String> arguments = argumentsOf(row.player(), row.position(), row.concededPer90Hundredths());
        return changeOf(reason, bonusTenths, arguments);
    }

    private Optional<ApprovalChange> changeOf(ApprovalReason reason, OptionalInt bonusTenths,
            List<String> arguments) {
        if (bonusTenths.isEmpty()) {
            return Optional.empty();
        }
        ApprovalChange change = new ApprovalChange(reason, bonusTenths.getAsInt(), arguments);
        return Optional.of(change);
    }

    private List<String> argumentsOf(PlayerKey player, int position, int value) {
        String positionText = String.valueOf(position);
        String valueText = String.valueOf(value);
        return List.of(player.playerName(), positionText, valueText);
    }

    private LeagueGroup groupOfTheUserTeam(League league, String userTeam) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(userTeam))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + userTeam));
    }

    private boolean isOfTheTeam(League league, PlayerId playerId, String team) {
        Optional<String> currentTeam = league.teamNameOf(playerId);
        return currentTeam.isPresent() && currentTeam.get().equals(team);
    }

    private boolean isWinner(int position) {
        return position == WINNER_POSITION;
    }
}
