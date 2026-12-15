package org.tasktelemetry.matchsimulator.league.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.EconomyRosterValidator;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;
import org.tasktelemetry.matchsimulator.summary.PlayerTally;

public final class Season {

    private static final List<List<MatchResult>> NO_CLOSED_ROUNDS = List.of();
    private static final Absences NO_ABSENCES = Absences.none();
    private static final List<Player> NO_YOUTH = List.of();
    private static final Cup NO_CUP = Cup.none();
    private static final List<MatchRatings> NO_RATINGS = List.of();
    private static final List<MatchTallies> NO_TALLIES = List.of();
    private static final int FIRST_SEASON_NUMBER = 1;
    private static final EconomyRosterValidator ECONOMY_VALIDATOR = new EconomyRosterValidator();

    private final League league;
    private final List<List<MatchResult>> closedRounds = new ArrayList<>();
    private final int seasonNumber;
    private Absences absences;
    private Cup cup;
    private LineupDraft userLineup;
    private RatingLedger ratings;
    private TallyLedger tallies = TallyLedger.EMPTY;
    private ManagementApproval managementApproval = ManagementApproval.opening();
    private SeasonHistory history = SeasonHistory.empty();
    private LeagueEconomy economy = LeagueEconomy.none();
    private SeasonNegotiations negotiations = SeasonNegotiations.none();
    private MissedRoundsLedger missedRounds = MissedRoundsLedger.EMPTY;

    public Season(League league) {
        this(league, NO_CLOSED_ROUNDS);
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults) {
        this(league, closedRoundResults, NO_ABSENCES);
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults, Absences absences) {
        this(league, closedRoundResults, absences, NO_CUP);
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults, Absences absences, Cup cup) {
        this(league, closedRoundResults, absences, cup, FIRST_SEASON_NUMBER, RatingLedger.EMPTY);
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults, Absences absences, Cup cup,
            int seasonNumber, RatingLedger ratings) {
        this.league = Objects.requireNonNull(league, "season league must not be null");
        Objects.requireNonNull(closedRoundResults, "season closed rounds must not be null");
        Objects.requireNonNull(absences, "season absences must not be null");
        Objects.requireNonNull(cup, "season cup must not be null");
        Objects.requireNonNull(ratings, "season ratings must not be null");
        requireSeasonNumberFromOne(seasonNumber);
        for (List<MatchResult> results : closedRoundResults) {
            appendRound(results);
        }
        requireAbsencesOfTheLeague(absences, closedRounds.size());
        Set<PlayerKey> ratedPlayers = ratings.entries().keySet();
        requirePlayersOfTheRosters(ratedPlayers);
        this.absences = absences;
        this.cup = cup;
        this.seasonNumber = seasonNumber;
        this.ratings = ratings;
        requireCupCoherentWithTheRounds();
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults, Absences absences,
            LineupDraft userLineup) {
        this(league, closedRoundResults, absences, userLineup, NO_CUP);
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults, Absences absences,
            LineupDraft userLineup, Cup cup) {
        this(league, closedRoundResults, absences, cup);
        Objects.requireNonNull(userLineup, "season user lineup must not be null");
        requireUserTeam();
        requireLineupOfTheUserRoster(userLineup, NO_YOUTH);
        this.userLineup = userLineup;
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults, Absences absences, Cup cup,
            LineupDraft userLineup, int seasonNumber, RatingLedger ratings) {
        this(league, closedRoundResults, absences, cup, seasonNumber, ratings);
        Objects.requireNonNull(userLineup, "season user lineup must not be null");
        requireUserTeam();
        requireLineupOfTheUserRoster(userLineup, NO_YOUTH);
        this.userLineup = userLineup;
    }

    public static Season started(League league) {
        return started(league, FIRST_SEASON_NUMBER);
    }

    public static Season started(League league, int seasonNumber) {
        Objects.requireNonNull(league, "season league must not be null");
        int teamCount = teamNamesInLeagueOrder(league).size();
        int roundCount = league.roundCount();
        CupSchedule schedule = CupSchedule.spreadOver(teamCount, roundCount);
        Cup scheduledCup = Cup.scheduled(schedule);
        return new Season(league, NO_CLOSED_ROUNDS, NO_ABSENCES, scheduledCup, seasonNumber, RatingLedger.EMPTY);
    }

