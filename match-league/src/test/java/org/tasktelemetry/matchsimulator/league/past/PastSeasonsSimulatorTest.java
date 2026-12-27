package org.tasktelemetry.matchsimulator.league.past;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.simulation.MatchRunner;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

class PastSeasonsSimulatorTest {

    private static final long SEED = 31L;
    private static final int PAST_SEASONS = 2;
    private static final int THREADS = 3;

    private final League league = smallLeague();

    @Test
    void thePastEndsAtTheFollowingSeasonNotPlayedAndAlwaysTheSameWay() {
        List<PastProgress> advances = new ArrayList<>();

        Season first = pastOn(MatchRunner.inSequence()).play(league, advances::add);
        Season second = pastOn(MatchRunner.onThreads(THREADS)).play(league, this::ignore);

        assertThat(first.seasonNumber()).isEqualTo(PAST_SEASONS + 1);
        assertThat(first.closedRoundCount()).isZero();
        assertThat(first.league().userTeam()).isEmpty();
        assertThat(first.history().records()).hasSize(PAST_SEASONS)
                .extracting(SeasonRecord::userOutcome)
                .allMatch(Optional::isEmpty);
        assertThat(second.league()).isEqualTo(first.league());
        assertThat(second.history()).isEqualTo(first.history());
        assertThat(second.economy()).isEqualTo(first.economy());
        int roundCount = first.remainingRoundCount();
        assertThat(advances).hasSize(PAST_SEASONS * roundCount)
                .startsWith(new PastProgress(1, PAST_SEASONS, 1, roundCount))
                .endsWith(new PastProgress(PAST_SEASONS, PAST_SEASONS, roundCount, roundCount));
    }

    @Test
    void theStandardPastLastsTwoSeasonsAndAFailureOfTheListenerStopsIt() {
        List<PastProgress> advances = new ArrayList<>();
        PastSeasonsSimulator past = PastSeasonsSimulator.standard(MatchRunner.inSequence());

        assertThatThrownBy(() -> past.play(league, progress -> stopAfter(advances, progress)))
                .isInstanceOf(IllegalStateException.class);

        assertThat(advances).extracting(PastProgress::seasonCount).containsExactly(2);
    }

    @Test
    void aLeagueWithAUserTeamHasNoPastToPlay() {
        String firstTeam = league.groups().get(0).teamNames().get(0);
        League withUser = league.withUserTeam(firstTeam);
        PastSeasonsSimulator past = pastOn(MatchRunner.inSequence());

        assertThatIllegalArgumentException().isThrownBy(() -> past.play(withUser, this::ignore));
    }

    private void stopAfter(List<PastProgress> advances, PastProgress progress) {
        advances.add(progress);
        throw new IllegalStateException("stop");
    }

    private void ignore(PastProgress progress) {
    }

    private static PastSeasonsSimulator pastOn(MatchRunner runner) {
        MatchEngine engine = new MatchEngine(EngineConfig.defaults());
        LeagueSimulator simulator = LeagueSimulator.standard()
                .playingOn(engine, runner);
        return new PastSeasonsSimulator(FirstSeasonStarter.standard(), simulator, NextSeasonStarter.standard(),
                PAST_SEASONS);
    }

    private static League smallLeague() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        DivisionProfile upper = new DivisionProfile("A", 1, List.of(medium, weak), 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        LeagueProfile profile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, AgeProfile.defaults());
        return LeagueFactory.standard().create(profile, SEED);
    }
}
