package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class InitialContractGenerator {

    private static final String SALARY_STREAM = "initial salary";
    private static final String TERM_STREAM = "initial term";
    private static final int MINIMUM_SALARY_THOUSANDS = 1;
    private static final double PERCENT_DIVISOR = 100;

    private final TermProfile termProfile;
    private final int entrySalaryThousands;
    private final PlayerValuer valuer;
    private final PreferredTermRule termRule;

    private InitialContractGenerator(TermProfile termProfile, int entrySalaryThousands, PlayerValuer valuer,
            PreferredTermRule termRule) {
        this.termProfile = termProfile;
        this.entrySalaryThousands = entrySalaryThousands;
        this.valuer = valuer;
        this.termRule = termRule;
    }

    public static InitialContractGenerator of(
            EconomyProfile profile, PlayerValuer valuer, PreferredTermRule termRule) {
        Objects.requireNonNull(profile, "economy profile must not be null");
        Objects.requireNonNull(valuer, "player valuer must not be null");
        Objects.requireNonNull(termRule, "preferred term rule must not be null");
        int entrySalaryThousands = profile.value().minimumThousands();
        return new InitialContractGenerator(profile.term(), entrySalaryThousands, valuer, termRule);
    }

    public PlayerContract entryContractOf(int years) {
        return new PlayerContract(entrySalaryThousands, years);
    }

    public PlayerContract contractOf(Player player, String teamName, long seed) {
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        int salary = salaryOf(player, teamName, seed);
        int years = yearsOf(player, teamName, seed);
        return new PlayerContract(salary, years);
    }

    private int salaryOf(Player player, String teamName, long seed) {
        int value = valuer.valueOf(player);
        MatchRandom random = randomOf(SALARY_STREAM, seed, teamName, player.name());
        int variationPercent = termProfile.initialSalaryVariationPercent();
        int drawnPercent = random.nextIntInclusive(-variationPercent, variationPercent);
        double factor = (PERCENT_DIVISOR + drawnPercent) / PERCENT_DIVISOR;
        long salary = Math.round(value * factor);
        long atLeastMinimum = Math.max(MINIMUM_SALARY_THOUSANDS, salary);
        return Math.toIntExact(atLeastMinimum);
    }

    private int yearsOf(Player player, String teamName, long seed) {
        int preferredYears = termRule.yearsFor(player);
        MatchRandom random = randomOf(TERM_STREAM, seed, teamName, player.name());
        int shift = drawShift(random);
        return Math.min(PlayerContract.MAX_YEARS, preferredYears + shift);
    }

    private int drawShift(MatchRandom random) {
        List<Integer> weights = termProfile.initialShiftWeights();
        int totalWeight = weights.stream()
                .mapToInt(Integer::intValue)
                .sum();
        int draw = random.nextIntInclusive(1, totalWeight);
        int cumulativeWeight = 0;
        for (int shift = 0; shift < weights.size(); shift++) {
            cumulativeWeight += weights.get(shift);
            if (draw <= cumulativeWeight) {
                return shift;
            }
        }
        throw new IllegalStateException("shift draw " + draw + " is beyond the total weight " + totalWeight);
    }

    private static MatchRandom randomOf(String stream, long seed, String teamName, String playerName) {
        long streamSeed = mixedWith(seed, stream);
        long teamSeed = mixedWith(streamSeed, teamName);
        long playerSeed = mixedWith(teamSeed, playerName);
        return new MatchRandom(playerSeed);
    }

    private static long mixedWith(long seed, String text) {
        long textId = SeedMixer.ofText(text);
        return SeedMixer.mix(seed, textId);
    }
}
