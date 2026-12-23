package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.league.tracking.TrackedTeams;
import org.tasktelemetry.matchsimulator.league.tracking.TrackingProfile;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class TrackedTeamsPresenter {

    private final UserMessages messages;
    private final StandingsCalculator standingsCalculator;
    private final TrackingProfile profile;

    public TrackedTeamsPresenter(UserMessages leagueMessages, StandingsCalculator standingsCalculator,
            TrackingProfile profile) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
        this.profile = Objects.requireNonNull(profile, "tracking profile must not be null");
    }

    public static TrackedTeamsPresenter standard(UserMessages leagueMessages,
            StandingsCalculator standingsCalculator) {
        TrackingProfile profile = TrackingProfile.defaults();
        return new TrackedTeamsPresenter(leagueMessages, standingsCalculator, profile);
    }

    public Optional<TeamTrackingView> buttonOf(Season season, String teamName) {
        League league = season.league();
        requireTeamOfTheLeague(league, teamName);
        boolean trackable = season.canTrackTeams() && !isUserTeam(league, teamName);
        if (!trackable) {
            return Optional.empty();
        }
        TeamTrackingView view = buttonOfTrackableTeam(season, teamName);
        return Optional.of(view);
    }

    public TeamTrackingView buttonOfTrackableTeam(Season season, String teamName) {
        TrackedTeams trackedTeams = season.trackedTeams();
        boolean tracked = trackedTeams.contains(teamName);
        boolean limitReached = !tracked && trackedTeams.size() >= profile.maxTeams();
        LeagueText labelText = tracked ? LeagueText.TRACKING_BUTTON_REMOVE : LeagueText.TRACKING_BUTTON_ADD;
        String label = messages.text(labelText);
        return new TeamTrackingView(tracked, label, !limitReached);
    }

    public Optional<TrackedRoundView> roundViewOf(Season season, List<String> groupTitles) {
        Objects.requireNonNull(groupTitles, "group titles must not be null");
        List<LeagueGroup> groups = season.league().groups();
        requireOneTitlePerGroup(groupTitles, groups);
        TrackedTeams trackedTeams = season.trackedTeams();
        List<List<MatchResult>> closedRounds = season.closedResults();
        if (trackedTeams.isEmpty() || closedRounds.isEmpty()) {
            return Optional.empty();
        }
        List<MatchResult> lastRound = closedRounds.getLast();
        List<TrackedTeamLineView> lines = trackedTeams.names().stream()
                .map(teamName -> describeLine(season, groupTitles, lastRound, teamName))
                .toList();
        String title = messages.text(LeagueText.TRACKED_ROUND_TITLE);
        TrackedRoundView view = new TrackedRoundView(title, lines);
        return Optional.of(view);
    }

    private TrackedTeamLineView describeLine(Season season, List<String> groupTitles, List<MatchResult> lastRound,
            String teamName) {
        MatchResult match = matchOf(lastRound, teamName);
        TeamScore score = scoreOf(match, teamName);
        List<LeagueGroup> groups = season.league().groups();
        int groupIndex = indexOfGroupWithTeam(groups, teamName);
        LeagueGroup group = groups.get(groupIndex);
        int position = positionOf(season, group, teamName);
        String groupTitle = groupTitles.get(groupIndex);
        TrackedOutcome outcome = outcomeOf(score);
        String outcomeLabel = messages.text(labelOf(outcome));
        String scoreText = messages.text(LeagueText.TRACKED_ROUND_SCORE, score.scored(), score.conceded(),
                score.opponent());
        String standing = messages.text(LeagueText.TRACKED_ROUND_STANDING, position, groupTitle);
        return new TrackedTeamLineView(teamName, outcome, outcomeLabel, scoreText, standing);
    }

    private TrackedOutcome outcomeOf(TeamScore score) {
        if (score.scored() > score.conceded()) {
            return TrackedOutcome.WON;
        }
        if (score.scored() == score.conceded()) {
            return TrackedOutcome.DRAWN;
        }
        return TrackedOutcome.LOST;
    }

    private LeagueText labelOf(TrackedOutcome outcome) {
        return switch (outcome) {
            case WON -> LeagueText.TRACKED_ROUND_OUTCOME_WON;
            case DRAWN -> LeagueText.TRACKED_ROUND_OUTCOME_DRAWN;
            case LOST -> LeagueText.TRACKED_ROUND_OUTCOME_LOST;
        };
    }

    private MatchResult matchOf(List<MatchResult> round, String teamName) {
        return round.stream()
                .filter(match -> match.home().equals(teamName) || match.away().equals(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "the last closed round has no match of the team " + teamName));
    }

    private TeamScore scoreOf(MatchResult match, String teamName) {
        boolean playedAtHome = match.home().equals(teamName);
        if (playedAtHome) {
            return new TeamScore(match.homeGoals(), match.awayGoals(), match.away());
        }
        return new TeamScore(match.awayGoals(), match.homeGoals(), match.home());
    }

    private int positionOf(Season season, LeagueGroup group, String teamName) {
        Standings standings = standingsCalculator.calculate(season, group);
        StandingsRow row = standings.rows().stream()
                .filter(candidate -> candidate.teamName().equals(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the standings have no row for " + teamName));
        return row.position();
    }

    private int indexOfGroupWithTeam(List<LeagueGroup> groups, String teamName) {
        return IntStream.range(0, groups.size())
                .filter(index -> groups.get(index).teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no group of the league has the team " + teamName));
    }

    private void requireTeamOfTheLeague(League league, String teamName) {
        league.teamNamed(teamName);
    }

    private void requireOneTitlePerGroup(List<String> groupTitles, List<LeagueGroup> groups) {
        if (groupTitles.size() != groups.size()) {
            throw new IllegalArgumentException("group titles must be one per group (" + groups.size() + "), were "
                    + groupTitles.size());
        }
    }

    private boolean isUserTeam(League league, String teamName) {
        return teamName.equals(league.userTeamName());
    }

    private record TeamScore(int scored, int conceded, String opponent) {
    }
}