    public static Season started(League league, int seasonNumber, ManagementApproval approval) {
        Objects.requireNonNull(approval, "season management approval must not be null");
        Season season = started(league, seasonNumber);
        season.managementApproval = approval;
        return season;
    }

    public static Season started(League league, int seasonNumber, ManagementApproval approval,
            SeasonHistory history) {
        Season season = started(league, seasonNumber, approval);
        season.recordHistory(history);
        return season;
    }

    public League league() {
        return league;
    }

    public Absences absences() {
        return absences;
    }

    public Optional<LineupDraft> userLineup() {
        return Optional.ofNullable(userLineup);
    }

    public Cup cup() {
        return cup;
    }

    public int seasonNumber() {
        return seasonNumber;
    }

    public RatingLedger ratings() {
        return ratings;
    }

    public TallyLedger tallies() {
        return tallies;
    }

    public ManagementApproval managementApproval() {
        return managementApproval;
    }

    public SeasonHistory history() {
        return history;
    }

    public LeagueEconomy economy() {
        return economy;
    }

    public SeasonNegotiations negotiations() {
        return negotiations;
    }

    public MissedRoundsLedger missedRounds() {
        return missedRounds;
    }

    public OptionalInt pendingCupTurn() {
        OptionalInt nextTurn = cup.nextTurn();
        if (nextTurn.isEmpty()) {
            return OptionalInt.empty();
        }
        boolean isDue = isCupTurnDue(nextTurn.getAsInt());
        return isDue ? nextTurn : OptionalInt.empty();
    }

    public List<String> cupSurvivors() {
        List<String> teams = teamNamesInLeagueOrder(league);
        return cup.survivors(teams);
    }

    public int closedRoundCount() {
        return closedRounds.size();
    }

    public boolean isOver() {
        return closedRounds.size() == league.roundCount();
    }

    public int nextRound() {
        requireNotOver();
        return closedRounds.size() + 1;
    }

    public Optional<Fixture> userFixtureOfNextRound() {
        if (isOver()) {
            return Optional.empty();
        }
        return league.userTeam()
                .flatMap(this::fixtureOfNextRoundInvolving);
    }

    public List<List<MatchResult>> closedResults() {
        return List.copyOf(closedRounds);
    }

    public List<MatchResult> resultsOf(LeagueGroup group) {
        int roundCount = closedRoundCount();
        return resultsOf(group, roundCount);
    }

    public List<MatchResult> resultsOf(LeagueGroup group, int throughRound) {
        Objects.requireNonNull(group, "group must not be null");
        requireGroupOfTheSeason(group);
        int roundCount = closedRoundCount();
        if (throughRound < 0 || throughRound > roundCount) {
            throw new IllegalArgumentException("standings round must be between 0 and " + roundCount
                    + ", found " + throughRound);
        }
        List<String> teamNames = group.teamNames();
        return closedRounds.stream()
                .limit(throughRound)
                .flatMap(List::stream)
                .filter(result -> teamNames.contains(result.home()))
                .toList();
    }

    public void confirmUserLineup(LineupDraft draft, List<Player> youthOfNextMatch) {
        Objects.requireNonNull(draft, "lineup draft must not be null");
        Objects.requireNonNull(youthOfNextMatch, "youth of the next match must not be null");
        requireUserTeam();
        requireCompleteLineup(draft);
        requireLineupOfTheUserRoster(draft, youthOfNextMatch);
        this.userLineup = draft;
    }

    public void recordManagementApproval(ManagementApproval approval) {
        Objects.requireNonNull(approval, "season management approval must not be null");
        requireUserTeamForManagementApproval();
        this.managementApproval = approval;
    }

    public void recordHistory(SeasonHistory history) {
        Objects.requireNonNull(history, "season history must not be null");
        requireHistoryOfTheLeague(history);
        this.history = history;
    }

    public void recordEconomy(LeagueEconomy economy) {
        ECONOMY_VALIDATOR.requireCoherent(league, economy);
        this.economy = economy;
    }

