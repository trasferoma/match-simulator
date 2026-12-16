package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.Attachment;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationPhase;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalPrices;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalTalks;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TermPrice;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class NextSeasonNegotiationsTest {

    private static final String USER_TEAM = "a4";
    private static final String COMPUTER_TEAM = "a3";
    private static final int CLOSED_ROUNDS = 6;
    private static final int MINUTES_PER_ROUND = 90;
    private static final int FULL_SEASON_MINUTES = CLOSED_ROUNDS * MINUTES_PER_ROUND;
    private static final int HALF_SEASON_MINUTES = FULL_SEASON_MINUTES / 2;
    private static final int ROUNDS_MISSED = 2;
    private static final int SEASONS = 3;

    private static final League LEAGUE = FinishedSeasons.twoSeriesLeague(USER_TEAM);
    private static final PlayerId KEEPER = key(USER_TEAM, "a4 goalkeeper");
    private static final PlayerId DEFENDER = key(USER_TEAM, "a4 defender");
    private static final PlayerId MIDFIELDER = key(USER_TEAM, "a4 midfielder");
    private static final PlayerId FORWARD = key(USER_TEAM, "a4 forward");
    private static final PlayerId COMPUTER_KEEPER = key(COMPUTER_TEAM, "a3 goalkeeper");

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final NextSeasonStarter starter = NextSeasonStarter.standard();
    private final FirstSeasonStarter firstSeasonStarter = FirstSeasonStarter.standardWithoutMarket();

    @Test
    void theNextSeasonHasTheAttachmentOnlyOfTheUserPlayersWithAnExpiringContractAndMinutes() {
        Season finished = finishedSeason(MissedRoundsLedger.EMPTY);

        Season next = starter.startNextSeason(finished);

        AttachmentBook attachments = next.negotiations().attachments();
        assertThat(attachments.entries().keySet()).containsExactlyInAnyOrder(KEEPER, DEFENDER);
        assertThat(attachments.attachmentOf(KEEPER).orElseThrow().playedPercent()).isEqualTo(50);
        assertThat(attachments.attachmentOf(DEFENDER).orElseThrow().playedPercent()).isEqualTo(100);
    }

    @Test
    void theNextSeasonStartsWithNoTalksAndNoMissedRounds() {
        Season finished = finishedSeason(MissedRoundsLedger.EMPTY);
        finished.recordNegotiations(talksOnTheDefender());

        Season next = starter.startNextSeason(finished);

        assertThat(next.negotiations().talks().entries()).isEmpty();
        assertThat(next.missedRounds()).isEqualTo(MissedRoundsLedger.EMPTY);
    }

    @Test
    void whoSignedHasTheRenewalOfTheContractsAndWhoDidNotLeaves() {
        Season finished = finishedSeason(MissedRoundsLedger.EMPTY);

        Season next = starter.startNextSeason(finished);

        ContractBook nextContracts = next.economy().contracts();
        assertThat(nextContracts.contractOf(DEFENDER)).contains(new PlayerContract(520, 1));
        assertThat(nextContracts.contractOf(MIDFIELDER)).isEmpty();
        assertThat(next.negotiations().attachments().attachmentOf(MIDFIELDER)).isEmpty();
    }

    @Test
    void theReplacementsOfThePlayersWhoLeftHaveNoEntry() {
        Season finished = finishedSeason(MissedRoundsLedger.EMPTY);
        Set<String> previousNames = namesOfTheUserRoster(finished);

        Season next = starter.startNextSeason(finished);

        List<String> replacements = namesOfTheUserRoster(next).stream()
                .filter(name -> !previousNames.contains(name))
                .toList();
        assertThat(replacements).isNotEmpty();
        for (String replacement : replacements) {
            PlayerId replacementId = next.league().idOf(USER_TEAM, replacement);
            assertThat(next.negotiations().attachments().attachmentOf(replacementId)).isEmpty();
        }
    }

    @Test
    void theComputerTeamsHaveNoEntries() {
        Season finished = finishedSeason(MissedRoundsLedger.EMPTY);

        Season next = starter.startNextSeason(finished);

        AttachmentBook attachments = next.negotiations().attachments();
        assertThat(attachments.attachmentOf(COMPUTER_KEEPER)).isEmpty();
        assertThat(attachments.entries().keySet())
                .allMatch(id -> next.league().teamNameOf(id).orElseThrow().equals(USER_TEAM));
    }

    @Test
    void aLongInjuryDoesNotLowerThePlayedPercentOfThePlayer() {
        Season healthy = finishedSeason(MissedRoundsLedger.EMPTY);
        Season injured = finishedSeason(missedRoundsOf(KEEPER, ROUNDS_MISSED));

        Season nextOfTheHealthy = starter.startNextSeason(healthy);
        Season nextOfTheInjured = starter.startNextSeason(injured);

        Attachment healthyAttachment = nextOfTheHealthy.negotiations().attachments().attachmentOf(KEEPER)
                .orElseThrow();
        Attachment injuredAttachment = nextOfTheInjured.negotiations().attachments().attachmentOf(KEEPER)
                .orElseThrow();
        assertThat(healthyAttachment.playedPercent()).isEqualTo(50);
        assertThat(injuredAttachment.playedPercent()).isEqualTo(75);
    }

    @Test
    void theSameInputGivesTheSameMeasure() {
        Season first = starter.startNextSeason(finishedSeason(MissedRoundsLedger.EMPTY));
        Season second = starter.startNextSeason(finishedSeason(MissedRoundsLedger.EMPTY));

        assertThat(second.negotiations()).isEqualTo(first.negotiations());
    }

    @Test
    void withoutAnOpenEconomyTheNextSeasonHasNoNegotiations() {
        League league = FinishedSeasons.twoSeriesLeague(USER_TEAM);
        Season finished = FinishedSeasons.withoutCup(league);

        Season next = starter.startNextSeason(finished);

        assertThat(next.negotiations()).isEqualTo(SeasonNegotiations.none());
    }

    @Test
    void withoutAUserTeamTheNextSeasonHasNoNegotiations() {
        League league = FinishedSeasons.twoSeriesLeague(null);
        Season finished = FinishedSeasons.withoutCup(league);
        finished.recordEconomy(firstSeasonStarter.start(league).economy());

        Season next = starter.startNextSeason(finished);

        assertThat(next.economy().isOpen()).isTrue();
        assertThat(next.negotiations()).isEqualTo(SeasonNegotiations.none());
    }

    @Test
    void theFirstSeasonHasNoMeasureAndTheFollowingOnesAreMeasuredOnTheSimulatedSeason() {
        Season season = firstSeasonStarter.start(FinishedSeasons.generatedTwoSeriesLeagueWithUser());
        assertThat(season.negotiations()).isEqualTo(SeasonNegotiations.none());
        boolean someSeasonHasMeasures = false;

        for (int index = 0; index < SEASONS; index++) {
            simulator.simulateSeason(season);
            Season next = starter.startNextSeason(season);

            assertMeasuresComeFromTheFinishedSeason(season, next);
            someSeasonHasMeasures = someSeasonHasMeasures || !next.negotiations().attachments().entries().isEmpty();
            season = next;
        }

        assertThat(someSeasonHasMeasures).isTrue();
    }

    @Test
    void theSameSeedGivesTheSameMeasuresOverThreeSeasons() {
        List<SeasonNegotiations> first = negotiationsOfThreeSeasons();
        List<SeasonNegotiations> second = negotiationsOfThreeSeasons();

        assertThat(second).isEqualTo(first);
    }

    private void assertMeasuresComeFromTheFinishedSeason(Season finished, Season next) {
        assertThat(next.negotiations().talks().entries()).isEmpty();
        assertThat(next.missedRounds().entries()).isEmpty();
        String userTeam = finished.league().userTeamName();
        for (PlayerId key : next.negotiations().attachments().entries().keySet()) {
            PlayerContract contract = next.economy().contracts().contractOf(key).orElseThrow();
            assertThat(next.league().teamNameOf(key).orElseThrow()).isEqualTo(userTeam);
            assertThat(contract.isExpiring()).as(key.toString()).isTrue();
            assertThat(finished.ratings().performanceOf(key)).as(key.toString()).isPresent();
        }
    }

    private List<SeasonNegotiations> negotiationsOfThreeSeasons() {
        List<SeasonNegotiations> negotiations = new ArrayList<>();
        Season season = firstSeasonStarter.start(FinishedSeasons.generatedTwoSeriesLeagueWithUser());
        for (int index = 0; index < SEASONS; index++) {
            simulator.simulateSeason(season);
            season = starter.startNextSeason(season);
            negotiations.add(season.negotiations());
        }
        return negotiations;
    }

    private Season finishedSeason(MissedRoundsLedger missedRounds) {
        League league = LEAGUE;
        Season closed = FinishedSeasons.withoutCup(league);
        RatingLedger ratings = ratingsOfTheScenario();
        Season finished = new Season(league, closed.closedResults(), Absences.none(), Cup.none(), 1, ratings);
        LeagueEconomy opened = firstSeasonStarter.start(league).economy();
        finished.recordEconomy(opened.withContracts(contractsOfTheScenario(opened.contracts())));
        finished.recordMissedRounds(missedRounds);
        return finished;
    }

    private ContractBook contractsOfTheScenario(ContractBook base) {
        PlayerContract withRenewal = new PlayerContract(400, 1, new AgreedRenewal(520, 1));
        return base
                .with(KEEPER, new PlayerContract(300, 2))
                .with(DEFENDER, withRenewal)
                .with(MIDFIELDER, new PlayerContract(300, 1))
                .with(FORWARD, new PlayerContract(500, 3))
                .with(COMPUTER_KEEPER, new PlayerContract(300, 2));
    }

    private RatingLedger ratingsOfTheScenario() {
        Map<PlayerId, SeasonPerformance> entries = new LinkedHashMap<>();
        entries.put(KEEPER, performanceOf(HALF_SEASON_MINUTES));
        entries.put(DEFENDER, performanceOf(FULL_SEASON_MINUTES));
        entries.put(MIDFIELDER, performanceOf(FULL_SEASON_MINUTES));
        entries.put(FORWARD, performanceOf(FULL_SEASON_MINUTES));
        entries.put(COMPUTER_KEEPER, performanceOf(FULL_SEASON_MINUTES));
        return RatingLedger.of(entries);
    }

    private SeasonNegotiations talksOnTheDefender() {
        TermPrice oneYear = new TermPrice(1, 1020, 1104);
        TermPrice twoYears = new TermPrice(2, 940, 1008);
        TermPrice threeYears = new TermPrice(3, 1020, 1104);
        List<DemandMotive> noMotives = List.of();
        RenewalPrices prices = new RenewalPrices(2, noMotives, List.of(oneYear, twoYears, threeYears));
        RenewalTalks talks = new RenewalTalks(NegotiationPhase.OPEN, prices, RenewalTalks.FULL_GAP_PERMILLE, 3, 3,
                0, 0, 2);
        TalksBook talksBook = TalksBook.EMPTY.with(DEFENDER, talks);
        return SeasonNegotiations.none().withTalks(talksBook);
    }

    private static SeasonPerformance performanceOf(int minutes) {
        long ratingMinutes = (long) PlayerRating.MIN_RATING_TENTHS * minutes;
        return new SeasonPerformance(1, minutes, ratingMinutes);
    }

    private static MissedRoundsLedger missedRoundsOf(PlayerId key, int rounds) {
        Map<PlayerId, Integer> entries = new LinkedHashMap<>();
        entries.put(key, rounds);
        return MissedRoundsLedger.of(entries);
    }

    private static Set<String> namesOfTheUserRoster(Season season) {
        LeagueTeam team = season.league().teamNamed(USER_TEAM);
        Set<String> names = new LinkedHashSet<>();
        for (Player player : team.squad().players()) {
            names.add(player.name());
        }
        return names;
    }

    private static PlayerId key(String teamName, String playerName) {
        return LEAGUE.idOf(teamName, playerName);
    }
}
