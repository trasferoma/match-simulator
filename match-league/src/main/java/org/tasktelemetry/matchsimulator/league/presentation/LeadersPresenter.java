package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeepersRanker;
import org.tasktelemetry.matchsimulator.league.leaders.LeadersProfile;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.ScorersRanker;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class LeadersPresenter {

    private static final String NO_TEXT = "";

    private final UserMessages messages;
    private final ScorersRanker scorersRanker;
    private final GoalkeepersRanker goalkeepersRanker;
    private final LeadersProfile profile;
    private final HundredthsFormatter hundredthsFormatter;

    public LeadersPresenter(
            UserMessages leagueMessages,
            ScorersRanker scorersRanker,
            GoalkeepersRanker goalkeepersRanker,
            LeadersProfile profile,
            HundredthsFormatter hundredthsFormatter) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.scorersRanker = Objects.requireNonNull(scorersRanker, "scorers ranker must not be null");
        this.goalkeepersRanker = Objects.requireNonNull(goalkeepersRanker, "goalkeepers ranker must not be null");
        this.profile = Objects.requireNonNull(profile, "leaders profile must not be null");
        this.hundredthsFormatter = Objects.requireNonNull(hundredthsFormatter,
                "hundredths formatter must not be null");
    }

    public static LeadersPresenter standard(UserMessages leagueMessages) {
        LeadersProfile profile = LeadersProfile.defaults();
        ScorersRanker scorersRanker = new ScorersRanker(profile);
        GoalkeepersRanker goalkeepersRanker = new GoalkeepersRanker(profile);
        HundredthsFormatter hundredthsFormatter = new HundredthsFormatter();
        return new LeadersPresenter(leagueMessages, scorersRanker, goalkeepersRanker, profile, hundredthsFormatter);
    }

    public LeadersBoardView boardOf(Season season, List<String> groupTitles) {
        Objects.requireNonNull(groupTitles, "group titles must not be null");
        League league = season.league();
        List<LeagueGroup> groups = league.groups();
        requireOneTitlePerGroup(groupTitles, groups);
        String userTeamName = league.userTeam()
                .orElseThrow(() -> new IllegalArgumentException("the season league has no user team"));
        List<LeadersGroupView> groupViews = describeGroups(season, groupTitles, userTeamName);
        int userGroupIndex = indexOfGroupWithTeam(groups, userTeamName);
        return new LeadersBoardView(groupViews, userGroupIndex);
    }

    private List<LeadersGroupView> describeGroups(Season season, List<String> groupTitles, String userTeamName) {
        List<LeagueGroup> groups = season.league().groups();
        List<LeadersGroupView> views = new ArrayList<>();
        for (int index = 0; index < groups.size(); index++) {
            String title = groupTitles.get(index);
            LeagueGroup group = groups.get(index);
            LeadersGroupView view = describeGroup(title, group, season, userTeamName);
            views.add(view);
        }
        return views;
    }

    private void requireOneTitlePerGroup(List<String> groupTitles, List<LeagueGroup> groups) {
        if (groupTitles.size() != groups.size()) {
            throw new IllegalArgumentException("group titles must be one per group (" + groups.size() + "), were "
                    + groupTitles.size());
        }
    }

    private int indexOfGroupWithTeam(List<LeagueGroup> groups, String teamName) {
        return IntStream.range(0, groups.size())
                .filter(index -> groups.get(index).teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no group of the league has the team " + teamName));
    }

    private LeadersGroupView describeGroup(String title, LeagueGroup group, Season season, String userTeamName) {
        TallyLedger ledger = season.tallies();
        int closedRounds = season.closedRoundCount();
        List<LeaderLineView> scorerLines = describeScorerLines(ledger, group, userTeamName);
        List<LeaderLineView> goalkeeperLines = describeGoalkeeperLines(ledger, group, closedRounds, userTeamName);
        String scorersTitle = messages.text(LeagueText.LEADERS_SCORERS_TITLE);
        String scorersEmptyText = describeEmptyText(scorerLines, LeagueText.LEADERS_SCORERS_EMPTY);
        String goalkeepersTitle = messages.text(LeagueText.LEADERS_GOALKEEPERS_TITLE);
        String goalkeepersEmptyText = describeEmptyText(goalkeeperLines, LeagueText.LEADERS_GOALKEEPERS_EMPTY);
        return new LeadersGroupView(title, scorersTitle, scorerLines, scorersEmptyText, goalkeepersTitle,
                goalkeeperLines, goalkeepersEmptyText);
    }

    private List<LeaderLineView> describeScorerLines(TallyLedger ledger, LeagueGroup group, String userTeamName) {
        List<ScorerRow> rows = scorersRanker.rank(ledger, group);
        return rows.stream()
                .limit(profile.shownRows())
                .map(row -> describeScorerLine(row, userTeamName))
                .toList();
    }

    private List<LeaderLineView> describeGoalkeeperLines(TallyLedger ledger, LeagueGroup group, int closedRounds,
            String userTeamName) {
        List<GoalkeeperRow> rows = goalkeepersRanker.rank(ledger, group, closedRounds);
        return rows.stream()
                .limit(profile.shownRows())
                .map(row -> describeGoalkeeperLine(row, userTeamName))
                .toList();
    }

    private LeaderLineView describeScorerLine(ScorerRow row, String userTeamName) {
        String figureText = messages.text(LeagueText.LEADERS_SCORER_FIGURE, row.goals(), row.matches());
        return describeLine(row.position(), row.player(), figureText, userTeamName);
    }

    private LeaderLineView describeGoalkeeperLine(GoalkeeperRow row, String userTeamName) {
        String concededPer90 = hundredthsFormatter.format(row.concededPer90Hundredths());
        String figureText = messages.text(LeagueText.LEADERS_GOALKEEPER_FIGURE, concededPer90);
        return describeLine(row.position(), row.player(), figureText, userTeamName);
    }

    private LeaderLineView describeLine(int position, PlayerKey player, String figureText, String userTeamName) {
        String positionText = messages.text(LeagueText.LEADERS_POSITION, position);
        boolean ofUserTeam = player.teamName().equals(userTeamName);
        return new LeaderLineView(positionText, player.playerName(), player.teamName(), figureText, ofUserTeam);
    }

    private String describeEmptyText(List<LeaderLineView> lines, LeagueText emptyText) {
        if (lines.isEmpty()) {
            return messages.text(emptyText);
        }
        return NO_TEXT;
    }
}