    public void recordNegotiations(SeasonNegotiations negotiations) {
        Objects.requireNonNull(negotiations, "season negotiations must not be null");
        requireNegotiationsOfTheUserRoster(negotiations);
        requireTalksOnlyWithAnOpenEconomyAndExpiringContracts(negotiations);
        this.negotiations = negotiations;
    }

    public void recordMissedRounds(MissedRoundsLedger missedRounds) {
        Objects.requireNonNull(missedRounds, "season missed rounds must not be null");
        requireMissedRoundsOfTheUserRosterWithinTheClosedRounds(missedRounds);
        this.missedRounds = missedRounds;
    }

    public void closeRound(List<MatchResult> results) {
        closeRound(results, NO_ABSENCES);
    }

    public void closeRound(List<MatchResult> results, Absences newAbsences) {
        closeRound(results, newAbsences, NO_RATINGS);
    }

    public void closeRound(List<MatchResult> results, Absences newAbsences, List<MatchRatings> roundRatings) {
        closeRound(results, newAbsences, roundRatings, NO_TALLIES);
    }

    public void closeRound(List<MatchResult> results, Absences newAbsences, List<MatchRatings> roundRatings,
            List<MatchTallies> roundTallies) {
        Objects.requireNonNull(results, "round results must not be null");
        Objects.requireNonNull(newAbsences, "season absences must not be null");
        Objects.requireNonNull(roundRatings, "round ratings must not be null");
        Objects.requireNonNull(roundTallies, "round tallies must not be null");
        requireNoPendingCupTurn();
        int round = nextRound();
        List<MatchResult> inCalendarOrder = arrangeInCalendarOrder(round, results);
        requireAbsencesOfTheLeague(newAbsences, round);
        RatingLedger updatedRatings = addToTheLedger(roundRatings);
        MissedRoundsLedger updatedMissedRounds = countMissedRounds(round);
        TallyLedger updatedTallies = addToTheTallyLedger(roundTallies);
        closedRounds.add(inCalendarOrder);
        this.absences = newAbsences;
        this.missedRounds = updatedMissedRounds;
        this.ratings = updatedRatings;
        this.tallies = updatedTallies;
        forgetLettersOfPlayersOutsideTheRoster();
    }

    public void recordTallies(TallyLedger tallies) {
        Objects.requireNonNull(tallies, "season tallies must not be null");
        Set<PlayerKey> talliedPlayers = tallies.entries().keySet();
        requirePlayersOfTheRosters(talliedPlayers);
        this.tallies = tallies;
    }

    public void closeCupTurn(CupTurnResult result) {
        Objects.requireNonNull(result, "cup turn result must not be null");
        int pendingTurn = requirePendingCupTurn();
        requireResultOfTurn(pendingTurn, result);
        List<String> survivors = cupSurvivors();
        requireParticipantsAre(result, survivors);
        this.cup = cup.withClosedTurn(result);
    }

    private MissedRoundsLedger countMissedRounds(int round) {
        Optional<String> userTeam = league.userTeam();
        if (userTeam.isEmpty()) {
            return missedRounds;
        }
        return missedRounds.withRound(absences, userTeam.get(), round);
    }

    private TallyLedger addToTheTallyLedger(List<MatchTallies> roundTallies) {
        TallyLedger updated = tallies;
        for (MatchTallies matchTallies : roundTallies) {
            Objects.requireNonNull(matchTallies, "round tallies must not contain null");
            MatchTallies ofTheRoster = keepTalliesOfTheRoster(matchTallies);
            updated = updated.withMatch(ofTheRoster);
        }
        return updated;
    }

    private MatchTallies keepTalliesOfTheRoster(MatchTallies match) {
        List<PlayerTally> home = keepTalliedPlayersOfTheRoster(match.home());
        List<PlayerTally> away = keepTalliedPlayersOfTheRoster(match.away());
        return new MatchTallies(home, away);
    }

    private List<PlayerTally> keepTalliedPlayersOfTheRoster(List<PlayerTally> sideTallies) {
        List<PlayerTally> ofTheRoster = new ArrayList<>();
        for (PlayerTally tally : sideTallies) {
            Optional<LeagueTeam> team = findTeam(tally.teamName());
            if (team.isEmpty()) {
                throw new IllegalArgumentException("tally names an unknown team: " + tally.teamName());
            }
            if (isInTheRoster(team.get(), tally.playerName())) {
                ofTheRoster.add(tally);
            }
        }
        return ofTheRoster;
    }

