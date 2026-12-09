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
    void theCupSeedOfTheSameInputIsTheSame() {
        long first = deriver.cupSeedOf(LEAGUE_SEED, 2, 5);
        long second = new MatchSeedDeriver().cupSeedOf(LEAGUE_SEED, 2, 5);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void theCupSeedDiffersFromTheLeagueSeedOfTheSameNumbers() {
        Fixture fixture = new Fixture("Alpha", "Beta");

        for (int number = 0; number < 6; number++) {
            long leagueSeed = deriver.seedOf(LEAGUE_SEED, 3, fixture);
            long cupSeed = deriver.cupSeedOf(LEAGUE_SEED, 3, number);

            assertThat(cupSeed).isNotEqualTo(leagueSeed);
        }
    }

    @Test
    void theLeagueSeedTheTurnAndTheMatchEachChangeTheCupSeed() {
        long base = deriver.cupSeedOf(LEAGUE_SEED, 2, 5);

        assertThat(deriver.cupSeedOf(LEAGUE_SEED + 1, 2, 5)).isNotEqualTo(base);
        assertThat(deriver.cupSeedOf(LEAGUE_SEED, 3, 5)).isNotEqualTo(base);
        assertThat(deriver.cupSeedOf(LEAGUE_SEED, 2, 6)).isNotEqualTo(base);
    }

    @Test
    void theCupDrawSeedOfTheSameInputIsTheSame() {
        long first = deriver.cupDrawSeedOf(LEAGUE_SEED, 2);
        long second = new MatchSeedDeriver().cupDrawSeedOf(LEAGUE_SEED, 2);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void theLeagueSeedAndTheTurnEachChangeTheCupDrawSeed() {
        long base = deriver.cupDrawSeedOf(LEAGUE_SEED, 2);

        assertThat(deriver.cupDrawSeedOf(LEAGUE_SEED + 1, 2)).isNotEqualTo(base);
        assertThat(deriver.cupDrawSeedOf(LEAGUE_SEED, 3)).isNotEqualTo(base);
    }

    @Test
    void theCupDrawSeedDiffersFromTheSeedOfEveryMatchOfTheSameTurn() {
        long drawSeed = deriver.cupDrawSeedOf(LEAGUE_SEED, 2);

        for (int match = 0; match < 6; match++) {
            assertThat(deriver.cupSeedOf(LEAGUE_SEED, 2, match)).isNotEqualTo(drawSeed);
        }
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
