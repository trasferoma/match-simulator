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
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositions;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingStatus;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.records.CareerProgress;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.league.tracking.TrackedTeams;
import org.tasktelemetry.matchsimulator.league.tracking.TrackingProfile;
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
    private static final List<Transfer> NO_TRANSFERS = List.of();
    private static final int FIRST_SEASON_NUMBER = 1;
    private static final EconomyRosterValidator ECONOMY_VALIDATOR = new EconomyRosterValidator();

    private League league;
    private final List<List<MatchResult>> closedRounds = new ArrayList<>();
    private final int seasonNumber;
    private Absences absences;
    private Cup cup;
    private LineupDraft userLineup;
    private RatingLedger ratings;
    private TallyLedger tallies = TallyLedger.EMPTY;
    private ManagementApproval managementApproval = ManagementApproval.opening();
    private LeagueMorale morale = LeagueMorale.neutral();
    private TrainingStatus training = TrainingStatus.free();
    private SeasonHistory history = SeasonHistory.empty();
    private LeagueEconomy economy = LeagueEconomy.none();
    private SeasonNegotiations negotiations = SeasonNegotiations.none();
    private MissedRoundsLedger missedRounds = MissedRoundsLedger.EMPTY;
    private TransferMarket market = TransferMarket.none();
    private TrackedTeams trackedTeams = TrackedTeams.none();
    private ExpectedPositions expectedPositions = ExpectedPositions.none();
    private CareerProgress careerProgress = CareerProgress.none();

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
        Set<PlayerId> ratedPlayers = ratings.entries().keySet();
        requirePlayersOfTheRosters(league, ratedPlayers);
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

    public LeagueMorale morale() {
        return morale;
    }

    public TrainingStatus training() {
        return training;
    }

    public boolean canChooseTraining() {
        boolean hasUserTeam = league.userTeam().isPresent();
        return hasUserTeam && !isOver() && training.isFree();
    }

    public TrackedTeams trackedTeams() {
        return trackedTeams;
    }

    public boolean canTrackTeams() {
        boolean hasUserTeam = league.userTeam().isPresent();
        return hasUserTeam && !isOver();
    }

    public ExpectedPositions expectedPositions() {
        return expectedPositions;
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

    public TransferMarket market() {
        return market;
    }

    public CareerProgress careerProgress() {
        return careerProgress;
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

    public int remainingRoundCount() {
        return league.roundCount() - closedRounds.size();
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

    public void recordMorale(LeagueMorale morale) {
        Objects.requireNonNull(morale, "season morale must not be null");
        requireMoraleOfTheTeamsOfTheLeague(morale);
        this.morale = morale;
    }

    public void recordTraining(TrainingStatus training) {
        Objects.requireNonNull(training, "season training must not be null");
        requireUserTeamForTraining();
        this.training = training;
    }

    public void recordCareerProgress(CareerProgress careerProgress) {
        this.careerProgress = Objects.requireNonNull(careerProgress, "season career progress must not be null");
    }

    public void recordTrackedTeams(TrackedTeams trackedTeams) {
        Objects.requireNonNull(trackedTeams, "season tracked teams must not be null");
        requireTrackableTeamsOfTheLeague(trackedTeams);
        this.trackedTeams = trackedTeams;
    }

    public void recordExpectedPositions(ExpectedPositions expectedPositions) {
        Objects.requireNonNull(expectedPositions, "season expected positions must not be null");
        requireExpectedPositionsOfTheTeamsOfTheLeague(expectedPositions);
        this.expectedPositions = expectedPositions;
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
        requireNegotiationsOfTheUserRoster(league, negotiations);
        requireTalksOnlyWithAnOpenEconomyAndExpiringContracts(economy, negotiations);
        this.negotiations = negotiations;
    }

    public void recordMissedRounds(MissedRoundsLedger missedRounds) {
        Objects.requireNonNull(missedRounds, "season missed rounds must not be null");
        requireMissedRoundsOfTheUserRosterWithinTheClosedRounds(league, missedRounds);
        this.missedRounds = missedRounds;
    }

    public void recordMarket(TransferMarket market) {
        Objects.requireNonNull(market, "season market must not be null");
        requireMarketOfTheRosters(league, economy, market);
        this.market = market;
    }

    public void recordMarketChange(MarketChange change) {
        Objects.requireNonNull(change, "season market change must not be null");
        League changedLeague = change.league();
        LeagueEconomy changedEconomy = change.economy();
        requireSameLeagueShape(changedLeague);
        requireCounterNotBelowTheCurrent(changedLeague);
        requireOpenEconomyForTheMarketChange(changedEconomy);
        ECONOMY_VALIDATOR.requireCoherent(changedLeague, changedEconomy);
        requireSeasonRegistersOfTheRosters(changedLeague);
        requireNegotiationsOfTheUserRoster(changedLeague, change.negotiations());
        requireTalksOnlyWithAnOpenEconomyAndExpiringContracts(changedEconomy, change.negotiations());
        requireMissedRoundsOfTheUserRosterWithinTheClosedRounds(changedLeague, change.missedRounds());
        requireMarketOfTheRosters(changedLeague, changedEconomy, change.market());
        this.league = changedLeague;
        this.economy = changedEconomy;
        this.market = change.market();
        this.negotiations = change.negotiations();
        this.missedRounds = change.missedRounds();
        forgetLettersOfPlayersOutsideTheRoster();
    }

    public void handOverTo(String teamName) {
        requireNoUserTeamYet();
        requireNothingPlayedYet();
        League handedOver = league.withUserTeam(teamName);
        TransferMarket handedOverMarket = marketHandedOverTo(teamName);
        this.league = handedOver;
        this.market = handedOverMarket;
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
        Set<PlayerId> talliedPlayers = tallies.entries().keySet();
        requirePlayersOfTheRosters(league, talliedPlayers);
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

    private TransferMarket marketHandedOverTo(String teamName) {
        if (!market.isOpen()) {
            return market;
        }
        List<SaleListing> listingsOfOthers = market.listings().stream()
                .filter(listing -> !listing.sellerTeam().equals(teamName))
                .toList();
        return TransferMarket.of(market.freeAgents(), listingsOfOthers, NO_TRANSFERS);
    }

    private void requireNoUserTeamYet() {
        if (league.userTeam().isPresent()) {
            throw new IllegalStateException("the season league already has a user team");
        }
    }

    private void requireNothingPlayedYet() {
        boolean hasClosedRounds = !closedRounds.isEmpty();
        boolean hasClosedCupTurns = !cup.closedTurns().isEmpty();
        if (hasClosedRounds || hasClosedCupTurns) {
            throw new IllegalStateException("a club can be handed over only before the season is played");
        }
    }

    private MissedRoundsLedger countMissedRounds(int round) {
        Optional<String> userTeam = league.userTeam();
        if (userTeam.isEmpty()) {
            return missedRounds;
        }
        List<PlayerId> userPlayerIds = league.teamNamed(userTeam.get()).playerIds();
        return missedRounds.withRound(absences, userPlayerIds, round);
    }

    private TallyLedger addToTheTallyLedger(List<MatchTallies> roundTallies) {
        Map<PlayerId, SeasonTally> played = new LinkedHashMap<>();
        for (MatchTallies matchTallies : roundTallies) {
            Objects.requireNonNull(matchTallies, "round tallies must not contain null");
            collectTallies(played, matchTallies.home());
            collectTallies(played, matchTallies.away());
        }
        return tallies.withTallies(played);
    }

    private void collectTallies(Map<PlayerId, SeasonTally> played, List<PlayerTally> sideTallies) {
        for (PlayerTally playerTally : sideTallies) {
            LeagueTeam team = requireKnownTeam("tally", playerTally.teamName());
            if (isInTheRoster(team, playerTally.playerName())) {
                PlayerId id = team.idOf(playerTally.playerName());
                SeasonTally singleMatch = SeasonTally.ofMatch(playerTally);
                played.merge(id, singleMatch, SeasonTally::plus);
            }
        }
    }

    private RatingLedger addToTheLedger(List<MatchRatings> roundRatings) {
        Map<PlayerId, SeasonPerformance> played = new LinkedHashMap<>();
        for (MatchRatings matchRatings : roundRatings) {
            Objects.requireNonNull(matchRatings, "round ratings must not contain null");
            collectPerformances(played, matchRatings.home());
            collectPerformances(played, matchRatings.away());
        }
        return ratings.withPerformances(played);
    }

    private void collectPerformances(Map<PlayerId, SeasonPerformance> played, List<PlayerRating> sideRatings) {
        for (PlayerRating rating : sideRatings) {
            LeagueTeam team = requireKnownTeam("rating", rating.teamName());
            if (isInTheRoster(team, rating.playerName())) {
                PlayerId id = team.idOf(rating.playerName());
                SeasonPerformance singleMatch = SeasonPerformance.ofMatch(rating);
                played.merge(id, singleMatch, SeasonPerformance::plus);
            }
        }
    }

    private LeagueTeam requireKnownTeam(String subject, String teamName) {
        Optional<LeagueTeam> team = findTeam(teamName);
        if (team.isEmpty()) {
            throw new IllegalArgumentException(subject + " names an unknown team: " + teamName);
        }
        return team.get();
    }

    private void requireSameLeagueShape(League changed) {
        boolean sameSeed = changed.seed() == league.seed();
        boolean sameUserTeam = changed.userTeam().equals(league.userTeam());
        if (!sameSeed || !sameUserTeam) {
            throw new IllegalArgumentException(
                    "a market change must keep the seed and the user team of the season league");
        }
        List<LeagueGroup> currentGroups = league.groups();
        List<LeagueGroup> changedGroups = changed.groups();
        if (currentGroups.size() != changedGroups.size()) {
            throw new IllegalArgumentException("a market change must keep the groups of the season league: expected "
                    + currentGroups.size() + ", found " + changedGroups.size());
        }
        for (int position = 0; position < currentGroups.size(); position++) {
            LeagueGroup currentGroup = currentGroups.get(position);
            LeagueGroup changedGroup = changedGroups.get(position);
            requireSameGroupShape(currentGroup, changedGroup);
        }
    }

    private static void requireSameGroupShape(LeagueGroup current, LeagueGroup changed) {
        boolean sameId = current.groupId().equals(changed.groupId());
        boolean sameCalendar = current.calendar().equals(changed.calendar());
        boolean sameTeams = current.teamNames().equals(changed.teamNames());
        if (!sameId || !sameCalendar || !sameTeams) {
            throw new IllegalArgumentException("a market change must keep the id, the calendar and the teams of group "
                    + current.groupId());
        }
    }

    private void requireCounterNotBelowTheCurrent(League changed) {
        if (changed.nextPlayerId() < league.nextPlayerId()) {
            throw new IllegalArgumentException("the player id counter must not decrease, from "
                    + league.nextPlayerId() + " to " + changed.nextPlayerId());
        }
    }

    private static void requireOpenEconomyForTheMarketChange(LeagueEconomy changedEconomy) {
        if (!changedEconomy.isOpen()) {
            throw new IllegalArgumentException("a market change needs an open economy but the economy is not open");
        }
    }

    private void requireSeasonRegistersOfTheRosters(League target) {
        requirePlayersOfTheRosters(target, ratings.entries().keySet());
        requirePlayersOfTheRosters(target, tallies.entries().keySet());
        for (Absences.Entry entry : absences.entries()) {
            requireKnownPlayer(target, entry);
        }
    }

    private static void requireMarketOfTheRosters(League target, LeagueEconomy targetEconomy,
            TransferMarket toCheck) {
        if (toCheck.isOpen() && !targetEconomy.isOpen()) {
            throw new IllegalArgumentException("the market needs an open economy but the season economy is not open");
        }
        for (FreeAgent freeAgent : toCheck.freeAgents()) {
            requireOutsideTheRosters(target, freeAgent);
        }
        for (SaleListing listing : toCheck.listings()) {
            requireListedByTheHolder(target, listing);
        }
    }

    private static void requireOutsideTheRosters(League target, FreeAgent freeAgent) {
        if (target.teamNameOf(freeAgent.id()).isPresent()) {
            throw new IllegalArgumentException("free agent is in a roster: " + freeAgent.id().value());
        }
    }

    private static void requireListedByTheHolder(League target, SaleListing listing) {
        Optional<String> holder = target.teamNameOf(listing.id());
        boolean listedByTheHolder = holder.isPresent() && holder.get().equals(listing.sellerTeam());
        if (!listedByTheHolder) {
            throw new IllegalArgumentException("listing names a player who is not in the roster of "
                    + listing.sellerTeam() + ": " + listing.id().value());
        }
    }

    private static void requirePlayersOfTheRosters(League target, Set<PlayerId> ids) {
        for (PlayerId id : ids) {
            if (target.teamNameOf(id).isEmpty()) {
                throw new IllegalArgumentException("ledger names a player who is not in any roster: "
                        + id.value());
            }
        }
    }

    private static void requireNegotiationsOfTheUserRoster(League target, SeasonNegotiations toCheck) {
        for (PlayerId id : toCheck.talks().entries().keySet()) {
            requirePlayerOfTheUserRoster(target, id, "talks");
        }
        for (PlayerId id : toCheck.attachments().entries().keySet()) {
            requirePlayerOfTheUserRoster(target, id, "attachment");
        }
    }

    private static void requireTalksOnlyWithAnOpenEconomyAndExpiringContracts(LeagueEconomy targetEconomy,
            SeasonNegotiations toCheck) {
        Set<PlayerId> playersInTalks = toCheck.talks().entries().keySet();
        if (!playersInTalks.isEmpty() && !targetEconomy.isOpen()) {
            throw new IllegalArgumentException("talks need an open economy but the season economy is not open");
        }
        for (PlayerId id : playersInTalks) {
            requireExpiringContract(targetEconomy, id);
        }
    }

    private static void requireExpiringContract(LeagueEconomy targetEconomy, PlayerId id) {
        Optional<PlayerContract> contract = targetEconomy.contracts().contractOf(id);
        boolean expiring = contract.isPresent() && contract.get().isExpiring();
        if (!expiring) {
            throw new IllegalArgumentException("talks name a player without an expiring contract: " + id.value());
        }
    }

    private void requireMissedRoundsOfTheUserRosterWithinTheClosedRounds(League target, MissedRoundsLedger toCheck) {
        for (Map.Entry<PlayerId, Integer> entry : toCheck.entries().entrySet()) {
            PlayerId id = entry.getKey();
            requirePlayerOfTheUserRoster(target, id, "missed rounds");
            requireNotBeyondTheClosedRounds(id, entry.getValue());
        }
    }

    private void requireNotBeyondTheClosedRounds(PlayerId id, int rounds) {
        if (rounds > closedRounds.size()) {
            throw new IllegalArgumentException("missed rounds of player " + id.value()
                    + " must not exceed the closed rounds (" + closedRounds.size() + "), found " + rounds);
        }
    }

    private static void requirePlayerOfTheUserRoster(League target, PlayerId id, String subject) {
        Optional<String> userTeam = target.userTeam();
        Optional<String> holder = target.teamNameOf(id);
        boolean ofTheUserTeam = userTeam.isPresent() && holder.isPresent() && holder.get().equals(userTeam.get());
        if (!ofTheUserTeam) {
            throw new IllegalArgumentException(subject + " name a player who is not in the roster of the user team: "
                    + id.value());
        }
    }

    private void requireMoraleOfTheTeamsOfTheLeague(LeagueMorale toCheck) {
        List<String> leagueTeams = teamNamesInLeagueOrder(league);
        for (String teamName : toCheck.teams().keySet()) {
            if (!leagueTeams.contains(teamName)) {
                throw new IllegalArgumentException("morale team " + teamName + " is not a team of the league");
            }
        }
    }

    private void requireTrackableTeamsOfTheLeague(TrackedTeams toCheck) {
        if (toCheck.isEmpty()) {
            return;
        }
        Optional<String> userTeam = league.userTeam();
        if (userTeam.isEmpty()) {
            throw new IllegalArgumentException("the season league has no user team to record tracked teams for");
        }
        int maxTeams = TrackingProfile.defaults().maxTeams();
        if (toCheck.size() > maxTeams) {
            throw new IllegalArgumentException("tracked teams must be at most " + maxTeams + ", found "
                    + toCheck.size());
        }
        List<String> leagueTeams = teamNamesInLeagueOrder(league);
        for (String teamName : toCheck.names()) {
            if (!leagueTeams.contains(teamName)) {
                throw new IllegalArgumentException("tracked team " + teamName + " is not a team of the league");
            }
            if (teamName.equals(userTeam.get())) {
                throw new IllegalArgumentException("the user team cannot be tracked: " + teamName);
            }
        }
    }

    private void requireExpectedPositionsOfTheTeamsOfTheLeague(ExpectedPositions toCheck) {
        if (toCheck.isEmpty()) {
            return;
        }
        List<String> leagueTeams = teamNamesInLeagueOrder(league);
        for (String teamName : toCheck.positionByTeam().keySet()) {
            if (!leagueTeams.contains(teamName)) {
                throw new IllegalArgumentException("expected position team " + teamName
                        + " is not a team of the league");
            }
        }
        for (String teamName : leagueTeams) {
            if (toCheck.positionOf(teamName).isEmpty()) {
                throw new IllegalArgumentException("expected positions miss the team " + teamName);
            }
        }
    }

    private void requireHistoryOfTheLeague(SeasonHistory toCheck) {
        for (SeasonRecord record : toCheck.records()) {
            requireRecordBeforeThisSeason(record);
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

    private void requireUserTeamForTraining() {
        if (league.userTeam().isEmpty()) {
            throw new IllegalArgumentException("the season league has no user team to record a training for");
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
            requireKnownPlayer(league, entry);
            requireReturnAfterClosedRounds(entry, closedRoundCount);
        }
    }

    private static void requireKnownPlayer(League target, Absences.Entry entry) {
        if (target.teamNameOf(entry.playerId()).isEmpty()) {
            throw new IllegalArgumentException("absence names an unknown player: " + entry.playerId().value());
        }
    }

    private void requireReturnAfterClosedRounds(Absences.Entry entry, int closedRoundCount) {
        int returnRound = entry.absence().returnRound();
        if (returnRound <= closedRoundCount) {
            throw new IllegalArgumentException("absence of player " + entry.playerId().value()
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
