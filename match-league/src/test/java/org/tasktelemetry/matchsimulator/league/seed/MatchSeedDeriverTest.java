package org.tasktelemetry.matchsimulator.league.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.Fixture;

class MatchSeedDeriverTest {

    private static final long LEAGUE_SEED = 42L;
    private static final long MATCH_SEED = 987654321L;

    private final MatchSeedDeriver deriver = new MatchSeedDeriver();

    @Test
    void theSameInputGivesTheSameSeed() {
        Fixture fixture = new Fixture("Alpha", "Beta");

        long first = deriver.seedOf(LEAGUE_SEED, 3, fixture);
        long second = new MatchSeedDeriver().seedOf(LEAGUE_SEED, 3, new Fixture("Alpha", "Beta"));

        assertThat(first).isEqualTo(second);
    }

    @Test
    void theLeagueSeedChangesTheSeed() {
        Fixture fixture = new Fixture("Alpha", "Beta");

        assertThat(deriver.seedOf(LEAGUE_SEED, 3, fixture)).isNotEqualTo(deriver.seedOf(LEAGUE_SEED + 1, 3, fixture));
    }

    @Test
    void theRoundChangesTheSeed() {
        Fixture fixture = new Fixture("Alpha", "Beta");

        assertThat(deriver.seedOf(LEAGUE_SEED, 3, fixture)).isNotEqualTo(deriver.seedOf(LEAGUE_SEED, 4, fixture));
    }

    @Test
    void theHomeTeamChangesTheSeed() {
        long alphaHome = deriver.seedOf(LEAGUE_SEED, 3, new Fixture("Alpha", "Beta"));
        long gammaHome = deriver.seedOf(LEAGUE_SEED, 3, new Fixture("Gamma", "Beta"));

        assertThat(alphaHome).isNotEqualTo(gammaHome);
    }

    @Test
    void theAwayTeamChangesTheSeed() {
        long betaAway = deriver.seedOf(LEAGUE_SEED, 3, new Fixture("Alpha", "Beta"));
        long gammaAway = deriver.seedOf(LEAGUE_SEED, 3, new Fixture("Alpha", "Gamma"));

        assertThat(betaAway).isNotEqualTo(gammaAway);
    }

    @Test
    void swappingHomeAndAwayGivesADifferentSeed() {
        long direct = deriver.seedOf(LEAGUE_SEED, 3, new Fixture("Alpha", "Beta"));
        long swapped = deriver.seedOf(LEAGUE_SEED, 3, new Fixture("Beta", "Alpha"));

        assertThat(direct).isNotEqualTo(swapped);
    }

    @Test
    void aNullFixtureIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> deriver.seedOf(LEAGUE_SEED, 1, null))
                .withMessageContaining("fixture");
    }

    @Test
    void theYouthSeedOfTheSameMatchAndTeamIsTheSame() {
        long first = deriver.youthSeedOf(MATCH_SEED, "Alpha");
        long second = new MatchSeedDeriver().youthSeedOf(MATCH_SEED, "Alpha");

        assertThat(first).isEqualTo(second);
    }

    @Test
    void theMatchSeedChangesTheYouthSeed() {
        assertThat(deriver.youthSeedOf(MATCH_SEED, "Alpha")).isNotEqualTo(deriver.youthSeedOf(MATCH_SEED + 1, "Alpha"));
    }

    @Test
    void theTeamChangesTheYouthSeed() {
        assertThat(deriver.youthSeedOf(MATCH_SEED, "Alpha")).isNotEqualTo(deriver.youthSeedOf(MATCH_SEED, "Beta"));
    }

    @Test
    void theYouthSeedIsNotTheMatchSeed() {
        assertThat(deriver.youthSeedOf(MATCH_SEED, "Alpha")).isNotEqualTo(MATCH_SEED);
    }

    @Test
    void aNullTeamNameIsRejectedForTheYouthSeed() {
        assertThatNullPointerException()
                .isThrownBy(() -> deriver.youthSeedOf(MATCH_SEED, null))
                .withMessageContaining("team name");
    }
}
