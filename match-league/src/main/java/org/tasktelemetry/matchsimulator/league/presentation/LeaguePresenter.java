package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.message.LeagueMessages;
import org.tasktelemetry.matchsimulator.league.model.Ambition;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class LeaguePresenter {

    private static final String PRESENTATION_RESOURCE = "/league/message/presentation_it.properties";

    private final UserMessages messages;
    private final RoleWording roleWording;
    private final StandingsCalculator standingsCalculator;
    private final StarRater starRater;

    public LeaguePresenter(
            UserMessages leagueMessages,
            RoleWording roleWording,
            StandingsCalculator standings,
            StarRater stars) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.roleWording = Objects.requireNonNull(roleWording, "role wording must not be null");
        this.standingsCalculator = Objects.requireNonNull(standings, "standings calculator must not be null");
        this.starRater = Objects.requireNonNull(stars, "star rater must not be null");
    }

    public static LeaguePresenter italian() {
        UserMessages leagueMessages = italianMessages();
        UserMessages liveMessages = UserMessages.italian();
        RoleWording roleWording = new RoleWording(liveMessages);
        StandingsCalculator standings = new StandingsCalculator();
        StarRater stars = new StarRater();
        return new LeaguePresenter(leagueMessages, roleWording, standings, stars);
    }

    static UserMessages italianMessages() {
        return LeagueMessages.italian(PRESENTATION_RESOURCE);
    }

    public TeamChoiceView teamChoice(League league) {
        Objects.requireNonNull(league, "league must not be null");
        List<TeamChoiceGroupView> groups = league.groups().stream()
                .map(group -> describeChoiceGroup(league, group))
                .toList();
        return new TeamChoiceView(groups);
    }

    public LeagueHomeView home(Season season) {
        String userTeamName = userTeamNameOf(season);
        String roundHeading = describeRound(season);
        String nextMatchLine = describeNextMatch(season, userTeamName);
        return new LeagueHomeView(userTeamName, roundHeading, nextMatchLine, season.isOver());
    }

    public StandingsBoardView standings(Season season) {
        String userTeamName = userTeamNameOf(season);
        League league = season.league();
        List<StandingsView> tables = league.groups().stream()
                .map(group -> describeTable(season, group, userTeamName))
                .toList();
        LeagueGroup userGroup = groupOfTeam(league, userTeamName);
        int userTableIndex = league.groups().indexOf(userGroup);
        return new StandingsBoardView(tables, userTableIndex);
    }

    public SquadView squad(Season season) {
        String userTeamName = userTeamNameOf(season);
        LeagueTeam team = season.league().teamNamed(userTeamName);
        Squad squad = team.squad();
        String coachName = squad.coach().name();
        String coachLine = messages.text(LeagueText.COACH_LINE, coachName);
        String ambitionLabel = describeAmbitionOf(team);
        List<SquadPlayerView> players = squad.players().stream()
                .map(this::describePlayer)
                .toList();
        return new SquadView(squad.name(), coachLine, ambitionLabel, StarRater.MAX_STARS, players);
    }

    private String userTeamNameOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        return season.league().userTeam()
                .orElseThrow(() -> new IllegalArgumentException("the season league has no user team"));
    }

    private TeamChoiceGroupView describeChoiceGroup(League league, LeagueGroup group) {
        String title = describeTitle(league, group);
        List<TeamChoiceLineView> teams = group.teams().stream()
                .map(this::describeChoiceLine)
                .toList();
        return new TeamChoiceGroupView(title, teams);
    }

    private TeamChoiceLineView describeChoiceLine(LeagueTeam team) {
        String tierLabel = describeTierOf(team);
        String ambitionLabel = describeAmbitionOf(team);
        return new TeamChoiceLineView(team.name(), tierLabel, ambitionLabel);
    }

    private String describeTierOf(LeagueTeam team) {
        TeamTier tier = team.tier();
        return messages.text(tier);
    }

    private String describeAmbitionOf(LeagueTeam team) {
        TeamTier tier = team.tier();
        Ambition ambition = tier.ambition();
        return messages.text(ambition);
    }

    private String describeTitle(League league, LeagueGroup group) {
        String division = group.division();
        long groupsInDivision = league.groups().stream()
                .filter(other -> other.division().equals(division))
                .count();
        boolean divisionHasOneGroup = groupsInDivision == 1;
        if (divisionHasOneGroup) {
            return messages.text(LeagueText.DIVISION_TITLE, division);
        }
        return messages.text(LeagueText.GROUP_TITLE, division, group.index());
    }

    private String describeRound(Season season) {
        if (season.isOver()) {
            return messages.text(LeagueText.SEASON_OVER_HEADING);
        }
        int nextRound = season.nextRound();
        return messages.text(LeagueText.ROUND_HEADING, nextRound);
    }

    private String describeNextMatch(Season season, String userTeamName) {
        if (season.isOver()) {
            return describeFinalPosition(season, userTeamName);
        }
        return describeUpcomingMatch(season, userTeamName);
    }

    private String describeUpcomingMatch(Season season, String userTeamName) {
        Fixture fixture = userFixtureOf(season);
        boolean userPlaysAtHome = fixture.home().equals(userTeamName);
        if (userPlaysAtHome) {
            return messages.text(LeagueText.NEXT_MATCH_HOME, fixture.away());
        }
        return messages.text(LeagueText.NEXT_MATCH_AWAY, fixture.home());
    }

    private String describeFinalPosition(Season season, String userTeamName) {
        League league = season.league();
        LeagueGroup group = groupOfTeam(league, userTeamName);
        Standings standings = standingsCalculator.calculate(season, group);
        StandingsRow userRow = rowOfTeam(standings, userTeamName);
        String title = describeTitle(league, group);
        return messages.text(LeagueText.FINAL_POSITION, userRow.position(), title);
    }

    private StandingsView describeTable(Season season, LeagueGroup group, String userTeamName) {
        String title = describeTitle(season.league(), group);
        Standings standings = standingsCalculator.calculate(season, group);
        List<StandingsLineView> lines = standings.rows().stream()
                .map(row -> describeLine(row, userTeamName))
                .toList();
        return new StandingsView(title, lines);
    }

    private StandingsLineView describeLine(StandingsRow row, String userTeamName) {
        boolean isUserTeam = row.teamName().equals(userTeamName);
        return new StandingsLineView(row.position(), row.teamName(), row.played(), row.wins(), row.draws(),
                row.losses(), row.goalsFor(), row.goalsAgainst(), row.points(), isUserTeam);
    }

    private SquadPlayerView describePlayer(Player player) {
        String roleLabel = roleWording.describe(player.role());
        int stars = starRater.starsOf(player);
        return new SquadPlayerView(player.name(), roleLabel, stars);
    }

    private Fixture userFixtureOf(Season season) {
        return season.userFixtureOfNextRound()
                .orElseThrow(() -> new IllegalStateException("the user team has no fixture in the next round"));
    }

    private LeagueGroup groupOfTeam(League league, String teamName) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no group of the league has the team " + teamName));
    }

    private StandingsRow rowOfTeam(Standings standings, String teamName) {
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the standings have no row for " + teamName));
    }
}
