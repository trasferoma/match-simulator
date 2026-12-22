package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;
import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.BandEffect;
import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.MoraleVariant;
import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.StrengthThird;
import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.ThirdOutcome;
import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.VariantOutcome;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleBand;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleProfile;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MoraleBenchTest {

    private static final int SEASONS = 2;
    private static final int GROUPS = SmallLeagueProfile.DIVISION_COUNT;
    private static final int TEAM_COUNT = SmallLeagueProfile.TEAMS_PER_GROUP * SmallLeagueProfile.DIVISION_COUNT;
    private static final List<Long> SEEDS = List.of(1L);
    private static final int TEAM_SEASONS_PER_THIRD = 10;

    private final ManagementBenchConfig smallConfig = new ManagementBenchConfig(SEASONS, SEEDS);

    private MoraleReport report;

    @BeforeAll
    void playTheSmallChains() {
        MoraleProfile profile = MoraleProfile.defaults();
        MoraleBench bench = MoraleBench.standard(profile, smallConfig, SmallLeagueProfile.create());
        report = bench.run();
    }

    @Test
    void everyVariantPlaysEverySeasonOfEveryGroupAndCountsEveryTeam() {
        assertThat(report.outcomes()).extracting(VariantOutcome::variant).containsExactly(MoraleVariant.values());
        for (VariantOutcome outcome : report.outcomes()) {
            int teamSeasons = outcome.thirds().stream()
                    .mapToInt(ThirdOutcome::teamSeasons)
                    .sum();

            assertThat(outcome.groupSeasons()).isEqualTo(SEEDS.size() * SEASONS * GROUPS);
            assertThat(teamSeasons).isEqualTo(SEEDS.size() * SEASONS * TEAM_COUNT);
        }
    }

    @Test
    void theBandEffectsHaveARowForEveryBandAndTheNeutralBandChangesNothing() {
        assertThat(report.bandEffects()).extracting(BandEffect::band).containsExactly(MoraleBand.values());
        BandEffect neutral = report.bandEffects().get(MoraleBand.NORMAL.ordinal());

        assertThat(neutral.observations()).isPositive();
        assertThat(neutral.pointsGain()).isZero();
        assertThat(neutral.goalDifferenceGain()).isZero();
    }

    @Test
    void theRenderedReportShowsTheBandsTheComparisonAndTheSaturation() {
        String text = report.render();

        assertThat(text).contains("effetto di una fascia contro il neutro");
        assertThat(text).contains("effetto massimo della tabella");
        assertThat(text).contains("divario aggiunto dal morale");
        assertThat(text).contains("squadre oltre il 30% delle giornate");
    }

    @Test
    void aTableWiderThanThreePercentIsFlaggedOutsideTheThreshold() {
        MoraleProfile wide = new MoraleCurve(0.05, 1.5).moraleProfile();
        MoraleReport wideReport = new MoraleReport(wide, smallConfig, List.of(), List.of());

        assertThat(wideReport.render()).contains("effetto massimo della tabella: 5.0% (soglia 3.0%): fuori");
        assertThat(report.render()).contains("effetto massimo della tabella: 3.0% (soglia 3.0%): ok");
    }

    @Test
    void moreThanTenPercentOfTeamsInTheExtremeBandsIsFlaggedOutsideTheThreshold() {
        MoraleProfile profile = MoraleProfile.defaults();
        MoraleReport saturated = new MoraleReport(profile, smallConfig, List.of(),
                List.of(outcomeWithSaturatedTeamSeasonsPerThird(3)));
        MoraleReport calm = new MoraleReport(profile, smallConfig, List.of(),
                List.of(outcomeWithSaturatedTeamSeasonsPerThird(0)));

        assertThat(saturated.render()).contains("(soglia 10%): fuori");
        assertThat(calm.render()).contains("(soglia 10%): ok");
    }

    private VariantOutcome outcomeWithSaturatedTeamSeasonsPerThird(int saturated) {
        List<ThirdOutcome> thirds = List.of(
                thirdWithSaturated(StrengthThird.STRONGEST, saturated),
                thirdWithSaturated(StrengthThird.MIDDLE, saturated),
                thirdWithSaturated(StrengthThird.WEAKEST, saturated));
        return new VariantOutcome(MoraleVariant.WITH_MORALE, 1, 1, thirds);
    }

    private ThirdOutcome thirdWithSaturated(StrengthThird third, int saturated) {
        return new ThirdOutcome(third, TEAM_SEASONS_PER_THIRD, 60, 90, saturated, 60, 6, 30000L);
    }
}
