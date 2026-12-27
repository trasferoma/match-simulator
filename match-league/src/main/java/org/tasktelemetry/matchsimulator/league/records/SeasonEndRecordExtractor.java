package org.tasktelemetry.matchsimulator.league.records;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;
import org.tasktelemetry.matchsimulator.league.transition.MovementKind;
import org.tasktelemetry.matchsimulator.league.transition.SeasonReview;
import org.tasktelemetry.matchsimulator.league.transition.SeasonReviewer;

public class SeasonEndRecordExtractor {

    private final SeasonReviewer seasonReviewer;
    private final StandingsCalculator standingsCalculator;
    private final RecordProfile profile;

    public SeasonEndRecordExtractor(SeasonReviewer seasonReviewer, StandingsCalculator standingsCalculator,
            RecordProfile profile) {
        this.seasonReviewer = Objects.requireNonNull(seasonReviewer, "season reviewer must not be null");
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
        this.profile = Objects.requireNonNull(profile, "record profile must not be null");
    }

    public static SeasonEndRecordExtractor standard() {
        SeasonReviewer seasonReviewer = SeasonReviewer.standard();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        RecordProfile profile = RecordProfile.defaults();
        return new SeasonEndRecordExtractor(seasonReviewer, standingsCalculator, profile);
    }

    static String userTeamOf(Season season) {
        return season.league().userTeam()
                .orElseThrow(() -> new IllegalArgumentException("records need a user team"));
    }

    static LeagueGroup userGroupOf(Season season) {
        String userTeam = userTeamOf(season);
        return season.league().groups().stream()
                .filter(group -> group.teamNames().contains(userTeam))
                .findFirst()
                .orElseThrow();
    }

    static String seasonRunId(long careerId, int seasonNumber) {
        return careerId + ":season:" + seasonNumber;
    }

