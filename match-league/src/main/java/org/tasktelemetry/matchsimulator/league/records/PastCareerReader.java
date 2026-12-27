package org.tasktelemetry.matchsimulator.league.records;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;
import org.tasktelemetry.matchsimulator.league.transition.MovementKind;

public class PastCareerReader {

    private static final int NO_SEASON = 0;

    private final MatchRecordExtractor matchExtractor;
    private final CareerProgressUpdater progressUpdater;
    private final ProgressRecordExtractor progressExtractor;
    private final SeasonEndRecordExtractor seasonEndExtractor;
    private final ClubRecordExtractor clubExtractor;

    public PastCareerReader(MatchRecordExtractor matchExtractor, CareerProgressUpdater progressUpdater,
            ProgressRecordExtractor progressExtractor, SeasonEndRecordExtractor seasonEndExtractor,
            ClubRecordExtractor clubExtractor) {
        this.matchExtractor = Objects.requireNonNull(matchExtractor, "match extractor must not be null");
        this.progressUpdater = Objects.requireNonNull(progressUpdater, "progress updater must not be null");
        this.progressExtractor = Objects.requireNonNull(progressExtractor, "progress extractor must not be null");
        this.seasonEndExtractor = Objects.requireNonNull(seasonEndExtractor,
                "season end extractor must not be null");
        this.clubExtractor = Objects.requireNonNull(clubExtractor, "club extractor must not be null");
    }

