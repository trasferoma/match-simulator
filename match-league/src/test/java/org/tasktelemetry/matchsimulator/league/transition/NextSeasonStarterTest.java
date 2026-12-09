package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

class NextSeasonStarterTest {

    private static final long PREVIOUS_SEED = 7L;

    private final NextSeasonStarter starter = NextSeasonStarter.standard();
    private final MovementProfile movementProfile = MovementProfile.defaults();

    @Test
    void aSeasonNotFinishedIsRejected() {
        Season season = new Season(FinishedSeasons.twoSeriesLeague("a1"));

        assertThatThrownBy(() -> starter.startNextSeason(season))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("finished season");
    }

    @Test
    void aNullSeasonIsRejected() {
        assertThatThrownBy(() -> starter.startNextSeason(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("season");
    }

    @Test
    void theTeamsKeepTheSameNamesRolesAndCoachWithEvolvedRosters() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));

        Season next = starter.startNextSeason(finished);

        for (LeagueGroup group : finished.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                LeagueTeam nextTeam = next.league().teamNamed(team.name());
                assertThat(nextTeam.squad().coach()).isEqualTo(team.squad().coach());
                assertThat(namesOf(nextTeam.squad())).isEqualTo(namesOf(team.squad()));
                assertThat(rolesOf(nextTeam.squad())).isEqualTo(rolesOf(team.squad()));
                assertThat(nextTeam.squad()).isNotEqualTo(team.squad());
            }
        }
    }

    @Test
    void everyPlayerWhoStaysIsOneYearOlder() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));
        LeagueTeam before = finished.league().teamNamed("a1");

        Season next = starter.startNextSeason(finished);

        LeagueTeam after = next.league().teamNamed("a1");
        assertThat(after.squad().players())
                .extracting(Player::age)
                .containsOnly(Player.DEFAULT_AGE + 1);
        assertThat(before.squad().players())
                .extracting(Player::age)
                .containsOnly(Player.DEFAULT_AGE);
    }

    @Test
    void theNewSeasonHasTheNextNumberAndAnEmptyRatingLedger() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));

        Season next = starter.startNextSeason(finished);

        assertThat(finished.seasonNumber()).isEqualTo(1);
        assertThat(next.seasonNumber()).isEqualTo(2);
        assertThat(next.ratings().entries()).isEmpty();
    }

    @Test
    void theEvolutionOfTheUserTeamIsTheOneOfTheNewSeason() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));

        SeasonEvolution evolution = starter.startNextSeasonWithEvolution(finished);

        RosterEvolution userRoster = evolution.userRoster().orElseThrow();
        assertThat(userRoster.teamName()).isEqualTo("a4");
        assertThat(userRoster.squad()).isEqualTo(evolution.season().league().teamNamed("a4").squad());
    }

    @Test
    void aLeagueWithoutUserTeamHasNoUserEvolution() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague(null));

        SeasonEvolution evolution = starter.startNextSeasonWithEvolution(finished);

        assertThat(evolution.userRoster()).isEmpty();
    }

    @Test
    void thePreviewOfTheEvolutionIsTheSameAsTheEffectiveNewSeason() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));

        SeasonEvolution preview = starter.startNextSeasonWithEvolution(finished);
        SeasonEvolution again = starter.startNextSeasonWithEvolution(finished);
        Season effective = starter.startNextSeason(finished);

        assertThat(again.userRoster()).isEqualTo(preview.userRoster());
        assertThat(again.season().league()).isEqualTo(preview.season().league());
        assertThat(effective.league()).isEqualTo(preview.season().league());
        assertThat(effective.cup()).isEqualTo(preview.season().cup());
    }

    @Test
    void startingWithEvolutionRejectsAnUnfinishedSeasonLikeStartNextSeason() {
        Season season = new Season(FinishedSeasons.twoSeriesLeague("a1"));

        assertThatThrownBy(() -> starter.startNextSeasonWithEvolution(season))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("finished season");
    }

    @Test
    void aTeamOfVeteransIsRebuiltWithTheSameSizeAndRolesAndDistinctNames() {
        League league = FinishedSeasons.twoSeriesLeagueWithVeterans("a4", "a4");
        Season finished = FinishedSeasons.withoutCup(league);
        Squad before = league.teamNamed("a4").squad();

        SeasonEvolution evolution = starter.startNextSeasonWithEvolution(finished);

        RosterEvolution userRoster = evolution.userRoster().orElseThrow();
        assertThat(userRoster.retired()).isEqualTo(before.players());
        assertThat(userRoster.arrived()).hasSize(before.players().size());
        assertThat(rolesOf(userRoster.squad())).isEqualTo(rolesOf(before));
        assertThat(namesOf(userRoster.squad())).doesNotHaveDuplicates();
        assertThat(userRoster.squad().players()).extracting(Player::age).allMatch(age -> age >= 16 && age <= 19);
    }

    @Test
    void theMovementsDoNotDependOnTheEvolutionOfTheRosters() {
        League league = FinishedSeasons.twoSeriesLeagueWithVeterans("a4", "b3");
        Season finished = FinishedSeasons.withoutCup(league);

        Season next = starter.startNextSeason(finished);

        List<LeagueGroup> groups = next.league().groups();
        assertThat(groups.get(0).teamNames()).containsExactly("a1", "a2", "b1", "b2");
        assertThat(groups.get(1).teamNames()).containsExactly("b3", "b4", "a3", "a4");
    }

    @Test
    void theSeriesAreRecomposedWithWhoStaysFirstThenWhoArrivesFromAboveThenFromBelow() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));

        Season next = starter.startNextSeason(finished);

        List<LeagueGroup> groups = next.league().groups();
        assertThat(groups).extracting(LeagueGroup::groupId).containsExactly("A-1", "B-1");
        assertThat(groups.get(0).teamNames()).containsExactly("a1", "a2", "b1", "b2");
        assertThat(groups.get(1).teamNames()).containsExactly("b3", "b4", "a3", "a4");
    }

    @Test
    void theTiersAreUpdatedForWhoMoves() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));
        TeamTier promotedTier = movementProfile.tierOfPromoted();
        TeamTier relegatedTier = movementProfile.tierOfRelegated();

        Season next = starter.startNextSeason(finished);

        List<LeagueGroup> groups = next.league().groups();
        assertThat(groups.get(0).teams())
                .extracting(LeagueTeam::name, LeagueTeam::tier)
                .containsExactly(
                        tuple("a1", TeamTier.MEDIUM),
                        tuple("a2", TeamTier.MEDIUM),
                        tuple("b1", promotedTier),
                        tuple("b2", promotedTier));
        assertThat(groups.get(1).teams())
                .extracting(LeagueTeam::name, LeagueTeam::tier)
                .containsExactly(
                        tuple("b3", TeamTier.MEDIUM),
                        tuple("b4", TeamTier.MEDIUM),
                        tuple("a3", relegatedTier),
                        tuple("a4", relegatedTier));
    }

    @Test
    void theCalendarsAreNewAndValidForEachGroup() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));

        Season next = starter.startNextSeason(finished);

        for (LeagueGroup group : next.league().groups()) {
            assertThat(group.calendar().roundCount()).isEqualTo(6);
            SeasonCalendar previousCalendar = previousGroupOf(finished, group).calendar();
            assertThat(group.calendar()).isNotEqualTo(previousCalendar);
        }
    }

    @Test
    void theSeedIsDerivedFromThePreviousOneAndDifferent() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));
        long nextSeasonStream = SeedMixer.ofText("next season");
        long expectedSeed = SeedMixer.mix(PREVIOUS_SEED, nextSeasonStream);

        Season next = starter.startNextSeason(finished);

        assertThat(next.league().seed()).isEqualTo(expectedSeed);
        assertThat(next.league().seed()).isNotEqualTo(PREVIOUS_SEED);
    }

    @Test
    void theNewSeasonStartsWithNoClosedRoundNoAbsenceNoLineupAndTheCupToPlay() {
        Season finished = FinishedSeasons.withCup(FinishedSeasons.twoSeriesLeague("a4"), "a4", 2);

        Season next = starter.startNextSeason(finished);

        assertThat(next.closedRoundCount()).isZero();
        assertThat(next.nextRound()).isEqualTo(1);
        assertThat(next.absences().entries()).isEmpty();
        assertThat(next.userLineup()).isEmpty();
        assertThat(next.cup().isScheduled()).isTrue();
        assertThat(next.cup().closedTurns()).isEmpty();
        assertThat(next.cup().turnCount()).isEqualTo(3);
    }

    @Test
    void theAbsencesOfTheFinishedSeasonDoNotCarryOver() {
        League league = FinishedSeasons.twoSeriesLeague("a4");
        Season finished = FinishedSeasons.withAnInjuredPlayerStillAbsent(league, "a4");
        assertThat(finished.absences().entries()).isNotEmpty();

        Season next = starter.startNextSeason(finished);

        assertThat(next.absences().entries()).isEmpty();
    }

    @Test
    void theUserTeamIsTheSame() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));

        Season next = starter.startNextSeason(finished);

        assertThat(next.league().userTeamName()).isEqualTo("a4");
    }

    @Test
    void aLeagueWithoutUserTeamIsAdmitted() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague(null));

        Season next = starter.startNextSeason(finished);

        assertThat(next.league().userTeam()).isEmpty();
    }

    @Test
    void theFinishedSeasonDoesNotChange() {
        Season finished = FinishedSeasons.withCup(FinishedSeasons.twoSeriesLeague("a4"), "a4", 2);
        League leagueBefore = finished.league();

        starter.startNextSeason(finished);

        assertThat(finished.league()).isEqualTo(leagueBefore);
        assertThat(finished.isOver()).isTrue();
        assertThat(finished.cup().closedTurns()).hasSize(3);
    }

    @Test
    void theSameFinishedSeasonGivesTheSameNewSeason() {
        Season finished = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));

        Season first = starter.startNextSeason(finished);
        Season second = starter.startNextSeason(finished);

        assertThat(second.league()).isEqualTo(first.league());
        assertThat(second.cup()).isEqualTo(first.cup());
    }

    @Test
    void aLeagueWithASingleSeriesGetsANewSeasonWithoutMovements() {
        LeagueGroup only = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        League league = new League(PREVIOUS_SEED, List.of(only), null);
        Season finished = FinishedSeasons.withoutCup(league);

        Season next = starter.startNextSeason(finished);

        assertThat(next.league().groups()).hasSize(1);
        assertThat(next.league().groups().get(0).teamNames()).containsExactly("a1", "a2", "a3", "a4");
        assertThat(next.league().groups().get(0).teams())
                .extracting(LeagueTeam::tier)
                .containsOnly(TeamTier.MEDIUM);
    }

    @Test
    void aSeriesWithMoreThanOneGroupIsRejectedNamingTheSeries() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("A", 2, "c1", "c2", "c3", "c4");
        League league = new League(PREVIOUS_SEED, List.of(first, second), null);
        Season finished = FinishedSeasons.withoutCup(league);

        assertThatThrownBy(() -> starter.startNextSeason(finished))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("series A");
    }

    private static List<String> namesOf(Squad squad) {
        return squad.players().stream()
                .map(Player::name)
                .toList();
    }

    private static List<Role> rolesOf(Squad squad) {
        return squad.players().stream()
                .map(Player::role)
                .toList();
    }

    private LeagueGroup previousGroupOf(Season finished, LeagueGroup group) {
        return finished.league().groups().stream()
                .filter(previous -> previous.groupId().equals(group.groupId()))
                .findFirst()
                .orElseThrow();
    }
}
