package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.ContractDemand;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class RenewalPricesBuilder {

    private static final double PERCENT_DIVISOR = 100;

    private final RenewalDemandCalculator calculator;
    private final PlayerValuer valuer;
    private final PreferredTermRule preferredTermRule;
    private final TermDistanceRule termDistanceRule;
    private final AttachmentRule attachmentRule;
    private final TermDistanceProfile profile;

    private RenewalPricesBuilder(RenewalDemandCalculator calculator, PlayerValuer valuer,
            PreferredTermRule preferredTermRule, TermDistanceRule termDistanceRule, AttachmentRule attachmentRule,
            TermDistanceProfile profile) {
        this.calculator = Objects.requireNonNull(calculator, "renewal demand calculator must not be null");
        this.valuer = Objects.requireNonNull(valuer, "player valuer must not be null");
        this.preferredTermRule = Objects.requireNonNull(preferredTermRule, "preferred term rule must not be null");
        this.termDistanceRule = Objects.requireNonNull(termDistanceRule, "term distance rule must not be null");
        this.attachmentRule = Objects.requireNonNull(attachmentRule, "attachment rule must not be null");
        this.profile = Objects.requireNonNull(profile, "term distance profile must not be null");
    }

    public static RenewalPricesBuilder of(RenewalDemandCalculator calculator, PlayerValuer valuer,
            PreferredTermRule preferredTermRule, TermDistanceRule termDistanceRule, AttachmentRule attachmentRule,
            TermDistanceProfile profile) {
        return new RenewalPricesBuilder(calculator, valuer, preferredTermRule, termDistanceRule, attachmentRule,
                profile);
    }

    public RenewalPrices build(Player player, PlayerContract contract, SeasonPodiums podiums, String teamName,
            AttachmentBook attachments, PlayerKey key) {
        Objects.requireNonNull(contract, "contract must not be null");
        PricingContext context = pricingContextOf(player, contract, podiums, teamName, attachments, key);
        List<DemandMotive> baseMotives = baseMotivesOf(context);
        List<TermPrice> terms = priceEachTerm(context);
        return new RenewalPrices(context.preferredYears(), baseMotives, terms);
    }

    private PricingContext pricingContextOf(Player player, PlayerContract contract, SeasonPodiums podiums,
            String teamName, AttachmentBook attachments, PlayerKey key) {
        int preferredYears = preferredYearsOf(player);
        List<DemandMotive> attachmentMotives = attachmentMotivesOf(attachments, key);
        int floorThousands = floorOf(player, contract);
        return new PricingContext(player, contract, podiums, teamName, preferredYears, attachmentMotives,
                floorThousands);
    }

    private int preferredYearsOf(Player player) {
        return preferredTermRule.yearsFor(player);
    }

    private List<DemandMotive> attachmentMotivesOf(AttachmentBook attachments, PlayerKey key) {
        return attachmentRule.motivesFor(attachments, key);
    }

    private int floorOf(Player player, PlayerContract contract) {
        int value = valuer.valueOf(player);
        double floorShare = profile.floorPercentOfValue() / PERCENT_DIVISOR;
        long floorOfValue = Math.round(value * floorShare);
        int salary = contract.salaryThousands();
        long floor = Math.min(floorOfValue, salary);
        return Math.toIntExact(floor);
    }

    private List<DemandMotive> baseMotivesOf(PricingContext context) {
        ContractDemand demandAtPreferredTerm = demandAt(context, context.preferredYears());
        return demandAtPreferredTerm.motives();
    }

    private List<TermPrice> priceEachTerm(PricingContext context) {
        return IntStream.rangeClosed(PlayerContract.MIN_YEARS, PlayerContract.MAX_YEARS)
                .mapToObj(years -> priceAt(context, years))
                .toList();
    }

    private TermPrice priceAt(PricingContext context, int years) {
        ContractDemand demand = demandAt(context, years);
        int minimum = Math.max(demand.minimumThousands(), context.floorThousands());
        int opening = Math.max(demand.requestThousands(), minimum);
        return new TermPrice(years, minimum, opening);
    }

    private ContractDemand demandAt(PricingContext context, int years) {
        Optional<DemandMotive> distanceMotive = termDistanceRule.motiveFor(context.preferredYears(), years);
        List<DemandMotive> uncappedMotives = distanceMotive.stream()
                .toList();
        return calculator.demandFor(context.player(), context.contract(), context.preferredYears(),
                context.podiums(), context.teamName(), context.attachmentMotives(), uncappedMotives);
    }

    private record PricingContext(Player player, PlayerContract contract, SeasonPodiums podiums, String teamName,
            int preferredYears, List<DemandMotive> attachmentMotives, int floorThousands) {
    }
}
