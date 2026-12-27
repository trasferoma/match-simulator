package org.tasktelemetry.matchsimulator.league.records;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

public class ProgressRecordExtractor {

    private final StandingsCalculator standingsCalculator;
    private final RecordProfile profile;

    public ProgressRecordExtractor(StandingsCalculator standingsCalculator, RecordProfile profile) {
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
        this.profile = Objects.requireNonNull(profile, "record profile must not be null");
    }

    public static ProgressRecordExtractor standard() {
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        RecordProfile profile = RecordProfile.defaults();
        return new ProgressRecordExtractor(standingsCalculator, profile);
    }

    public List<RecordCandidate> candidatesOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        String userTeam = SeasonEndRecordExtractor.userTeamOf(season);
        RecordHolder holder = RecordHolder.of(userTeam, season.seasonNumber());
        CareerProgress progress = season.careerProgress();
        List<RecordCandidate> candidates = new ArrayList<>();
        candidates.addAll(streakCandidatesOf(progress, holder));
        candidates.addAll(seasonCandidatesOf(season, userTeam, holder));
        candidates.addAll(totalCandidatesOf(progress, holder));
        return List.copyOf(candidates);
    }

    public List<RecordCandidate> streakCandidatesOf(CareerProgress progress, RecordHolder holder) {
        Objects.requireNonNull(progress, "career progress must not be null");
        Objects.requireNonNull(holder, "record holder must not be null");
        return progress.streaks().entrySet().stream()
                .filter(streak -> profile.admits(streak.getKey().recordKind(), streak.getValue().length()))
                .map(streak -> streakCandidateOf(progress.careerId(), streak.getKey(), streak.getValue(), holder))
                .toList();
    }

    private RecordCandidate streakCandidateOf(long careerId, StreakKind kind, Streak streak, RecordHolder holder) {
        RecordKey key = RecordKey.of(kind.recordKind());
        String runId = careerId + ":streak:" + kind.name() + ":" + streak.firstMatch();
        RecordMark mark = new RecordMark(streak.length(), holder, runId);
        return new RecordCandidate(key, mark);
    }

    private List<RecordCandidate> seasonCandidatesOf(Season season, String userTeam, RecordHolder holder) {
        LeagueGroup group = SeasonEndRecordExtractor.userGroupOf(season);
        Standings standings = standingsCalculator.calculate(season, group);
        StandingsRow row = SeasonEndRecordExtractor.rowOf(standings, userTeam);
        CareerProgress progress = season.careerProgress();
        Map<RecordKind, Integer> values = seasonValuesOf(row, progress);
        String runId = SeasonEndRecordExtractor.seasonRunId(progress.careerId(), season.seasonNumber());
        return values.entrySet().stream()
                .filter(value -> profile.admits(value.getKey(), value.getValue()))
                .map(value -> seasonCandidateOf(value.getKey(), group.division(), value.getValue(), holder, runId))
                .toList();
    }

    private RecordCandidate seasonCandidateOf(RecordKind kind, String division, int value, RecordHolder holder,
            String runId) {
        RecordKey key = new RecordKey(kind, division);
        RecordMark mark = new RecordMark(value, holder, runId);
        return new RecordCandidate(key, mark);
    }

    private Map<RecordKind, Integer> seasonValuesOf(StandingsRow row, CareerProgress progress) {
        SeasonCounters counters = progress.seasonCounters();
        Map<RecordKind, Integer> values = new EnumMap<>(RecordKind.class);
        values.put(RecordKind.SEASON_MOST_POINTS, row.points());
        values.put(RecordKind.SEASON_MOST_WINS, row.wins());
        values.put(RecordKind.SEASON_MOST_DRAWS, row.draws());
        values.put(RecordKind.SEASON_MOST_DEFEATS, row.losses());
        values.put(RecordKind.SEASON_MOST_GOALS_SCORED, row.goalsFor());
        values.put(RecordKind.SEASON_MOST_GOALS_CONCEDED, row.goalsAgainst());
        values.put(RecordKind.SEASON_MOST_CLEAN_SHEETS, counters.cleanSheets());
        values.put(RecordKind.SEASON_MOST_SCORELESS_MATCHES, counters.failedToScore());
        if (progress.contourTrackedFromStart()) {
            values.put(RecordKind.SEASON_MOST_YELLOW_CARDS, counters.yellowCards());
            values.put(RecordKind.SEASON_MOST_RED_CARDS, counters.redCards());
            values.put(RecordKind.SEASON_MOST_INJURIES, counters.injuries());
        }
        return values;
    }

    private List<RecordCandidate> totalCandidatesOf(CareerProgress progress, RecordHolder holder) {
        return progress.totals().values().entrySet().stream()
                .filter(total -> total.getValue() != 0)
                .map(total -> totalCandidateOf(progress.careerId(), total.getKey(), total.getValue(), holder))
                .toList();
    }

    private RecordCandidate totalCandidateOf(long careerId, RecordKey key, int value, RecordHolder holder) {
        String runId = careerId + ":total:" + key.kind().name() + ":" + key.division();
        RecordMark mark = new RecordMark(value, holder, runId);
        return new RecordCandidate(key, mark);
    }
}
