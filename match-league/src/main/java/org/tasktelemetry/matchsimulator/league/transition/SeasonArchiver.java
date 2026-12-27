package org.tasktelemetry.matchsimulator.league.transition;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.history.GroupTable;
import org.tasktelemetry.matchsimulator.league.history.SeasonHonours;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

public final class SeasonArchiver {

    private final SeasonReviewer seasonReviewer;
    private final PodiumSelector podiumSelector;
    private final StandingsCalculator standingsCalculator = new StandingsCalculator();

    public SeasonArchiver(SeasonReviewer seasonReviewer) {
        this.seasonReviewer = Objects.requireNonNull(seasonReviewer, "season reviewer must not be null");
        PodiumSelector standardSelector = PodiumSelector.standard();
        this.podiumSelector = standardSelector;
    }

    public SeasonArchiver(SeasonReviewer seasonReviewer, PodiumSelector podiumSelector) {
        this.seasonReviewer = Objects.requireNonNull(seasonReviewer, "season reviewer must not be null");
        this.podiumSelector = Objects.requireNonNull(podiumSelector, "podium selector must not be null");
    }

    public static SeasonArchiver standard() {
        SeasonReviewer seasonReviewer = SeasonReviewer.standard();
        return new SeasonArchiver(seasonReviewer);
    }

    public SeasonRecord archive(Season finished) {
        Objects.requireNonNull(finished, "finished season must not be null");
        requireOver(finished);
        int seasonNumber = finished.seasonNumber();
        RatingLedger ratings = finished.ratings();
        Optional<UserSeasonOutcome> userOutcome = outcomeOfTheUserTeam(finished);
        SeasonPodiums podiums = selectPodiums(finished);
        SeasonHonours honours = collectHonours(finished);
        return new SeasonRecord(seasonNumber, ratings, userOutcome, podiums, honours);
    }

    private SeasonPodiums selectPodiums(Season finished) {
        TallyLedger tallies = finished.tallies();
        int closedRounds = finished.closedRoundCount();
        return podiumSelector.select(finished.league(), tallies, closedRounds);
    }

    private SeasonHonours collectHonours(Season finished) {
        List<GroupTable> tables = finished.league().groups().stream()
                .map(group -> finalTableOf(finished, group))
                .toList();
        Cup cup = finished.cup();
        Optional<String> cupWinner = cup.winner();
        Map<String, CupSummary> cupResults = summarizeCupOfEveryTeam(finished);
        return new SeasonHonours(tables, cupWinner, cupResults);
    }

    private Map<String, CupSummary> summarizeCupOfEveryTeam(Season finished) {
        Cup cup = finished.cup();
        Map<String, CupSummary> results = new TreeMap<>();
        for (LeagueGroup group : finished.league().groups()) {
            for (String team : group.teamNames()) {
                CupSummary summary = seasonReviewer.cupSummaryOf(cup, team);
                results.put(team, summary);
            }
        }
        return results;
    }

    private GroupTable finalTableOf(Season finished, LeagueGroup group) {
        Standings standings = standingsCalculator.calculate(finished, group);
        List<String> teams = standings.rows().stream()
                .map(StandingsRow::teamName)
                .toList();
        return new GroupTable(group.division(), group.index(), teams);
    }

    private void requireOver(Season season) {
        if (!season.isOver()) {
            throw new IllegalArgumentException("only a finished season can be archived: season "
                    + season.seasonNumber() + " has only " + season.closedRoundCount() + " closed rounds");
        }
    }

    private Optional<UserSeasonOutcome> outcomeOfTheUserTeam(Season finished) {
        if (finished.league().userTeam().isEmpty()) {
            return Optional.empty();
        }
        SeasonReview review = seasonReviewer.review(finished);
        UserSeasonOutcome outcome = new UserSeasonOutcome(review.division(), review.finalPosition(), review.cup());
        return Optional.of(outcome);
    }
}
