package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.evolution.AgeSteps;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;

class SeasonEvolutionPresenterTest {

    private final SeasonEvolutionPresenter presenter = SeasonEvolutionPresenter.italian();
    private final StarRater starRater = new StarRater(StarScaleDeriver.standard().derive(LeagueProfile.defaults()));

    @Test
    void theSectionAndItsPartsHaveTheirItalianTitles() {
        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(), List.of()));

        assertThat(view.title()).isEqualTo("Evoluzione della rosa");
        assertThat(view.stayingTitle()).isEqualTo("Chi resta");
        assertThat(view.retiredTitle()).isEqualTo("Ritirati");
        assertThat(view.arrivedTitle()).isEqualTo("Nuovi arrivati");
    }

    @Test
    void anEvolutionWithoutChangesHasNoLines() {
        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(), List.of()));

        assertThat(view.staying()).isEmpty();
        assertThat(view.retired()).isEmpty();
        assertThat(view.arrived()).isEmpty();
    }

    @Test
    void aPlayerWhoStaysShowsAgeAverageStarsAndCauseWithTheSigns() {
        Player before = player("Bianchi", Role.MIDFIELDER, 30, 50);
        Player after = player("Bianchi", Role.MIDFIELDER, 31, 52);
        PlayerEvolution evolution = new PlayerEvolution(before, after, new AgeSteps(-1, 0, 1), 1);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        SeasonEvolutionView.EvolvedLine line = view.staying().get(0);
        assertThat(line.name()).isEqualTo("Bianchi");
        assertThat(line.ageText()).isEqualTo("età 30 → 31");
        assertThat(line.averageText()).isEqualTo("media 50 → 52 (+2)");
        assertThat(line.starsText())
                .isEqualTo("stelle " + starRater.starsOf(before) + " → " + starRater.starsOf(after));
        assertThat(line.causeText()).isEqualTo("età: fisico -1, tecnico 0, esperienza +1; pagelle +1");
    }

    @Test
    void aDeclineShowsANegativeVariationWithoutAPlusSign() {
        Player before = player("Verdi", Role.FORWARD, 33, 60);
        Player after = player("Verdi", Role.FORWARD, 34, 58);
        PlayerEvolution evolution = new PlayerEvolution(before, after, new AgeSteps(-2, -1, -1), -1);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        SeasonEvolutionView.EvolvedLine line = view.staying().get(0);
        assertThat(line.averageText()).isEqualTo("media 60 → 58 (-2)");
        assertThat(line.causeText()).isEqualTo("età: fisico -2, tecnico -1, esperienza -1; pagelle -1");
    }

    @Test
    void aPlayerWhoDoesNotChangeShowsZeroWithoutSign() {
        Player before = player("Neri", Role.DEFENDER, 28, 55);
        Player after = player("Neri", Role.DEFENDER, 29, 55);
        PlayerEvolution evolution = new PlayerEvolution(before, after, new AgeSteps(0, 0, 0), 0);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        SeasonEvolutionView.EvolvedLine line = view.staying().get(0);
        assertThat(line.averageText()).isEqualTo("media 55 → 55 (0)");
        assertThat(line.causeText()).isEqualTo("età: fisico 0, tecnico 0, esperienza 0; pagelle 0");
    }

    @Test
    void theAverageIsTheRoundedMeanOfTheNineValues() {
        PlayerAttributes meanOfFiftyPointOne = new PlayerAttributes(51, 50, 50, 50, 50, 50, 50, 50, 50);
        PlayerAttributes meanOfFiftyPointSeven = new PlayerAttributes(56, 50, 50, 50, 50, 50, 50, 50, 50);
        Player before = new Player("Gialli", Role.FORWARD, 25, meanOfFiftyPointOne);
        Player after = new Player("Gialli", Role.FORWARD, 26, meanOfFiftyPointSeven);
        PlayerEvolution evolution = new PlayerEvolution(before, after, new AgeSteps(0, 0, 0), 0);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        assertThat(view.staying().get(0).averageText()).isEqualTo("media 50 → 51 (+1)");
    }

    @Test
    void theStayingLinesKeepTheOrderOfTheEvolution() {
        PlayerEvolution first = unchanged("Primo");
        PlayerEvolution second = unchanged("Secondo");
        PlayerEvolution third = unchanged("Terzo");

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(first, second, third), List.of(), List.of()));

        assertThat(view.staying()).extracting(SeasonEvolutionView.EvolvedLine::name)
                .containsExactly("Primo", "Secondo", "Terzo");
    }

    @Test
    void aRetiredPlayerShowsNameRoleAndAge() {
        Player retired = player("Vecchi", Role.DEFENDER, 35, 50);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(retired), List.of()));

        assertThat(view.retired()).containsExactly("Vecchi, difensore, 35 anni");
    }

    @Test
    void anArrivedPlayerShowsRoleAgeStarsAndTheTraitLevels() {
        Player arrived = new Player("Giovani", Role.FORWARD, 17, uniform(40), new DevelopmentTraits(90, 10));

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(), List.of(arrived)));

        SeasonEvolutionView.ArrivedLine line = view.arrived().get(0);
        assertThat(line.name()).isEqualTo("Giovani");
        assertThat(line.roleText()).isEqualTo("attaccante");
        assertThat(line.ageText()).isEqualTo("Età: 17 anni");
        assertThat(line.starsText()).isEqualTo("Stelle: " + starRater.starsOf(arrived));
        assertThat(line.growthText()).isEqualTo("Talento: alto");
        assertThat(line.resilienceText()).isEqualTo("Resilienza: basso");
    }

    @Test
    void anArrivedPlayerWithNeutralTraitsIsShownAsMedium() {
        Player arrived = new Player("Medi", Role.GOALKEEPER, 18, uniform(40));

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(), List.of(arrived)));

        SeasonEvolutionView.ArrivedLine line = view.arrived().get(0);
        assertThat(line.growthText()).isEqualTo("Talento: medio");
        assertThat(line.resilienceText()).isEqualTo("Resilienza: medio");
    }

    @Test
    void theViewsAreImmutableCopiesOfTheLists() {
        List<Player> retired = new ArrayList<>(List.of(player("Vecchi", Role.DEFENDER, 35, 50)));
        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), retired, List.of()));

        retired.clear();

        assertThat(view.retired()).hasSize(1);
    }

    @Test
    void aMissingEvolutionIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> presenter.viewOf(null));
    }

    private RosterEvolution evolutionOf(List<PlayerEvolution> evolved, List<Player> retired, List<Player> arrived) {
        Squad squad = TestSquads.squad("a1");
        return new RosterEvolution("a1", squad, evolved, retired, arrived);
    }

    private PlayerEvolution unchanged(String name) {
        Player before = player(name, Role.MIDFIELDER, 27, 50);
        Player after = player(name, Role.MIDFIELDER, 28, 50);
        return new PlayerEvolution(before, after, new AgeSteps(0, 0, 0), 0);
    }

    private Player player(String name, Role role, int age, int value) {
        return new Player(name, role, age, uniform(value));
    }

    private PlayerAttributes uniform(int value) {
        return new PlayerAttributes(value, value, value, value, value, value, value, value, value);
    }
}
