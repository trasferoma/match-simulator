package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.message.LeaderBeatenRule;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessage;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageProfile;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageSelector;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter;
import org.tasktelemetry.matchsimulator.league.save.SeasonWriter;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

class ManagementMessageSimulationTest {

    private static final long LEAGUE_SEED = 77L;

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final LeaguePresenter presenter = LeaguePresenter.italian();
    private final SeasonWriter writer = new SeasonWriter();

    @Test
    void askingForTheMessageAfterEveryRoundOfASeasonNeverChangesTheSavedSeason() {
        Season season = Season.started(leagueWithUser());

        while (!season.isOver()) {
            simulator.simulateRound(season);
            byte[] before = savedDocumentOf(season);
            presenter.managementMessageAfterRound(season);
            assertThat(savedDocumentOf(season)).isEqualTo(before);
        }
    }

    @Test
    void askingForTheMessageAfterTheCupTurnOfTheUserNeverChangesTheSavedSeason() {
        League league = leagueWithUser();
        CupTie userTie = userTieOfTheFirstTurn(league);
        Season season = Season.started(league);
        simulator.playRound(season, userDrawOfTheNextRound(season));
        simulator.playCupTurn(season, userTie);
        byte[] before = savedDocumentOf(season);

        presenter.managementMessageAfterCupTurn(season);

        assertThat(savedDocumentOf(season)).isEqualTo(before);
    }

    @Test
    void theSameSeedGivesTheSameMessagesRoundAfterRound() {
        ManagementMessageSelector selector = selectorSensitiveToAnyDecidedMatch();
        List<Optional<ManagementMessage>> first = messagesOfASeason(selector);
        List<Optional<ManagementMessage>> second = messagesOfASeason(selector);

        assertThat(first).anyMatch(Optional::isPresent);
        assertThat(second).isEqualTo(first);
    }

    private List<Optional<ManagementMessage>> messagesOfASeason(ManagementMessageSelector selector) {
        Season season = Season.started(leagueWithUser());
        List<Optional<ManagementMessage>> messages = new ArrayList<>();
        while (!season.isOver()) {
            simulator.simulateRound(season);
            Optional<ManagementMessage> message = selector.afterRound(season);
            messages.add(message);
        }
        return messages;
    }

    private static ManagementMessageSelector selectorSensitiveToAnyDecidedMatch() {
        ManagementProfile profile = ManagementProfile.defaults();
        ManagementMessageProfile messageProfile = new ManagementMessageProfile(0.01, 1.0, 1.3, 10, 5);
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        LeaderBeatenRule leaderRule = new LeaderBeatenRule(standingsCalculator, messageProfile);
        return new ManagementMessageSelector(profile, messageProfile, leaderRule);
    }

    private byte[] savedDocumentOf(Season season) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        writer.write(season, output);
        return output.toByteArray();
    }

    private CupTie userTieOfTheFirstTurn(League league) {
        Season reference = Season.started(league);
        simulator.simulateRound(reference);
        CupTurnResult firstTurn = reference.cup().closedTurns().get(0);
        String userTeam = league.userTeamName();
        return firstTurn.ties().stream()
                .filter(tie -> tie.home().equals(userTeam) || tie.away().equals(userTeam))
                .findFirst()
                .orElseThrow();
    }

    private ExternalMatchResult userDrawOfTheNextRound(Season season) {
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        return new ExternalMatchResult(userFixture.home(), userFixture.away(), 1, 1);
    }

    private static League leagueWithUser() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        DivisionProfile upper = new DivisionProfile("A", 1, List.of(medium, weak), 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, ageProfile);
        League league = LeagueFactory.standard().create(profile, LEAGUE_SEED);
        String firstTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(firstTeam);
    }
}