    private RatingLedger addToTheLedger(List<MatchRatings> roundRatings) {
        RatingLedger updated = ratings;
        for (MatchRatings matchRatings : roundRatings) {
            Objects.requireNonNull(matchRatings, "round ratings must not contain null");
            MatchRatings ofTheRoster = keepRatingsOfTheRoster(matchRatings);
            updated = updated.withMatch(ofTheRoster);
        }
        return updated;
    }

    private MatchRatings keepRatingsOfTheRoster(MatchRatings match) {
        List<PlayerRating> home = keepPlayersOfTheRoster(match.home());
        List<PlayerRating> away = keepPlayersOfTheRoster(match.away());
        return new MatchRatings(home, away);
    }

    private List<PlayerRating> keepPlayersOfTheRoster(List<PlayerRating> sideRatings) {
        List<PlayerRating> ofTheRoster = new ArrayList<>();
        for (PlayerRating rating : sideRatings) {
            Optional<LeagueTeam> team = findTeam(rating.teamName());
            if (team.isEmpty()) {
                throw new IllegalArgumentException("rating names an unknown team: " + rating.teamName());
            }
            if (isInTheRoster(team.get(), rating.playerName())) {
                ofTheRoster.add(rating);
            }
        }
        return ofTheRoster;
    }

    private void requirePlayersOfTheRosters(Set<PlayerKey> keys) {
        for (PlayerKey key : keys) {
            Optional<LeagueTeam> team = findTeam(key.teamName());
            if (team.isEmpty()) {
                throw new IllegalArgumentException("ledger names an unknown team: " + key.teamName());
            }
            if (!isInTheRoster(team.get(), key.playerName())) {
                throw new IllegalArgumentException("ledger names a player who is not in the roster of "
                        + key.teamName() + ": " + key.playerName());
            }
        }
    }

    private void requireNegotiationsOfTheUserRoster(SeasonNegotiations toCheck) {
        for (PlayerKey key : toCheck.talks().entries().keySet()) {
            requirePlayerOfTheUserRoster(key, "talks");
        }
        for (PlayerKey key : toCheck.attachments().entries().keySet()) {
            requirePlayerOfTheUserRoster(key, "attachment");
        }
    }

    private void requireTalksOnlyWithAnOpenEconomyAndExpiringContracts(SeasonNegotiations toCheck) {
        Set<PlayerKey> playersInTalks = toCheck.talks().entries().keySet();
        if (!playersInTalks.isEmpty() && !economy.isOpen()) {
            throw new IllegalArgumentException("talks need an open economy but the season economy is not open");
        }
        for (PlayerKey key : playersInTalks) {
            requireExpiringContract(key);
        }
    }

    private void requireExpiringContract(PlayerKey key) {
        Optional<PlayerContract> contract = economy.contracts().contractOf(key);
        boolean expiring = contract.isPresent() && contract.get().isExpiring();
        if (!expiring) {
            throw new IllegalArgumentException("talks name a player without an expiring contract: "
                    + key.teamName() + ": " + key.playerName());
        }
    }

    private void requireMissedRoundsOfTheUserRosterWithinTheClosedRounds(MissedRoundsLedger toCheck) {
        for (Map.Entry<PlayerKey, Integer> entry : toCheck.entries().entrySet()) {
            PlayerKey key = entry.getKey();
            requirePlayerOfTheUserRoster(key, "missed rounds");
            requireNotBeyondTheClosedRounds(key, entry.getValue());
        }
    }

    private void requireNotBeyondTheClosedRounds(PlayerKey key, int rounds) {
        if (rounds > closedRounds.size()) {
            throw new IllegalArgumentException("missed rounds of " + key.playerName() + " of " + key.teamName()
                    + " must not exceed the closed rounds (" + closedRounds.size() + "), found " + rounds);
        }
    }

