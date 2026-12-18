package org.tasktelemetry.matchsimulator.league.academy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.PlayerStrengthMeter;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitsProfile;

class AcademyCandidateGeneratorTest {

    private static final String TEAM = "Valdoria Dragons";
    private static final double SERIES_LEVEL = 60.0;
    private static final long SAMPLE_TEAMS = 60;
    private static final int CANDIDATES_PER_TEAM = 100;
    private static final double ROLE_SHARE_TOLERANCE = 0.03;
    private static final double TALENT_SHARE_TOLERANCE = 0.015;
    private static final double TALENT_PROBABILITY = 0.01;
    private static final int TIED_SPREAD_PAIRS = 169;
    private static final int PAIRS_REACHING_THE_TOLERANCE = 10;

    private static final RosterLimitsProfile ROSTER = MarketProfile.defaults().roster();
    private static final AcademyProfile SAMPLE_PROFILE = new AcademyProfile(CANDIDATES_PER_TEAM, 2, 16, 17, 2, 14, 6,
            5, 1, 22);
    private static final List<Player> SAMPLE = sampleOfManyTeams();

    private final AcademyCandidateGenerator generator =
            new AcademyCandidateGenerator(AcademyProfile.defaults(), ROSTER, ReplacementPlayerGenerator.standard());

    @Test
    void candidatesAreSixteenOrSeventeenAndBothAgesAppear() {
        assertThat(SAMPLE).extracting(Player::age).containsOnly(16, 17).contains(16, 17);
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void theRolesAreDrawnWithTheWeightsOfTheRosterTargets(Role role) {
        int totalWeight = ROSTER.targetByRole().values().stream()
                .mapToInt(Integer::intValue)
                .sum();
        double expectedShare = (double) ROSTER.targetByRole().get(role) / totalWeight;
        long inRole = SAMPLE.stream()
                .filter(player -> player.role() == role)
                .count();

        double share = (double) inRole / SAMPLE.size();

        assertThat(share).isCloseTo(expectedShare, within(ROLE_SHARE_TOLERANCE));
    }

    @Test
    void aSmallShareOfCandidatesReachesTheLevelOfTheSeriesMinusTheTolerance() {
        PlayerStrengthMeter meter = PlayerStrengthMeter.standard();
        double threshold = SERIES_LEVEL - SAMPLE_PROFILE.tolerance();
        long reaching = SAMPLE.stream()
                .filter(player -> meter.strengthOf(player) >= threshold)
                .count();
        double spreadShare = (double) PAIRS_REACHING_THE_TOLERANCE / TIED_SPREAD_PAIRS;
        double expectedShare = TALENT_PROBABILITY + (1 - TALENT_PROBABILITY) * spreadShare;

        double share = (double) reaching / SAMPLE.size();

        assertThat(share).isCloseTo(expectedShare, within(TALENT_SHARE_TOLERANCE));
    }

    @Test
    void theSameSeedGivesTheSameCandidatesAndAnotherSeedDifferentOnes() {
        List<Player> first = generator.candidatesFor(TEAM, SERIES_LEVEL, Set.of(), 11L);
        List<Player> again = generator.candidatesFor(TEAM, SERIES_LEVEL, Set.of(), 11L);
        List<Player> other = generator.candidatesFor(TEAM, SERIES_LEVEL, Set.of(), 12L);

        assertThat(again).isEqualTo(first);
        assertThat(other).isNotEqualTo(first);
    }

    @Test
    void candidateNamesAreDistinctAndNeverAmongTheUnavailableOnes() {
        List<Player> firstRun = generator.candidatesFor(TEAM, SERIES_LEVEL, Set.of(), 11L);
        Set<String> unavailable = Set.copyOf(firstRun.stream().map(Player::name).toList());

        List<Player> secondRun = generator.candidatesFor(TEAM, SERIES_LEVEL, unavailable, 11L);

        assertThat(firstRun).extracting(Player::name).doesNotHaveDuplicates();
        assertThat(secondRun).extracting(Player::name).doesNotHaveDuplicates().doesNotContainAnyElementsOf(unavailable);
    }

    private static List<Player> sampleOfManyTeams() {
        ReplacementPlayerGenerator youngsters = AcademyLeagues.youngstersWithoutVariation();
        AcademyCandidateGenerator sampleGenerator = new AcademyCandidateGenerator(SAMPLE_PROFILE, ROSTER, youngsters);
        return LongStream.range(0, SAMPLE_TEAMS)
                .boxed()
                .flatMap(seed -> sampleGenerator.candidatesFor(TEAM, SERIES_LEVEL, Set.of(), seed).stream())
                .toList();
    }
}
