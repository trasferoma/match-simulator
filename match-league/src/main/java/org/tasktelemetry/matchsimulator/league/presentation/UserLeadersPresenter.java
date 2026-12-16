package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class UserLeadersPresenter {

    private static final int WINNER_POSITION = 1;
    private static final List<String> NO_LINES = List.of();

    private final UserMessages messages;
    private final PodiumSelector podiumSelector;
    private final HundredthsFormatter hundredthsFormatter;

    public UserLeadersPresenter(UserMessages leagueMessages, PodiumSelector podiumSelector,
            HundredthsFormatter hundredthsFormatter) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.podiumSelector = Objects.requireNonNull(podiumSelector, "podium selector must not be null");
        this.hundredthsFormatter = Objects.requireNonNull(hundredthsFormatter,
                "hundredths formatter must not be null");
    }

    public static UserLeadersPresenter standard(UserMessages leagueMessages) {
        PodiumSelector podiumSelector = PodiumSelector.standard();
        HundredthsFormatter hundredthsFormatter = new HundredthsFormatter();
        return new UserLeadersPresenter(leagueMessages, podiumSelector, hundredthsFormatter);
    }

    public String titleOf() {
        return messages.text(LeagueText.SEASON_LEADERS_TITLE);
    }

    public List<String> linesOf(Season finished, String userTeamName) {
        League league = finished.league();
        TallyLedger tallies = finished.tallies();
        int closedRounds = finished.closedRoundCount();
        SeasonPodiums podiums = podiumSelector.select(league, tallies, closedRounds);
        Optional<GroupPodium> podium = podiumOfTheGroupWith(userTeamName, league, podiums);
        return podium
                .map(found -> describePodium(found, league, userTeamName))
                .orElse(NO_LINES);
    }

    private Optional<GroupPodium> podiumOfTheGroupWith(String teamName, League league, SeasonPodiums podiums) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(teamName))
                .findFirst()
                .flatMap(group -> podiums.podiumOf(group.division(), group.index()));
    }

    private List<String> describePodium(GroupPodium podium, League league, String userTeamName) {
        Stream<String> scorerLines = podium.scorers().stream()
                .filter(row -> isOfTheTeam(league, row.playerId(), userTeamName))
                .map(this::describeScorer);
        Stream<String> goalkeeperLines = podium.goalkeepers().stream()
                .filter(row -> isOfTheTeam(league, row.playerId(), userTeamName))
                .map(this::describeGoalkeeper);
        return Stream.concat(scorerLines, goalkeeperLines).toList();
    }

    private boolean isOfTheTeam(League league, PlayerId playerId, String teamName) {
        Optional<String> currentTeam = league.teamNameOf(playerId);
        return currentTeam.isPresent() && currentTeam.get().equals(teamName);
    }

    private String describeScorer(ScorerRow row) {
        String playerName = row.player().playerName();
        if (row.position() == WINNER_POSITION) {
            return messages.text(LeagueText.SEASON_LEADERS_TOP_SCORER, playerName, row.goals());
        }
        return messages.text(LeagueText.SEASON_LEADERS_PLACED_SCORER, playerName, row.position(), row.goals());
    }

    private String describeGoalkeeper(GoalkeeperRow row) {
        String playerName = row.player().playerName();
        String concededPer90 = hundredthsFormatter.format(row.concededPer90Hundredths());
        if (row.position() == WINNER_POSITION) {
            return messages.text(LeagueText.SEASON_LEADERS_TOP_GOALKEEPER, playerName, concededPer90);
        }
        return messages.text(LeagueText.SEASON_LEADERS_PLACED_GOALKEEPER, playerName, row.position(),
                concededPer90);
    }
}