    private void requirePlayerOfTheUserRoster(PlayerKey key, String subject) {
        Optional<String> userTeam = league.userTeam();
        boolean ofTheUserTeam = userTeam.isPresent() && userTeam.get().equals(key.teamName());
        if (!ofTheUserTeam) {
            throw new IllegalArgumentException(subject + " name a player who is not in the roster of the user team: "
                    + key.teamName() + ": " + key.playerName());
        }
        LeagueTeam team = league.teamNamed(key.teamName());
        if (!isInTheRoster(team, key.playerName())) {
            throw new IllegalArgumentException(subject + " name a player who is not in the roster of "
                    + key.teamName() + ": " + key.playerName());
        }
    }

    private void requireHistoryOfTheLeague(SeasonHistory toCheck) {
        for (SeasonRecord record : toCheck.records()) {
            requireRecordBeforeThisSeason(record);
            requireRatingsOfKnownTeams(record);
            requireOutcomeOnlyWithUserTeam(record);
            requirePodiumsOfKnownTeams(record);
        }
    }

    private void requirePodiumsOfKnownTeams(SeasonRecord record) {
        for (GroupPodium podium : record.podiums().groups()) {
            for (ScorerRow row : podium.scorers()) {
                requirePodiumTeamKnown(record, row.player());
            }
            for (GoalkeeperRow row : podium.goalkeepers()) {
                requirePodiumTeamKnown(record, row.player());
            }
        }
    }

    private void requirePodiumTeamKnown(SeasonRecord record, PlayerKey player) {
        if (findTeam(player.teamName()).isEmpty()) {
            throw new IllegalArgumentException("history record of season " + record.seasonNumber()
                    + " has a podium of an unknown team: " + player.teamName());
        }
    }

    private void requireRecordBeforeThisSeason(SeasonRecord record) {
        if (record.seasonNumber() >= seasonNumber) {
            throw new IllegalArgumentException("history record of season " + record.seasonNumber()
                    + " must come before the season that carries it (" + seasonNumber + ")");
        }
    }

    private void requireRatingsOfKnownTeams(SeasonRecord record) {
        for (PlayerKey key : record.ratings().entries().keySet()) {
            if (findTeam(key.teamName()).isEmpty()) {
                throw new IllegalArgumentException("history record of season " + record.seasonNumber()
                        + " has ratings of an unknown team: " + key.teamName());
            }
        }
    }

    private void requireOutcomeOnlyWithUserTeam(SeasonRecord record) {
        if (record.userOutcome().isPresent() && league.userTeam().isEmpty()) {
            throw new IllegalArgumentException("history record of season " + record.seasonNumber()
                    + " has an outcome of the user team but the season league has no user team");
        }
    }

    private static boolean isInTheRoster(LeagueTeam team, String playerName) {
        return team.squad().players().stream()
                .anyMatch(player -> player.name().equals(playerName));
    }

    private static void requireSeasonNumberFromOne(int seasonNumber) {
        if (seasonNumber < FIRST_SEASON_NUMBER) {
            throw new IllegalArgumentException("season number starts from " + FIRST_SEASON_NUMBER + ", was "
                    + seasonNumber);
        }
    }

    private void appendRound(List<MatchResult> results) {
        Objects.requireNonNull(results, "round results must not be null");
        int round = nextRound();
        List<MatchResult> inCalendarOrder = arrangeInCalendarOrder(round, results);
        closedRounds.add(inCalendarOrder);
    }

    private Optional<Fixture> fixtureOfNextRoundInvolving(String teamName) {
        int round = nextRound();
        return fixturesOfRound(round).stream()
                .filter(fixture -> fixture.home().equals(teamName) || fixture.away().equals(teamName))
                .findFirst();
    }

    private List<MatchResult> arrangeInCalendarOrder(int round, List<MatchResult> results) {
        Map<Fixture, MatchResult> resultByFixture = indexByFixture(round, results);
        List<Fixture> expected = fixturesOfRound(round);
        requireOnlyExpectedFixtures(round, resultByFixture, expected);
        return expected.stream()
                .map(fixture -> resultOf(round, fixture, resultByFixture))
                .toList();
    }

    private Map<Fixture, MatchResult> indexByFixture(int round, List<MatchResult> results) {
        Map<Fixture, MatchResult> resultByFixture = new LinkedHashMap<>();
        for (MatchResult result : results) {
            Objects.requireNonNull(result, "round results must not contain null");
            requireResultOfRound(round, result);
            Fixture fixture = new Fixture(result.home(), result.away());
            if (resultByFixture.put(fixture, result) != null) {
                throw new IllegalArgumentException("round " + round + " has more than one result for " + fixture);
            }
        }
        return resultByFixture;
    }

