package org.tasktelemetry.matchsimulator.league.records;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;

public class RecordKeeper {

    private final MatchRecordExtractor matchExtractor;
    private final CareerProgressUpdater progressUpdater;
    private final ProgressRecordExtractor progressExtractor;
    private final SeasonEndRecordExtractor seasonEndExtractor;
    private final ClubRecordExtractor clubExtractor;
    private final PastCareerReader pastCareerReader;

    public RecordKeeper(MatchRecordExtractor matchExtractor, CareerProgressUpdater progressUpdater,
            ProgressRecordExtractor progressExtractor, SeasonEndRecordExtractor seasonEndExtractor,
            ClubRecordExtractor clubExtractor, PastCareerReader pastCareerReader) {
        this.matchExtractor = Objects.requireNonNull(matchExtractor, "match extractor must not be null");
        this.progressUpdater = Objects.requireNonNull(progressUpdater, "progress updater must not be null");
        this.progressExtractor = Objects.requireNonNull(progressExtractor, "progress extractor must not be null");
        this.seasonEndExtractor = Objects.requireNonNull(seasonEndExtractor,
                "season end extractor must not be null");
        this.clubExtractor = Objects.requireNonNull(clubExtractor, "club extractor must not be null");
        this.pastCareerReader = Objects.requireNonNull(pastCareerReader, "past career reader must not be null");
    }

    public static RecordKeeper standard() {
        RecordProfile profile = RecordProfile.defaults();
        ComebackCalculator comebackCalculator = new ComebackCalculator();
        MatchRecordExtractor matchExtractor = new MatchRecordExtractor(profile, comebackCalculator);
        CareerProgressUpdater progressUpdater = CareerProgressUpdater.standard();
        ProgressRecordExtractor progressExtractor = ProgressRecordExtractor.standard();
        SeasonEndRecordExtractor seasonEndExtractor = SeasonEndRecordExtractor.standard();
        ClubRecordExtractor clubExtractor = ClubRecordExtractor.standard();
        PastCareerReader pastCareerReader = new PastCareerReader(matchExtractor, progressUpdater, progressExtractor,
                seasonEndExtractor, clubExtractor);
        return new RecordKeeper(matchExtractor, progressUpdater, progressExtractor, seasonEndExtractor,
                clubExtractor, pastCareerReader);
    }

    public RecordBookUpdate afterUserMatch(Season season, UserMatch match, MatchSummary summary, RecordBook book) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(match, "user match must not be null");
        Objects.requireNonNull(summary, "match summary must not be null");
        Objects.requireNonNull(book, "record book must not be null");
        requireUserTeam(season);
        assignCareerId(season);
        countMatch(season, match, summary);
        countClubActivity(season);
        countSeasonIfOver(season);
        List<RecordCandidate> fromMatch = matchCandidatesOf(season, match, summary);
        List<RecordCandidate> current = currentCandidatesOf(season);
        List<RecordCandidate> fromSeasonEnd = seasonEndCandidatesOf(season);
        List<RecordCandidate> candidates = joined(fromMatch, current, fromSeasonEnd);
        return book.with(candidates);
    }

    public RecordBook initialize(Season season, RecordBook book) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(book, "record book must not be null");
        requireUserTeam(season);
        BackfillStatus backfill = season.careerProgress().backfill();
        return switch (backfill) {
            case NONE -> book;
            case PENDING -> {
                seedState(season);
                yield enrichedWithThePast(season, book);
            }
            case BOOK_ONLY -> enrichedWithThePast(season, book);
        };
    }

    public RecordBookUpdate afterClubChange(Season season, RecordBook book) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(book, "record book must not be null");
        requireUserTeam(season);
        assignCareerId(season);
        countClubActivity(season);
        List<RecordCandidate> candidates = currentCandidatesOf(season);
        return book.with(candidates);
    }

    private void requireUserTeam(Season season) {
        SeasonEndRecordExtractor.userTeamOf(season);
    }

    private void assignCareerId(Season season) {
        long leagueSeed = season.league().seed();
        CareerProgress identified = season.careerProgress().withCareerIdIfUnassigned(leagueSeed);
        season.recordCareerProgress(identified);
    }

    private void countMatch(Season season, UserMatch match, MatchSummary summary) {
        CareerProgress counted = progressUpdater.withMatch(season.careerProgress(), match, summary);
        season.recordCareerProgress(counted);
    }

    private void countClubActivity(Season season) {
        CareerProgress counted = clubExtractor.careerAfterClubActivity(season.careerProgress(), season);
        season.recordCareerProgress(counted);
    }

    private void countSeasonIfOver(Season season) {
        if (!season.isOver()) {
            return;
        }
        SeasonEndRecordExtractor.ClosedSeason closed = seasonEndExtractor.closedSeasonOf(season);
        CareerProgress counted = seasonEndExtractor.careerAfter(season.careerProgress(), closed);
        season.recordCareerProgress(counted);
    }

    private List<RecordCandidate> matchCandidatesOf(Season season, UserMatch match, MatchSummary summary) {
        return matchExtractor.candidatesOf(match, summary, season.seasonNumber());
    }

    private List<RecordCandidate> currentCandidatesOf(Season season) {
        List<RecordCandidate> fromProgress = progressExtractor.candidatesOf(season);
        List<RecordCandidate> fromClub = clubExtractor.candidatesOf(season);
        return Stream.concat(fromProgress.stream(), fromClub.stream())
                .toList();
    }

    private List<RecordCandidate> seasonEndCandidatesOf(Season season) {
        if (!season.isOver()) {
            return List.of();
        }
        String userTeam = SeasonEndRecordExtractor.userTeamOf(season);
        SeasonEndRecordExtractor.ClosedSeason closed = seasonEndExtractor.closedSeasonOf(season);
        List<RecordCandidate> fromSeason = seasonEndExtractor.candidatesOf(season);
        List<RecordCandidate> fromClub = clubExtractor.seasonEndCandidates(season.careerProgress(), closed, userTeam);
        return Stream.concat(fromSeason.stream(), fromClub.stream())
                .toList();
    }

    private void seedState(Season season) {
        assignCareerId(season);
        CareerProgress state = pastCareerReader.stateOf(season);
        CareerProgress seeded = state.withStateSeeded();
        season.recordCareerProgress(seeded);
    }

    private RecordBook enrichedWithThePast(Season season, RecordBook book) {
        List<RecordCandidate> candidates = pastCareerReader.candidatesOf(season);
        return book.with(candidates).book();
    }

    private List<RecordCandidate> joined(List<RecordCandidate> first, List<RecordCandidate> second,
            List<RecordCandidate> third) {
        return Stream.of(first, second, third)
                .flatMap(List::stream)
                .toList();
    }
}
