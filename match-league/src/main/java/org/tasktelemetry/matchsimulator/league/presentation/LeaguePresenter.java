package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.RoleSkills;
import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.Skill;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.league.cup.UserCupMatch;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.message.LeagueMessages;
import org.tasktelemetry.matchsimulator.league.model.Ambition;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.simulation.InstantCupTurn;
import org.tasktelemetry.matchsimulator.league.simulation.InstantRound;
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.league.transition.SeasonReview;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.MatchIncident;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.ScoredGoal;

public final class LeaguePresenter {

    private static final String PRESENTATION_RESOURCE = "/league/message/presentation_it.properties";
    private static final String NO_TEXT = "";
    private static final int TENTHS_PER_POINT = 10;
    private static final TraitLevelProfile DEFAULT_TRAIT_LEVELS = TraitLevelProfile.defaults();

    private final UserMessages messages;
    private final RoleWording roleWording;
    private final StandingsCalculator standingsCalculator;
    private final StarRater starRater;
    private final RoleSkills roleSkills;
    private final LineupPresenter lineupPresenter;
    private final SeasonProgressPresenter seasonProgress;
    private final TraitWording traitWording;
    private final SeasonEvolutionPresenter evolutionPresenter;

    public LeaguePresenter(
            UserMessages leagueMessages,
            RoleWording roleWording,
            StandingsCalculator standings,
            StarRater stars,
            RoleSkills skills,
            LineupPresenter lineup,
            SeasonProgressPresenter progress) {
        this(leagueMessages, roleWording, standings, stars, skills, lineup, progress, DEFAULT_TRAIT_LEVELS);
    }

