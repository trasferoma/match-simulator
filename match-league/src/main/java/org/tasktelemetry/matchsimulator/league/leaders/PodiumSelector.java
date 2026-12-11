package org.tasktelemetry.matchsimulator.league.leaders;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

public final class PodiumSelector {

    private final ScorersRanker scorersRanker;
    private final GoalkeepersRanker goalkeepersRanker;
    private final LeadersProfile profile;

    public PodiumSelector(ScorersRanker scorersRanker, GoalkeepersRanker goalkeepersRanker,
            LeadersProfile profile) {
        this.scorersRanker = Objects.requireNonNull(scorersRanker, "scorers ranker must not be null");
        this.goalkeepersRanker = Objects.requireNonNull(goalkeepersRanker, "goalkeepers ranker must not be null");
        this.profile = Objects.requireNonNull(profile, "leaders profile must not be null");
    }

    public static PodiumSelector standard() {
        LeadersProfile profile = LeadersProfile.defaults();
        ScorersRanker scorersRanker = new ScorersRanker(profile);
        GoalkeepersRanker goalkeepersRanker = new GoalkeepersRanker(profile);
        return new PodiumSelector(scorersRanker, goalkeepersRanker, profile);
    }

    public SeasonPodiums select(League league, TallyLedger ledger, int closedRounds) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(ledger, "ledger must not be null");
        List<GroupPodium> podiums = league.groups().stream()
                .map(group -> selectPodium(group, ledger, closedRounds))
                .toList();
        return new SeasonPodiums(podiums);
    }

    private GroupPodium selectPodium(LeagueGroup group, TallyLedger ledger, int closedRounds) {
        List<ScorerRow> scorers = scorersRanker.rank(ledger, group);
        List<GoalkeeperRow> goalkeepers = goalkeepersRanker.rank(ledger, group, closedRounds);
        List<ScorerRow> scorerPlaces = firstPlaces(scorers);
        List<GoalkeeperRow> goalkeeperPlaces = firstPlaces(goalkeepers);
        return new GroupPodium(group.division(), group.index(), scorerPlaces, goalkeeperPlaces);
    }

    private <T> List<T> firstPlaces(List<T> ranking) {
        return ranking.stream()
                .limit(profile.podiumSize())
                .toList();
    }
}