    private void requireOnlyExpectedFixtures(int round, Map<Fixture, MatchResult> resultByFixture,
            List<Fixture> expected) {
        for (Fixture fixture : resultByFixture.keySet()) {
            if (!expected.contains(fixture)) {
                throw new IllegalArgumentException("round " + round + " has no fixture " + fixture);
            }
        }
    }

    private MatchResult resultOf(int round, Fixture fixture, Map<Fixture, MatchResult> resultByFixture) {
        MatchResult result = resultByFixture.get(fixture);
        if (result == null) {
            throw new IllegalArgumentException("round " + round + " is missing the result of " + fixture);
        }
        return result;
    }

    private void requireUserTeam() {
        if (league.userTeam().isEmpty()) {
            throw new IllegalArgumentException("the season league has no user team to remember a lineup for");
        }
    }

    private void requireUserTeamForManagementApproval() {
        if (league.userTeam().isEmpty()) {
            throw new IllegalArgumentException("the season league has no user team to record an approval for");
        }
    }

    private void requireCompleteLineup(LineupDraft draft) {
        if (!draft.isComplete()) {
            throw new IllegalArgumentException("the lineup to remember must be complete: every starter letter"
                    + " and exactly " + draft.requiredReserves() + " reserves must be assigned");
        }
    }

    private void requireLineupOfTheUserRoster(LineupDraft draft, List<Player> youth) {
        List<Player> roster = userRoster();
        for (Player player : draft.letters().keySet()) {
            if (!roster.contains(player) && !youth.contains(player)) {
                throw new IllegalArgumentException("the lineup names a player who is neither in the roster of the"
                        + " user team nor among the youth players: " + player.name());
            }
        }
    }

    private void forgetLettersOfPlayersOutsideTheRoster() {
        if (userLineup == null) {
            return;
        }
        List<Player> roster = userRoster();
        List<Player> outsideTheRoster = userLineup.letters().keySet().stream()
                .filter(player -> !roster.contains(player))
                .toList();
        this.userLineup = userLineup.without(outsideTheRoster);
    }

    private List<Player> userRoster() {
        Optional<String> userTeamName = league.userTeam();
        if (userTeamName.isEmpty()) {
            return List.of();
        }
        String teamName = userTeamName.get();
        LeagueTeam userTeam = league.teamNamed(teamName);
        return userTeam.squad().players();
    }

    private void requireAbsencesOfTheLeague(Absences toCheck, int closedRoundCount) {
        for (Absences.Entry entry : toCheck.entries()) {
            requireKnownPlayer(entry);
            requireReturnAfterClosedRounds(entry, closedRoundCount);
        }
    }

    private void requireKnownPlayer(Absences.Entry entry) {
        Optional<LeagueTeam> team = findTeam(entry.teamName());
        if (team.isEmpty()) {
            throw new IllegalArgumentException("absence names an unknown team: " + entry.teamName());
        }
        if (!isInTheRoster(team.get(), entry.playerName())) {
            throw new IllegalArgumentException("absence names an unknown player of " + entry.teamName() + ": "
                    + entry.playerName());
        }
    }

    private void requireReturnAfterClosedRounds(Absences.Entry entry, int closedRoundCount) {
        int returnRound = entry.absence().returnRound();
        if (returnRound <= closedRoundCount) {
            throw new IllegalArgumentException("absence of " + entry.playerName() + " of " + entry.teamName()
                    + " must end after the closed rounds (" + closedRoundCount + "), but returns in round "
                    + returnRound);
        }
    }