    static StandingsRow rowOf(Standings standings, String teamName) {
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(teamName))
                .findFirst()
                .orElseThrow();
    }

    public ClosedSeason closedSeasonOf(Season finished) {
        Objects.requireNonNull(finished, "finished season must not be null");
        SeasonReview review = seasonReviewer.review(finished);
        LeagueGroup group = userGroupOf(finished);
        int teamCount = group.teams().size();
        int cupTurnCount = finished.cup().turnCount();
        return new ClosedSeason(finished.seasonNumber(), review.division(), review.finalPosition(), teamCount,
                review.cup(), cupTurnCount, review.userMovement());
    }

    public CareerProgress careerAfter(CareerProgress progress, ClosedSeason closed) {
        Objects.requireNonNull(progress, "career progress must not be null");
        Objects.requireNonNull(closed, "closed season must not be null");
        CareerProgress.ConsecutiveSeasons previous = progress.consecutiveSeasons();
        CareerProgress.ConsecutiveSeasons consecutive = consecutiveAfter(previous, closed);
        SortedMap<RecordKey, Integer> additions = totalsOf(closed);
        CareerTotals totals = progress.totals().plus(additions);
        CareerProgress withConsecutive = progress.withConsecutiveSeasons(consecutive);
        return withConsecutive.withTotals(totals);
    }

    public List<RecordCandidate> candidatesOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        String userTeam = userTeamOf(season);
        if (!season.isOver()) {
            return List.of();
        }
        ClosedSeason closed = closedSeasonOf(season);
        CareerProgress progress = season.careerProgress();
        List<RecordCandidate> fromStandings = standingsCandidatesOf(season, progress, userTeam);
        List<RecordCandidate> fromPosition = positionCandidates(closed, userTeam, progress.careerId());
        return Stream.of(fromStandings, fromPosition)
                .flatMap(List::stream)
                .toList();
    }

    public List<RecordCandidate> positionCandidates(ClosedSeason closed, String teamName, long careerId) {
        Objects.requireNonNull(closed, "closed season must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        Map<RecordKind, Integer> values = new EnumMap<>(RecordKind.class);
        values.put(RecordKind.SEASON_BEST_POSITION, closed.finalPosition());
        values.put(RecordKind.SEASON_WORST_POSITION, closed.finalPosition());
        RecordHolder holder = RecordHolder.of(teamName, closed.seasonNumber());
        String runId = seasonRunId(careerId, closed.seasonNumber());
        return divisionCandidatesOf(values, closed.division(), holder, runId);
    }

    private List<RecordCandidate> standingsCandidatesOf(Season season, CareerProgress progress, String userTeam) {
        LeagueGroup group = userGroupOf(season);
        Standings standings = standingsCalculator.calculate(season, group);
        StandingsRow row = rowOf(standings, userTeam);
        Map<RecordKind, Integer> values = closedValuesOf(row, progress);
        RecordHolder holder = RecordHolder.of(userTeam, season.seasonNumber());
        String runId = seasonRunId(progress.careerId(), season.seasonNumber());
        return divisionCandidatesOf(values, group.division(), holder, runId);
    }

    private Map<RecordKind, Integer> closedValuesOf(StandingsRow row, CareerProgress progress) {
        SeasonCounters counters = progress.seasonCounters();
        int goalDifference = row.goalDifference();
        Map<RecordKind, Integer> values = new EnumMap<>(RecordKind.class);
        values.put(RecordKind.SEASON_FEWEST_POINTS, row.points());
        values.put(RecordKind.SEASON_FEWEST_WINS, row.wins());
        values.put(RecordKind.SEASON_FEWEST_DRAWS, row.draws());
        values.put(RecordKind.SEASON_FEWEST_DEFEATS, row.losses());
        values.put(RecordKind.SEASON_FEWEST_GOALS_SCORED, row.goalsFor());
        values.put(RecordKind.SEASON_FEWEST_GOALS_CONCEDED, row.goalsAgainst());
        values.put(RecordKind.SEASON_BEST_GOAL_DIFFERENCE, goalDifference);
        values.put(RecordKind.SEASON_WORST_GOAL_DIFFERENCE, goalDifference);
        if (progress.contourTrackedFromStart()) {
            values.put(RecordKind.SEASON_FEWEST_YELLOW_CARDS, counters.yellowCards());
            values.put(RecordKind.SEASON_FEWEST_RED_CARDS, counters.redCards());
            values.put(RecordKind.SEASON_FEWEST_INJURIES, counters.injuries());
        }
        return values;
    }

    private List<RecordCandidate> divisionCandidatesOf(Map<RecordKind, Integer> values, String division,
            RecordHolder holder, String runId) {
        return values.entrySet().stream()
                .filter(value -> profile.admits(value.getKey(), value.getValue()))
                .map(value -> divisionCandidateOf(value.getKey(), division, value.getValue(), holder, runId))
                .toList();
    }

    private RecordCandidate divisionCandidateOf(RecordKind kind, String division, int value, RecordHolder holder,
            String runId) {
        RecordKey key = new RecordKey(kind, division);
        RecordMark mark = new RecordMark(value, holder, runId);
        return new RecordCandidate(key, mark);
    }

    private CareerProgress.ConsecutiveSeasons consecutiveAfter(CareerProgress.ConsecutiveSeasons previous,
            ClosedSeason closed) {
        boolean champion = closed.isChampion();
        boolean cupWinner = closed.isCupWinner();
        boolean promoted = closed.isPromoted();
        boolean relegated = closed.isRelegated();
        int leagueTitles = runAfter(previous.leagueTitles(), champion);
        int cups = runAfter(previous.cups(), cupWinner);
        int promotions = runAfter(previous.promotions(), promoted);
        int relegations = runAfter(previous.relegations(), relegated);
        return new CareerProgress.ConsecutiveSeasons(leagueTitles, cups, promotions, relegations);
    }

    private int runAfter(int previousLength, boolean extended) {
        return extended ? previousLength + 1 : 0;
    }

    private SortedMap<RecordKey, Integer> totalsOf(ClosedSeason closed) {
        boolean champion = closed.isChampion();
        boolean onThePodium = closed.isOnThePodium();
        boolean last = closed.isLast();
        boolean cupWinner = closed.isCupWinner();
        boolean cupFinalPlayed = closed.playedTheCupFinal();
        boolean cupFinalLost = closed.lostTheCupFinal();
        boolean outAtTheFirstTurn = closed.leftTheCupAtTheFirstTurn();
        boolean leagueAndCup = closed.isDouble();
        boolean promoted = closed.isPromoted();
        boolean relegated = closed.isRelegated();
        Map<RecordKind, Boolean> happened = new EnumMap<>(RecordKind.class);
        happened.put(RecordKind.TOTAL_SEASONS_PLAYED, true);
        happened.put(RecordKind.TOTAL_SEASONS_PLAYED_IN_DIVISION, true);
        happened.put(RecordKind.TOTAL_LEAGUE_TITLES, champion);
        happened.put(RecordKind.TOTAL_LEAGUE_TITLES_IN_DIVISION, champion);
        happened.put(RecordKind.TOTAL_PODIUMS, onThePodium);
        happened.put(RecordKind.TOTAL_LAST_PLACES, last);
        happened.put(RecordKind.TOTAL_CUPS_WON, cupWinner);
        happened.put(RecordKind.TOTAL_CUP_FINALS_PLAYED, cupFinalPlayed);
        happened.put(RecordKind.TOTAL_CUP_FINALS_LOST, cupFinalLost);
        happened.put(RecordKind.TOTAL_CUP_FIRST_ROUND_EXITS, outAtTheFirstTurn);
        happened.put(RecordKind.TOTAL_DOUBLES, leagueAndCup);
        happened.put(RecordKind.TOTAL_PROMOTIONS, promoted);
        happened.put(RecordKind.TOTAL_RELEGATIONS, relegated);
        SortedMap<RecordKey, Integer> totals = new TreeMap<>();
        happened.entrySet().stream()
                .filter(Map.Entry::getValue)
                .map(Map.Entry::getKey)
                .forEach(kind -> countOne(totals, kind, closed.division()));
        return totals;
    }

    private void countOne(SortedMap<RecordKey, Integer> totals, RecordKind kind, String division) {
        RecordKey key = kind.separatedByDivision() ? new RecordKey(kind, division) : RecordKey.of(kind);
        totals.put(key, 1);
    }

    public record ClosedSeason(int seasonNumber, String division, int finalPosition, int teamCount, CupSummary cup,
            int cupTurnCount, MovementKind movement) {

        private static final int CHAMPION_POSITION = 1;
        private static final int LAST_PODIUM_POSITION = 3;
        private static final int FIRST_CUP_TURN = 1;

        public ClosedSeason {
            Objects.requireNonNull(division, "closed season division must not be null");
            Objects.requireNonNull(cup, "closed season cup must not be null");
            Objects.requireNonNull(movement, "closed season movement must not be null");
        }

        boolean isChampion() {
            return finalPosition == CHAMPION_POSITION;
        }

        boolean isOnThePodium() {
            return finalPosition <= LAST_PODIUM_POSITION;
        }

        boolean isLast() {
            return finalPosition == teamCount;
        }

        boolean isCupWinner() {
            return cup.kind() == CupResultKind.WINNER;
        }

        boolean lostTheCupFinal() {
            return isEliminatedFromTheCup() && cup.turn() == cupTurnCount;
        }

        boolean playedTheCupFinal() {
            return isCupWinner() || lostTheCupFinal();
        }

        boolean leftTheCupAtTheFirstTurn() {
            return isEliminatedFromTheCup() && cup.turn() == FIRST_CUP_TURN;
        }

        boolean isDouble() {
            return isChampion() && isCupWinner();
        }

        boolean isPromoted() {
            return movement == MovementKind.PROMOTED;
        }

        boolean isRelegated() {
            return movement == MovementKind.RELEGATED;
        }

        OptionalInt passedCupTurns() {
            return switch (cup.kind()) {
                case WINNER -> OptionalInt.of(cupTurnCount);
                case ELIMINATED -> OptionalInt.of(cup.turn() - 1);
                case NOT_IN_CUP -> OptionalInt.empty();
            };
        }

        private boolean isEliminatedFromTheCup() {
            return cup.kind() == CupResultKind.ELIMINATED;
        }
    }
}