    public LeaguePresenter(
            UserMessages leagueMessages,
            RoleWording roleWording,
            StandingsCalculator standings,
            StarRater stars,
            RoleSkills skills,
            LineupPresenter lineup,
            SeasonProgressPresenter progress,
            TraitLevelProfile traitLevels) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.roleWording = Objects.requireNonNull(roleWording, "role wording must not be null");
        this.standingsCalculator = Objects.requireNonNull(standings, "standings calculator must not be null");
        this.starRater = Objects.requireNonNull(stars, "star rater must not be null");
        this.roleSkills = Objects.requireNonNull(skills, "role skills must not be null");
        this.lineupPresenter = Objects.requireNonNull(lineup, "lineup presenter must not be null");
        this.seasonProgress = Objects.requireNonNull(progress, "season progress presenter must not be null");
        Objects.requireNonNull(traitLevels, "trait levels must not be null");
        this.traitWording = new TraitWording(leagueMessages, traitLevels);
        this.evolutionPresenter = new SeasonEvolutionPresenter(leagueMessages, roleWording, stars, traitLevels);
    }

    public static LeaguePresenter italian() {
        UserMessages leagueMessages = italianMessages();
        UserMessages liveMessages = UserMessages.italian();
        RoleWording roleWording = new RoleWording(liveMessages);
        StandingsCalculator standings = new StandingsCalculator();
        RoleSkills skills = new RoleSkills();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale leagueScale = StarScaleDeriver.standard().derive(leagueProfile);
        StarRater stars = new StarRater(skills, leagueScale);
        LineupPresenter lineup = LineupPresenter.standard(leagueMessages, liveMessages, roleWording, stars,
                leagueScale);
        SeasonProgressPresenter progress = SeasonProgressPresenter.standard(leagueMessages);
        TraitLevelProfile traitLevels = TraitLevelProfile.defaults();
        return new LeaguePresenter(leagueMessages, roleWording, standings, stars, skills, lineup, progress,
                traitLevels);
    }

    public StarRater starRater() {
        return starRater;
    }

    public LineupPresenter lineupPresenter() {
        return lineupPresenter;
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
        Optional<UserCupMatch> cupMatch = seasonProgress.waitingCupMatchOf(season);
        String roundHeading = cupMatch
                .map(seasonProgress::cupRoundHeadingOf)
                .orElseGet(() -> describeRound(season));
        String nextMatchLine = cupMatch
                .map(match -> seasonProgress.cupMatchLineOf(match, userTeamName))
                .orElseGet(() -> describeNextMatch(season, userTeamName));
        String lineupLine = lineupPresenter.lineupLine(season);
        boolean lineupReady = lineupPresenter.isLineupReady(season);
        String cupLine = seasonProgress.cupStatusLineOf(season, userTeamName);
        return new LeagueHomeView(userTeamName, roundHeading, nextMatchLine, season.isOver(), lineupLine,
                lineupReady, cupLine);
    }

    public SeasonReviewView seasonReview(Season finished) {
        SeasonReview review = seasonProgress.reviewOf(finished);
        String title = messages.text(LeagueText.SEASON_OVER_HEADING);
        String positionLine = describeFinalPosition(finished, review.userTeamName());
        String movementLine = seasonProgress.userMovementLineOf(review);
        String cupLine = seasonProgress.cupResultLineOf(review);
        List<String> movementLines = seasonProgress.movementLinesOf(review);
        return new SeasonReviewView(title, positionLine, movementLine, cupLine, movementLines);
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
        List<SquadGroupView> groups = lineupPresenter.squadGroups(season);
        return describeSquad(team, groups);
    }

    public SquadView squadOf(League league, String teamName) {
        LeagueTeam team = teamOf(league, teamName);
        List<SquadGroupView> groups = lineupPresenter.squadGroups(team.squad());
        return describeSquad(team, groups);
    }

    public PlayerDetailView playerDetail(Season season, int playerIndex) {
        String userTeamName = userTeamNameOf(season);
        LeagueTeam team = season.league().teamNamed(userTeamName);
        Player player = playerAt(team, playerIndex);
        String absenceLine = lineupPresenter.absenceLine(season, userTeamName, player);
        String ratingLine = describeSeasonRating(season, userTeamName, player);
        return describePlayer(player, absenceLine, ratingLine);
    }

    public PlayerDetailView playerDetailOf(League league, String teamName, int playerIndex) {
        LeagueTeam team = teamOf(league, teamName);
        Player player = playerAt(team, playerIndex);
        return describePlayer(player, NO_TEXT, NO_TEXT);
    }

    public SeasonEvolutionView seasonEvolution(RosterEvolution evolution) {
        return evolutionPresenter.viewOf(evolution);
    }

    public InstantResultView instantRoundResult(UserMatch match, InstantRound round) {
        Objects.requireNonNull(match, "user match must not be null");
        Objects.requireNonNull(round, "instant round must not be null");
        MatchSummary summary = round.userSummary();
        String title = messages.text(LeagueText.ROUND_HEADING, match.round());
        String scoreText = describeOfficialScore(summary);
        String fieldScoreLine = describeFieldScoreLine(summary);
        InstantOutcome outcome = new InstantOutcome(title, scoreText, fieldScoreLine, NO_TEXT, NO_TEXT);
        return describeInstantResult(match, summary, outcome);
    }

    public InstantResultView instantCupResult(UserMatch match, InstantCupTurn turn) {
        Objects.requireNonNull(match, "user match must not be null");
        Objects.requireNonNull(turn, "instant cup turn must not be null");
        MatchSummary summary = turn.userSummary();
        CupTie tie = turn.userTie();
        String title = messages.text(LeagueText.INSTANT_CUP_TITLE);
        String scoreText = describeOfficialScore(summary);
        String fieldScoreLine = describeFieldScoreLine(summary);
        String shootoutLine = describeShootoutLine(tie);
        String qualificationLine = messages.text(LeagueText.INSTANT_QUALIFICATION_LINE, tie.winner());
        InstantOutcome outcome = new InstantOutcome(title, scoreText, fieldScoreLine, shootoutLine,
                qualificationLine);
        return describeInstantResult(match, summary, outcome);
    }

    private InstantResultView describeInstantResult(UserMatch match, MatchSummary summary, InstantOutcome outcome) {
        String homeName = match.home().name();
        String awayName = match.away().name();
        String goalsTitle = messages.text(LeagueText.INSTANT_GOALS_TITLE);
        List<String> goals = describeInstantGoals(match, summary);
        String incidentsTitle = messages.text(LeagueText.INSTANT_INCIDENTS_TITLE);
        List<String> incidents = describeUserIncidents(match, summary);
        return new InstantResultView(outcome.title(), homeName, awayName, outcome.scoreText(),
                outcome.fieldScoreLine(), outcome.shootoutLine(), outcome.qualificationLine(), goalsTitle, goals,
                incidentsTitle, incidents);
    }

    private String describeOfficialScore(MatchSummary summary) {
        Score score = summary.officialScore();
        return messages.text(LeagueText.INSTANT_SCORE_LINE, score.home(), score.away());
    }

    private String describeFieldScoreLine(MatchSummary summary) {
        if (!summary.isSuspended()) {
            return NO_TEXT;
        }
        Score score = summary.fieldScore();
        return messages.text(LeagueText.INSTANT_FIELD_SCORE_LINE, score.home(), score.away());
    }

    private String describeShootoutLine(CupTie tie) {
        if (tie.decision() != CupDecision.PENALTIES) {
            return NO_TEXT;
        }
        return messages.text(LeagueText.INSTANT_SHOOTOUT_LINE, tie.homeShootoutGoals(), tie.awayShootoutGoals());
    }

    private List<String> describeInstantGoals(UserMatch match, MatchSummary summary) {
        return summary.goals().stream()
                .map(goal -> describeInstantGoal(match, goal))
                .toList();
    }

    private String describeInstantGoal(UserMatch match, ScoredGoal goal) {
        String minute = goal.time().display();
        String scorer = goal.scorer().name();
        String teamName = teamNameOf(match, goal.side());
        LeagueText line = goal.penalty() ? LeagueText.INSTANT_PENALTY_GOAL_LINE : LeagueText.INSTANT_GOAL_LINE;
        return messages.text(line, minute, scorer, teamName);
    }

    private String teamNameOf(UserMatch match, MatchSide side) {
        return switch (side) {
            case HOME -> match.home().name();
            case AWAY -> match.away().name();
        };
    }

    private List<String> describeUserIncidents(UserMatch match, MatchSummary summary) {
        MatchSide userSide = match.userSide();
        return summary.incidents().stream()
                .filter(incident -> incident.side() == userSide)
                .map(this::describeIncident)
                .toList();
    }

    private String describeIncident(MatchIncident incident) {
        String playerName = incident.player().name();
        LeagueText line = switch (incident) {
            case MatchIncident.Injured injured -> injuryLineOf(injured.severity());
            case MatchIncident.SentOff sentOff -> LeagueText.INSTANT_SENT_OFF_LINE;
        };
        return messages.text(line, playerName);
    }

    private LeagueText injuryLineOf(InjurySeverity severity) {
        return switch (severity) {
            case LIGHT -> LeagueText.INSTANT_LIGHT_INJURY_LINE;
            case MEDIUM -> LeagueText.INSTANT_MEDIUM_INJURY_LINE;
            case SERIOUS -> LeagueText.INSTANT_SERIOUS_INJURY_LINE;
        };
    }

    private SquadView describeSquad(LeagueTeam team, List<SquadGroupView> groups) {
        Squad squad = team.squad();
        String coachName = squad.coach().name();
        String coachLine = messages.text(LeagueText.COACH_LINE, coachName);
        String ambitionLabel = describeAmbitionOf(team);
        return new SquadView(squad.name(), coachLine, ambitionLabel, StarRater.MAX_STARS, groups);
    }

    private String describeSeasonRating(Season season, String teamName, Player player) {
        PlayerKey key = new PlayerKey(teamName, player.name());
        Optional<SeasonPerformance> performance = season.ratings().performanceOf(key);
        return performance
                .map(this::describePerformance)
                .orElseGet(() -> messages.text(LeagueText.NO_RATING_LINE));
    }

    private String describePerformance(SeasonPerformance performance) {
        int averageTenths = performance.averageTenths();
        int wholePoints = averageTenths / TENTHS_PER_POINT;
        int tenths = averageTenths % TENTHS_PER_POINT;
        int matches = performance.matches();
        LeagueText line = matches == 1 ? LeagueText.RATING_LINE_ONE_MATCH : LeagueText.RATING_LINE_MANY_MATCHES;
        return messages.text(line, wholePoints, tenths, matches);
    }

    private PlayerDetailView describePlayer(Player player, String statusLine, String ratingLine) {
        String roleLabel = roleWording.describe(player.role());
        String ageLine = messages.text(LeagueText.AGE_LINE, player.age());
        int stars = starRater.starsOf(player);
        String keySkillsTitle = messages.text(LeagueText.KEY_SKILLS_TITLE);
        List<PlayerSkillView> keySkills = describeKeySkills(player);
        String otherSkillsTitle = messages.text(LeagueText.OTHER_SKILLS_TITLE);
        List<PlayerSkillView> otherSkills = describeOtherSkills(player);
        String growthLine = traitWording.growthLineOf(player);
        String resilienceLine = traitWording.resilienceLineOf(player);
        return new PlayerDetailView(player.name(), roleLabel, ageLine, stars, StarRater.MAX_STARS,
                keySkillsTitle, keySkills, otherSkillsTitle, otherSkills, statusLine, ratingLine, growthLine,
                resilienceLine);
    }

    private LeagueTeam teamOf(League league, String teamName) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        return league.teamNamed(teamName);
    }

    private Player playerAt(LeagueTeam team, int playerIndex) {
        List<Player> players = team.squad().players();
        boolean indexInRoster = playerIndex >= 0 && playerIndex < players.size();
        if (!indexInRoster) {
            String message = "player index must be between 0 and " + (players.size() - 1) + ", was "
                    + playerIndex;
            throw new IllegalArgumentException(message);
        }
        return players.get(playerIndex);
    }

    private List<PlayerSkillView> describeKeySkills(Player player) {
        List<Skill> keySkills = roleSkills.keySkillsOf(player.role());
        return keySkills.stream()
                .map(skill -> describeSkill(skill, player))
                .toList();
    }

    private List<PlayerSkillView> describeOtherSkills(Player player) {
        return Arrays.stream(Skill.values())
                .filter(skill -> !roleSkills.isKeySkill(player.role(), skill))
                .map(skill -> describeSkill(skill, player))
                .toList();
    }

    private PlayerSkillView describeSkill(Skill skill, Player player) {
        String label = messages.text(skill);
        int value = skill.valueIn(player.attributes());
        return new PlayerSkillView(label, value, PlayerAttributes.MAX_VALUE);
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

    private record InstantOutcome(
            String title, String scoreText, String fieldScoreLine, String shootoutLine, String qualificationLine) {
    }
}