    private Optional<LeagueTeam> findTeam(String teamName) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .filter(team -> team.name().equals(teamName))
                .findFirst();
    }

    private List<Fixture> fixturesOfRound(int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .toList();
    }

    private void requireResultOfRound(int round, MatchResult result) {
        if (result.round() != round) {
            throw new IllegalArgumentException("only results of round " + round + " can be closed, found round "
                    + result.round() + " for " + result.home() + " - " + result.away());
        }
    }

    private void requireGroupOfTheSeason(LeagueGroup group) {
        if (!league.groups().contains(group)) {
            throw new IllegalArgumentException("group is not part of the season league: " + group.groupId());
        }
    }

    private boolean isCupTurnDue(int turn) {
        int afterRound = cup.schedule().afterRoundOfTurn(turn);
        return closedRounds.size() >= afterRound;
    }

    private static List<String> teamNamesInLeagueOrder(League league) {
        return league.groups().stream()
                .flatMap(group -> group.teamNames().stream())
                .toList();
    }

    private void requireNoPendingCupTurn() {
        OptionalInt pendingTurn = pendingCupTurn();
        if (pendingTurn.isPresent()) {
            int turn = pendingTurn.getAsInt();
            int afterRound = cup.schedule().afterRoundOfTurn(turn);
            int roundToClose = closedRounds.size() + 1;
            throw new IllegalStateException("cup turn " + turn + " follows round " + afterRound
                    + " and must be closed before closing round " + roundToClose);
        }
    }

    private int requirePendingCupTurn() {
        OptionalInt pendingTurn = pendingCupTurn();
        if (pendingTurn.isEmpty()) {
            throw new IllegalStateException("no cup turn is pending after " + closedRounds.size()
                    + " closed rounds");
        }
        return pendingTurn.getAsInt();
    }

    private void requireResultOfTurn(int pendingTurn, CupTurnResult result) {
        if (result.turn() != pendingTurn) {
            throw new IllegalArgumentException("only cup turn " + pendingTurn + " can be closed, found turn "
                    + result.turn());
        }
    }

    private void requireParticipantsAre(CupTurnResult turn, List<String> survivors) {
        List<String> participants = turn.participants();
        for (String team : participants) {
            if (!survivors.contains(team)) {
                throw new IllegalArgumentException("cup turn " + turn.turn()
                        + " names a team that is not among the survivors: " + team);
            }
        }
        for (String team : survivors) {
            if (!participants.contains(team)) {
                throw new IllegalArgumentException("cup turn " + turn.turn()
                        + " is missing the surviving team " + team);
            }
        }
    }

    private void requireCupCoherentWithTheRounds() {
        requireClosedTurnsPlayedBySurvivors();
        requireClosedTurnsAreDue();
        requireNoRoundBeyondTheNextTurn();
        requireCompleteCupWhenOver();
    }

    private void requireClosedTurnsPlayedBySurvivors() {
        List<String> survivors = teamNamesInLeagueOrder(league);
        for (CupTurnResult turn : cup.closedTurns()) {
            requireParticipantsAre(turn, survivors);
            survivors = survivorsAfter(turn, survivors);
        }
    }

    private List<String> survivorsAfter(CupTurnResult turn, List<String> survivors) {
        List<String> teamsThrough = turn.teamsThrough();
        return survivors.stream()
                .filter(teamsThrough::contains)
                .toList();
    }

    private void requireClosedTurnsAreDue() {
        for (CupTurnResult turn : cup.closedTurns()) {
            if (!isCupTurnDue(turn.turn())) {
                int afterRound = cup.schedule().afterRoundOfTurn(turn.turn());
                throw new IllegalArgumentException("cup turn " + turn.turn() + " follows round " + afterRound
                        + " but only " + closedRounds.size() + " rounds are closed");
            }
        }
    }

    private void requireNoRoundBeyondTheNextTurn() {
        OptionalInt nextTurn = cup.nextTurn();
        if (nextTurn.isEmpty()) {
            return;
        }
        int turn = nextTurn.getAsInt();
        int afterRound = cup.schedule().afterRoundOfTurn(turn);
        if (closedRounds.size() > afterRound) {
            throw new IllegalArgumentException(closedRounds.size() + " rounds are closed but cup turn " + turn
                    + " follows round " + afterRound + " and is not closed");
        }
    }

    private void requireCompleteCupWhenOver() {
        if (isOver() && cup.isScheduled() && !cup.isComplete()) {
            throw new IllegalArgumentException("the season is over but the cup is not complete: "
                    + cup.closedTurns().size() + " of " + cup.turnCount() + " turns are closed");
        }
    }

    private void requireNotOver() {
        if (isOver()) {
            throw new IllegalStateException("the season is over: all " + league.roundCount() + " rounds are closed");
        }
    }
}
