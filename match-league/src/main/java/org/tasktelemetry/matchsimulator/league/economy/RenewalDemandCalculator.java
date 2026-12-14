package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class RenewalDemandCalculator {

    private static final int WINNER_POSITION = 1;
    private static final double PERCENT_DIVISOR = 100;

    private final DemandProfile profile;
    private final PlayerValuer valuer;

    private RenewalDemandCalculator(DemandProfile profile, PlayerValuer valuer) {
        this.profile = Objects.requireNonNull(profile, "demand profile must not be null");
        this.valuer = Objects.requireNonNull(valuer, "player valuer must not be null");
    }

    public static RenewalDemandCalculator of(DemandProfile profile, PlayerValuer valuer) {
        return new RenewalDemandCalculator(profile, valuer);
    }

    public ContractDemand demandFor(Player player, PlayerContract contract, int years, SeasonPodiums podiums,
            String teamName) {
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(contract, "contract must not be null");
        Objects.requireNonNull(podiums, "season podiums must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        int value = referenceValueOf(player);
        List<DemandMotive> motives = collectMotives(player, years, podiums, teamName);
        double reference = referenceOf(value, motives);
        double salary = contract.salaryThousands();
        double excess = excessOver(reference, salary);
        int minimum = minimumOf(salary, excess, reference);
        int request = requestOf(salary, excess);
        return new ContractDemand(value, motives, minimum, request, years);
    }

    private int referenceValueOf(Player player) {
        return valuer.valueOf(player);
    }

    private List<DemandMotive> collectMotives(Player player, int years, SeasonPodiums podiums, String teamName) {
        Optional<DemandMotive> risingTalent = risingTalentMotiveOf(player);
        Optional<DemandMotive> classification = classificationMotiveOf(player, podiums, teamName);
        Optional<DemandMotive> longDeal = longDealMotiveOf(player, years);
        Optional<DemandMotive> veteran = veteranMotiveOf(player);
        return Stream.of(risingTalent, classification, longDeal, veteran)
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<DemandMotive> risingTalentMotiveOf(Player player) {
        int growth = player.traits().growth();
        boolean isRisingTalent = player.age() <= profile.risingTalentMaxAge()
                && growth > profile.risingTalentMinGrowth();
        if (!isRisingTalent) {
            return Optional.empty();
        }
        double growthShare = (double) growth / DevelopmentTraits.MAX_VALUE;
        double exactPercent = profile.risingTalentMaxPercent() * growthShare;
        int percent = roundedOf(exactPercent);
        if (percent == 0) {
            return Optional.empty();
        }
        DemandMotive motive = new DemandMotive(DemandReason.RISING_TALENT, percent);
        return Optional.of(motive);
    }

    private Optional<DemandMotive> classificationMotiveOf(Player player, SeasonPodiums podiums, String teamName) {
        String playerName = player.name();
        PlayerKey key = new PlayerKey(teamName, playerName);
        OptionalInt bestPosition = bestPodiumPositionOf(key, podiums);
        if (bestPosition.isEmpty()) {
            return Optional.empty();
        }
        boolean isWinner = bestPosition.getAsInt() == WINNER_POSITION;
        DemandReason reason = isWinner ? DemandReason.SEASON_WINNER : DemandReason.SEASON_PODIUM;
        int percent = isWinner ? profile.winnerPercent() : profile.podiumPercent();
        DemandMotive motive = new DemandMotive(reason, percent);
        return Optional.of(motive);
    }

    private OptionalInt bestPodiumPositionOf(PlayerKey key, SeasonPodiums podiums) {
        IntStream scorerPositions = podiums.groups().stream()
                .map(GroupPodium::scorers)
                .flatMap(List::stream)
                .filter(row -> row.player().equals(key))
                .mapToInt(ScorerRow::position);
        IntStream goalkeeperPositions = podiums.groups().stream()
                .map(GroupPodium::goalkeepers)
                .flatMap(List::stream)
                .filter(row -> row.player().equals(key))
                .mapToInt(GoalkeeperRow::position);
        return IntStream.concat(scorerPositions, goalkeeperPositions).min();
    }

    private Optional<DemandMotive> longDealMotiveOf(Player player, int years) {
        int extraYears = years - PlayerContract.MIN_YEARS;
        boolean isLongDealForMature = player.age() >= profile.longDealMatureAge() && extraYears > 0;
        if (!isLongDealForMature) {
            return Optional.empty();
        }
        int percent = -profile.longDealDiscountPercentPerYear() * extraYears;
        DemandMotive motive = new DemandMotive(DemandReason.LONG_DEAL_DISCOUNT, percent);
        return Optional.of(motive);
    }

    private Optional<DemandMotive> veteranMotiveOf(Player player) {
        boolean isVeteran = player.age() >= profile.veteranAge();
        if (!isVeteran) {
            return Optional.empty();
        }
        int percent = -profile.veteranPercent();
        DemandMotive motive = new DemandMotive(DemandReason.VETERAN_CALM, percent);
        return Optional.of(motive);
    }

    private double referenceOf(int value, List<DemandMotive> motives) {
        int motivesPercent = motives.stream()
                .mapToInt(DemandMotive::percent)
                .sum();
        int cap = profile.motiveCapPercent();
        int atMostCap = Math.min(cap, motivesPercent);
        int cappedPercent = Math.max(-cap, atMostCap);
        return value * (1 + cappedPercent / PERCENT_DIVISOR);
    }

    private double excessOver(double reference, double salary) {
        double tolerated = salary * (1 + profile.tolerancePercent() / PERCENT_DIVISOR);
        return Math.max(0, reference - tolerated);
    }

    private int minimumOf(double salary, double excess, double reference) {
        double overpayment = Math.max(0, salary - reference);
        double maxCut = salary * profile.maxCutPercent() / PERCENT_DIVISOR;
        double cut = Math.min(overpayment, maxCut);
        double minimum = salary + excess - cut;
        return roundedOf(minimum);
    }

    private int requestOf(double salary, double excess) {
        double margin = 1 + profile.marginPercent() / PERCENT_DIVISOR;
        double request = salary + excess * margin;
        return roundedOf(request);
    }

    private int roundedOf(double thousands) {
        long rounded = Math.round(thousands);
        return Math.toIntExact(rounded);
    }
}