    public CareerProgress stateOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        Replay replay = replayOf(season, season.careerProgress());
        return clubExtractor.careerAfterClubActivity(replay.progress(), season);
    }

    public List<RecordCandidate> candidatesOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        CareerProgress atTheStartOfTheSeason = progressAtTheStartOf(season);
        Replay replay = replayOf(season, atTheStartOfTheSeason);
        List<RecordCandidate> fromState = progressExtractor.candidatesOf(season);
        List<RecordCandidate> fromClub = clubExtractor.candidatesOf(season);
        List<RecordCandidate> fromSeasonEnd = seasonEndExtractor.candidatesOf(season);
        return Stream.of(fromState, fromClub, fromSeasonEnd, replay.candidates())
                .flatMap(List::stream)
                .toList();
    }

    private CareerProgress progressAtTheStartOf(Season season) {
        CareerProgress live = season.careerProgress();
        String userTeam = SeasonEndRecordExtractor.userTeamOf(season);
        int matchesOfTheSeason = pastMatchesOf(season, userTeam).size();
        int matchesOfEarlierSeasons = Math.max(0, live.matchesPlayed() - matchesOfTheSeason);
        CareerProgress blank = CareerProgress.none().withCareerIdIfUnassigned(live.careerId());
        return blank.withMatchesPlayed(matchesOfEarlierSeasons);
    }

    private Replay replayOf(Season season, CareerProgress start) {
        Replay matches = replayOfMatches(season, start);
        Replay seasons = replayOfClosedSeasons(season, matches.progress());
        List<RecordCandidate> candidates = Stream.of(matches.candidates(), seasons.candidates())
                .flatMap(List::stream)
                .toList();
        return new Replay(seasons.progress(), candidates);
    }

    private Replay replayOfMatches(Season season, CareerProgress start) {
        String userTeam = SeasonEndRecordExtractor.userTeamOf(season);
        List<RecordCandidate> candidates = new ArrayList<>();
        CareerProgress progress = start;
        RecordHolder streakHolder = RecordHolder.of(userTeam, season.seasonNumber());
        for (PastMatch match : pastMatchesOf(season, userTeam)) {
            progress = progressUpdater.withResult(progress, match.result());
            RecordHolder holder = holderOf(match, userTeam, season.seasonNumber());
            List<RecordCandidate> fromResult = matchExtractor.resultCandidates(match.result(), holder);
            List<RecordCandidate> fromStreaks = progressExtractor.streakCandidatesOf(progress, streakHolder);
            candidates.addAll(fromResult);
            candidates.addAll(fromStreaks);
        }
        return new Replay(progress, candidates);
    }

    private List<PastMatch> pastMatchesOf(Season season, String userTeam) {
        int closedRounds = season.closedRoundCount();
        return IntStream.rangeClosed(1, closedRounds)
                .boxed()
                .flatMap(round -> matchesUpToTheNextRound(season, userTeam, round))
                .toList();
    }

    private Stream<PastMatch> matchesUpToTheNextRound(Season season, String userTeam, int round) {
        Stream<PastMatch> leagueMatches = leagueMatchesOf(season, userTeam, round);
        Stream<PastMatch> cupMatches = cupMatchesAfter(season, userTeam, round);
        return Stream.concat(leagueMatches, cupMatches);
    }

    private Stream<PastMatch> leagueMatchesOf(Season season, String userTeam, int round) {
        List<MatchResult> results = season.closedResults().get(round - 1);
        return results.stream()
                .filter(result -> result.home().equals(userTeam) || result.away().equals(userTeam))
                .map(result -> leagueMatchOf(result, userTeam));
    }

    private Stream<PastMatch> cupMatchesAfter(Season season, String userTeam, int round) {
        Cup cup = season.cup();
        return cup.closedTurns().stream()
                .filter(turn -> cup.schedule().afterRoundOfTurn(turn.turn()) == round)
                .flatMap(turn -> turn.ties().stream())
                .filter(tie -> tie.home().equals(userTeam) || tie.away().equals(userTeam))
                .map(tie -> cupMatchOf(tie, userTeam));
    }

    private PastMatch leagueMatchOf(MatchResult result, String userTeam) {
        boolean atHome = result.home().equals(userTeam);
        String opponent = atHome ? result.away() : result.home();
        int goalsFor = atHome ? result.homeGoals() : result.awayGoals();
        int goalsAgainst = atHome ? result.awayGoals() : result.homeGoals();
        Optional<Boolean> noShootout = Optional.empty();
        PlayedResult played = new PlayedResult(goalsFor, goalsAgainst, atHome, MatchCompetition.LEAGUE, noShootout);
        return new PastMatch(played, opponent);
    }

    private PastMatch cupMatchOf(CupTie tie, String userTeam) {
        boolean atHome = tie.home().equals(userTeam);
        String opponent = atHome ? tie.away() : tie.home();
        int goalsFor = atHome ? tie.homeGoals() : tie.awayGoals();
        int goalsAgainst = atHome ? tie.awayGoals() : tie.homeGoals();
        Optional<Boolean> shootoutWon = shootoutWonBy(tie, userTeam);
        PlayedResult played = new PlayedResult(goalsFor, goalsAgainst, atHome, MatchCompetition.CUP, shootoutWon);
        return new PastMatch(played, opponent);
    }

    private Optional<Boolean> shootoutWonBy(CupTie tie, String teamName) {
        if (tie.decision() != CupDecision.PENALTIES) {
            return Optional.empty();
        }
        boolean won = tie.winner().equals(teamName);
        return Optional.of(won);
    }

    private RecordHolder holderOf(PastMatch match, String userTeam, int seasonNumber) {
        PlayedResult result = match.result();
        MatchReference reference = new MatchReference(match.opponent(), result.goalsFor(), result.goalsAgainst(),
                result.competition(), result.atHome());
        return RecordHolder.ofMatch(userTeam, seasonNumber, reference);
    }

    private Replay replayOfClosedSeasons(Season season, CareerProgress start) {
        String userTeam = SeasonEndRecordExtractor.userTeamOf(season);
        List<RecordCandidate> candidates = new ArrayList<>();
        CareerProgress progress = start;
        int previousNumber = NO_SEASON;
        for (SeasonEndRecordExtractor.ClosedSeason closed : closedSeasonsOf(season)) {
            CareerProgress unbroken = afterGap(progress, previousNumber, closed.seasonNumber());
            progress = seasonEndExtractor.careerAfter(unbroken, closed);
            List<RecordCandidate> fromPosition = seasonEndExtractor.positionCandidates(closed, userTeam,
                    progress.careerId());
            List<RecordCandidate> fromClub = clubExtractor.seasonEndCandidates(progress, closed, userTeam);
            candidates.addAll(fromPosition);
            candidates.addAll(fromClub);
            previousNumber = closed.seasonNumber();
        }
        int followingNumber = season.isOver() ? season.seasonNumber() + 1 : season.seasonNumber();
        CareerProgress carried = afterGap(progress, previousNumber, followingNumber);
        return new Replay(carried, candidates);
    }

    private CareerProgress afterGap(CareerProgress progress, int previousNumber, int nextNumber) {
        if (nextNumber == previousNumber + 1) {
            return progress;
        }
        CareerProgress.ConsecutiveSeasons interrupted = CareerProgress.ConsecutiveSeasons.none();
        return progress.withConsecutiveSeasons(interrupted);
    }

    private List<SeasonEndRecordExtractor.ClosedSeason> closedSeasonsOf(Season season) {
        List<SeasonEndRecordExtractor.ClosedSeason> closedSeasons = new ArrayList<>();
        for (SeasonRecord record : season.history().records()) {
            record.userOutcome()
                    .map(outcome -> closedSeasonOf(season, record.seasonNumber(), outcome))
                    .ifPresent(closedSeasons::add);
        }
        if (season.isOver()) {
            SeasonEndRecordExtractor.ClosedSeason current = seasonEndExtractor.closedSeasonOf(season);
            closedSeasons.add(current);
        }
        return closedSeasons;
    }

    private SeasonEndRecordExtractor.ClosedSeason closedSeasonOf(Season season, int seasonNumber,
            UserSeasonOutcome outcome) {
        LeagueGroup currentGroup = SeasonEndRecordExtractor.userGroupOf(season);
        int teamCount = currentGroup.teams().size();
        int cupTurnCount = season.cup().turnCount();
        MovementKind movement = movementAfter(season, seasonNumber, outcome.division());
        return new SeasonEndRecordExtractor.ClosedSeason(seasonNumber, outcome.division(), outcome.finalPosition(),
                teamCount, outcome.cup(), cupTurnCount, movement);
    }

    private MovementKind movementAfter(Season season, int seasonNumber, String division) {
        Optional<String> nextDivision = divisionIn(season, seasonNumber + 1);
        return nextDivision
                .map(next -> movementBetween(season, division, next))
                .orElse(MovementKind.STAYED);
    }

    private Optional<String> divisionIn(Season season, int seasonNumber) {
        if (seasonNumber == season.seasonNumber()) {
            LeagueGroup currentGroup = SeasonEndRecordExtractor.userGroupOf(season);
            return Optional.of(currentGroup.division());
        }
        return season.history().records().stream()
                .filter(record -> record.seasonNumber() == seasonNumber)
                .flatMap(record -> record.userOutcome().stream())
                .map(UserSeasonOutcome::division)
                .findFirst();
    }

    private MovementKind movementBetween(Season season, String division, String nextDivision) {
        List<String> divisionsFromTheTop = season.league().groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .toList();
        int rank = divisionsFromTheTop.indexOf(division);
        int nextRank = divisionsFromTheTop.indexOf(nextDivision);
        if (nextRank == rank) {
            return MovementKind.STAYED;
        }
        return nextRank < rank ? MovementKind.PROMOTED : MovementKind.RELEGATED;
    }

    private record PastMatch(PlayedResult result, String opponent) {
    }

    private record Replay(CareerProgress progress, List<RecordCandidate> candidates) {
    }
}
