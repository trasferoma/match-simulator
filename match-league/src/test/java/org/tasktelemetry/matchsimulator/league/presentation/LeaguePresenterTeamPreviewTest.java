package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;

class LeaguePresenterTeamPreviewTest {

    private static final long LEAGUE_SEED = 2026L;

    private final LeaguePresenter presenter = LeaguePresenter.italian();
    private final League league = leagueWithoutUserTeam();

    @Test
    void aTeamWithoutSeasonShowsNameCoachAmbitionAndPlayersByRole() {
        SquadView view = presenter.squadOf(league, "Verdi");

        assertThat(view.teamName()).isEqualTo("Verdi");
        assertThat(view.coachLine()).isEqualTo("Allenatore: Verdi coach");
        assertThat(view.ambitionLabel()).isEqualTo("punta alla miglior posizione");
        assertThat(view.maxStars()).isEqualTo(StarRater.MAX_STARS);
        assertThat(playersOf(view)).extracting(SquadPlayerView::roleLabel)
                .containsExactly("portiere", "difensore", "centrocampista", "attaccante");
    }

    @Test
    void aTeamWithoutSeasonHasEveryPlayerAvailableAndNoYouthOrLetters() {
        SquadView view = presenter.squadOf(league, "Verdi");

        assertThat(playersOf(view)).hasSize(4)
                .allSatisfy(player -> {
                    assertThat(player.selectable()).isTrue();
                    assertThat(player.youth()).isFalse();
                    assertThat(player.letter()).isEmpty();
                    assertThat(player.statusLabel()).isEmpty();
                });
    }

    @Test
    void aTeamWithoutSeasonShowsTheSameViewOfTheSeasonSquadOfThatTeam() {
        League withUser = league.withUserTeam("Verdi");
        Squad squad = withUser.teamNamed("Verdi").squad();

        SquadView preview = presenter.squadOf(league, "Verdi");
        SquadView ofSeason = presenter.squad(new Season(withUser));

        assertThat(preview.teamName()).isEqualTo(ofSeason.teamName());
        assertThat(preview.coachLine()).isEqualTo(ofSeason.coachLine());
        assertThat(preview.ambitionLabel()).isEqualTo(ofSeason.ambitionLabel());
        assertThat(playersOf(preview)).extracting(SquadPlayerView::name)
                .containsExactlyElementsOf(playersOf(ofSeason).stream()
                        .filter(player -> !player.youth())
                        .map(SquadPlayerView::name)
                        .toList());
        assertThat(playersOf(preview)).hasSize(squad.players().size());
    }

    @Test
    void thePlayerIndexOfAPreviewLineOpensTheSamePlayerInTheDetail() {
        SquadView view = presenter.squadOf(league, "Blu");
        Squad squad = league.teamNamed("Blu").squad();

        for (SquadPlayerView line : playersOf(view)) {
            PlayerDetailView detail = presenter.playerDetailOf(league, "Blu", line.index());
            Player player = squad.players().get(line.index());
            assertThat(detail.name()).isEqualTo(player.name());
            assertThat(detail.name()).isEqualTo(line.name());
            assertThat(detail.stars()).isEqualTo(line.stars());
            assertThat(detail.maxStars()).isEqualTo(StarRater.MAX_STARS);
        }
    }

    @Test
    void theDetailOfAPreviewPlayerMatchesTheDetailOfTheSeasonPlayer() {
        League withUser = league.withUserTeam("Blu");
        Season season = new Season(withUser);

        PlayerDetailView preview = presenter.playerDetailOf(league, "Blu", 1);
        PlayerDetailView ofSeason = presenter.playerDetail(season, 1);

        assertThat(preview).usingRecursiveComparison().ignoringFields("ratingLine").isEqualTo(ofSeason);
        assertThat(preview.ratingLine()).isEmpty();
        assertThat(ofSeason.ratingLine()).isEqualTo("Nessuna pagella");
    }

    @Test
    void aPlayerIndexOutsideTheRosterOfAPreviewIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> presenter.playerDetailOf(league, "Verdi", -1))
                .withMessageContaining("was -1");
        assertThatIllegalArgumentException().isThrownBy(() -> presenter.playerDetailOf(league, "Verdi", 4))
                .withMessageContaining("between 0 and 3, was 4");
    }

    @Test
    void anUnknownTeamOfAPreviewIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> presenter.squadOf(league, "Nessuno"))
                .withMessageContaining("unknown team");
        assertThatIllegalArgumentException().isThrownBy(() -> presenter.playerDetailOf(league, "Nessuno", 0))
                .withMessageContaining("unknown team");
    }

    @Test
    void aNullArgumentOfAPreviewIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> presenter.squadOf((League) null, "Verdi"));
        assertThatNullPointerException().isThrownBy(() -> presenter.squadOf(league, null));
        assertThatNullPointerException().isThrownBy(() -> presenter.playerDetailOf((League) null, "Verdi", 0));
        assertThatNullPointerException().isThrownBy(() -> presenter.playerDetailOf(league, null, 0));
    }

    private static List<SquadPlayerView> playersOf(SquadView view) {
        return view.groups().stream()
                .flatMap(group -> group.players().stream())
                .toList();
    }

    private static League leagueWithoutUserTeam() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, "Rossi", "Verdi", "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), null);
    }
}
