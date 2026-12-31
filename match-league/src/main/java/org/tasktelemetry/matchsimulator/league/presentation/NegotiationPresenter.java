package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.league.economy.ContractDesk;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.RenewalOutcome;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AskingPriceRule;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentRule;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationProfile;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.OfferResponseRule;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.PatienceRule;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalPricesBuilder;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalTalks;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalTalksDesk;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.ReopeningRule;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksMood;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksReply;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TermDistanceRule;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class NegotiationPresenter {

    private static final String NO_TEXT = "";
    private static final int FULL_PERCENT = 100;
    private static final int NO_AMOUNT = 0;

    private final UserMessages messages;
    private final MoneyFormatter moneyFormatter;
    private final ContractDesk contractDesk;
    private final RenewalTalksDesk talksDesk;
    private final NegotiationProfile profile;
    private final AskingPriceRule askingPrice;
    private final PatienceRule patienceRule;
    private final ReopeningRule reopeningRule;
    private final TermDistanceRule termDistanceRule;

    public NegotiationPresenter(
            UserMessages leagueMessages,
            ContractDesk contractDesk,
            RenewalTalksDesk talksDesk,
            NegotiationProfile profile) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.contractDesk = Objects.requireNonNull(contractDesk, "contract desk must not be null");
        this.talksDesk = Objects.requireNonNull(talksDesk, "renewal talks desk must not be null");
        this.profile = Objects.requireNonNull(profile, "negotiation profile must not be null");
        this.moneyFormatter = new MoneyFormatter(leagueMessages);
        this.askingPrice = AskingPriceRule.of(profile.reopening());
        this.patienceRule = PatienceRule.of(profile.patience());
        this.reopeningRule = ReopeningRule.of(profile.reopening());
        this.termDistanceRule = TermDistanceRule.of(profile.term());
    }

    public static NegotiationPresenter standard(UserMessages leagueMessages) {
        EconomyProfile economy = EconomyProfile.defaults();
        NegotiationProfile negotiation = NegotiationProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(economy.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(economy.term(), valuer);
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(economy.demand(), valuer);
        PodiumSelector podiumSelector = PodiumSelector.standard();
        ContractDesk contractDesk = ContractDesk.of(demandCalculator, termRule, podiumSelector);
        TermDistanceRule termDistanceRule = TermDistanceRule.of(negotiation.term());
        AttachmentRule attachmentRule = AttachmentRule.of(negotiation.attachment());
        RenewalPricesBuilder pricesBuilder = RenewalPricesBuilder.of(demandCalculator, valuer, termRule,
                termDistanceRule, attachmentRule, negotiation.term());
        AskingPriceRule askingPrice = AskingPriceRule.of(negotiation.reopening());
        OfferResponseRule responseRule = OfferResponseRule.of(negotiation.offers(), negotiation.reopening(),
                askingPrice);
        PatienceRule patienceRule = PatienceRule.of(negotiation.patience());
        ReopeningRule reopeningRule = ReopeningRule.of(negotiation.reopening());
        RenewalTalksDesk talksDesk = RenewalTalksDesk.of(contractDesk, pricesBuilder, responseRule, askingPrice,
                patienceRule, reopeningRule);
        return new NegotiationPresenter(leagueMessages, contractDesk, talksDesk, negotiation);
    }

    public NegotiationView viewOf(Season season, int playerIndex, int years) {
        Objects.requireNonNull(season, "season must not be null");
        if (hasNoTalks(season, playerIndex)) {
            return NegotiationView.none();
        }
        RenewalTalks talks = talksDesk.talksOf(season, playerIndex);
        return describeTalks(season, talks, years);
    }

    public String offer(Season season, int playerIndex, int years, int amountThousands) {
        Objects.requireNonNull(season, "season must not be null");
        TalksReply reply = talksDesk.offer(season, playerIndex, years, amountThousands);
        return describeReply(reply);
    }

    public String reopen(Season season, int playerIndex) {
        Objects.requireNonNull(season, "season must not be null");
        TalksReply reply = talksDesk.reopen(season, playerIndex);
        return describeReply(reply);
    }

    private boolean hasNoTalks(Season season, int playerIndex) {
        Optional<RenewalOutcome> refusal = contractDesk.refusalOf(season, playerIndex);
        return refusal.isPresent();
    }

    private String describeReply(TalksReply reply) {
        String amount = moneyFormatter.formatPlayerAmount(reply.amountThousands());
        return messages.text(reply.outcome(), amount);
    }

    private NegotiationView describeTalks(Season season, RenewalTalks talks, int years) {
        return switch (talks.phase()) {
            case OPEN -> describeOpenTalks(talks, years);
            case BROKEN -> describeBrokenTalks(season, talks);
            case CLOSED -> describeClosedTalks(talks);
        };
    }

    private NegotiationView describeOpenTalks(RenewalTalks talks, int years) {
        int selectedYears = selectedYearsOf(talks, years);
        String moodLine = describeMood(talks);
        int request = requestFor(talks, selectedYears);
        String requestLine = describeRequest(request);
        List<TermOptionView> termOptions = describeTermOptions(talks, selectedYears);
        List<OfferOptionView> offerOptions = describeOfferOptions(request);
        List<String> motiveLines = describeMotives(talks, selectedYears);
        return new NegotiationView(moodLine, requestLine, selectedYears, termOptions, offerOptions, motiveLines,
                NO_TEXT, true, false, NO_TEXT);
    }

    private NegotiationView describeBrokenTalks(Season season, RenewalTalks talks) {
        int lastYears = talks.lastYears();
        List<String> motiveLines = describeMotives(talks, lastYears);
        String reopenLine = describeReopenLine(season, talks);
        boolean reopenEnabled = canReopenNow(season, talks);
        String reopenLabel = describeReopenLabel(reopenEnabled);
        return withoutOffers(lastYears, motiveLines, reopenLine, reopenEnabled, reopenLabel);
    }

    private NegotiationView describeClosedTalks(RenewalTalks talks) {
        List<String> noMotives = List.of();
        String closedLine = messages.text(LeagueText.NEGOTIATION_CLOSED_LINE);
        return withoutOffers(talks.lastYears(), noMotives, closedLine, false, NO_TEXT);
    }

    private NegotiationView withoutOffers(int years, List<String> motiveLines, String reopenLine,
            boolean reopenEnabled, String reopenLabel) {
        List<TermOptionView> noTerms = List.of();
        List<OfferOptionView> noOffers = List.of();
        return new NegotiationView(NO_TEXT, NO_TEXT, years, noTerms, noOffers, motiveLines, reopenLine, false,
                reopenEnabled, reopenLabel);
    }

    private int selectedYearsOf(RenewalTalks talks, int years) {
        boolean validYears = years >= PlayerContract.MIN_YEARS && years <= PlayerContract.MAX_YEARS;
        if (validYears) {
            return years;
        }
        return talks.lastYears();
    }

    private String describeMood(RenewalTalks talks) {
        TalksMood mood = patienceRule.moodOf(talks.patience());
        return messages.text(mood);
    }

    private int requestFor(RenewalTalks talks, int years) {
        return askingPrice.requestFor(talks, years);
    }

    private String describeRequest(int request) {
        String amount = moneyFormatter.formatPlayerAmount(request);
        return messages.text(LeagueText.CONTRACT_DEMAND_LINE, amount);
    }

    private List<TermOptionView> describeTermOptions(RenewalTalks talks, int selectedYears) {
        return IntStream.rangeClosed(PlayerContract.MIN_YEARS, PlayerContract.MAX_YEARS)
                .mapToObj(years -> describeTermOption(talks, years, selectedYears))
                .toList();
    }

    private TermOptionView describeTermOption(RenewalTalks talks, int years, int selectedYears) {
        int request = requestFor(talks, years);
        String price = moneyFormatter.formatPlayerAmount(request);
        String label = describeTermLabel(years, price);
        boolean selected = years == selectedYears;
        return new TermOptionView(years, label, selected);
    }

    private String describeTermLabel(int years, String price) {
        if (years == PlayerContract.MIN_YEARS) {
            return messages.text(LeagueText.NEGOTIATION_TERM_ONE_YEAR, price);
        }
        return messages.text(LeagueText.NEGOTIATION_TERM_MANY_YEARS, years, price);
    }

    private List<OfferOptionView> describeOfferOptions(int request) {
        List<Integer> percents = profile.offers().offerStepsPercent();
        List<OfferStep> steps = percents.stream()
                .map(percent -> offerStepOf(percent, request))
                .toList();
        List<OfferStep> distinctSteps = withoutRepeatedAmounts(steps);
        return distinctSteps.stream()
                .map(this::describeOffer)
                .toList();
    }

    private OfferStep offerStepOf(int percent, int request) {
        long scaledRequest = (long) request * percent;
        double share = (double) scaledRequest / FULL_PERCENT;
        int amount = (int) Math.round(share);
        return new OfferStep(percent, amount);
    }

    private List<OfferStep> withoutRepeatedAmounts(List<OfferStep> steps) {
        List<OfferStep> distinctSteps = new ArrayList<>();
        int previousAmount = NO_AMOUNT;
        for (OfferStep step : steps) {
            if (step.amountThousands() != previousAmount) {
                distinctSteps.add(step);
                previousAmount = step.amountThousands();
            }
        }
        return distinctSteps;
    }

    private OfferOptionView describeOffer(OfferStep step) {
        String amount = moneyFormatter.formatPlayerAmount(step.amountThousands());
        String label = describeOfferLabel(step.percent(), amount);
        return new OfferOptionView(label, step.amountThousands());
    }

    private String describeOfferLabel(int percent, String amount) {
        if (percent == FULL_PERCENT) {
            return messages.text(LeagueText.NEGOTIATION_OFFER_ACCEPT, amount);
        }
        return messages.text(LeagueText.NEGOTIATION_OFFER_PERCENT, percent, amount);
    }

    private List<String> describeMotives(RenewalTalks talks, int years) {
        List<String> basicMotives = describeBasicMotives(talks);
        List<String> termMotives = describeTermMotives(talks, years);
        List<String> breakLines = describeBreaks(talks);
        return Stream.of(basicMotives, termMotives, breakLines)
                .flatMap(List::stream)
                .toList();
    }

    private List<String> describeBasicMotives(RenewalTalks talks) {
        List<DemandMotive> motives = talks.prices().motives();
        return motives.stream()
                .map(this::describeMotive)
                .toList();
    }

    private List<String> describeTermMotives(RenewalTalks talks, int years) {
        int preferredYears = talks.prices().preferredYears();
        Optional<DemandMotive> termMotive = termDistanceRule.motiveFor(preferredYears, years);
        return termMotive
                .map(this::describeMotive)
                .stream()
                .toList();
    }

    private String describeMotive(DemandMotive motive) {
        int magnitude = Math.abs(motive.percent());
        return messages.text(motive.reason(), magnitude);
    }

    private List<String> describeBreaks(RenewalTalks talks) {
        int risePercent = profile.reopening().risePercentPerBreak();
        String breakLine = messages.text(LeagueText.NEGOTIATION_BREAK_LINE, risePercent);
        return Collections.nCopies(talks.breaks(), breakLine);
    }

    private String describeReopenLine(Season season, RenewalTalks talks) {
        if (canEverReopen(season, talks)) {
            return messages.text(LeagueText.NEGOTIATION_REOPEN_AFTER_ROUND, talks.reopenAfterRounds());
        }
        return messages.text(LeagueText.NEGOTIATION_NOT_REOPENABLE_LINE);
    }

    private String describeReopenLabel(boolean reopenEnabled) {
        if (reopenEnabled) {
            return messages.text(LeagueText.NEGOTIATION_REOPEN_BUTTON);
        }
        return NO_TEXT;
    }

    private boolean canReopenNow(Season season, RenewalTalks talks) {
        int closedRounds = season.closedRoundCount();
        int roundCount = roundCountOf(season);
        return reopeningRule.canReopenNow(talks, closedRounds, roundCount);
    }

    private boolean canEverReopen(Season season, RenewalTalks talks) {
        int roundCount = roundCountOf(season);
        return !season.isOver() && reopeningRule.canEverReopen(talks, roundCount);
    }

    private int roundCountOf(Season season) {
        return season.league().groups().get(0).calendar().roundCount();
    }

    private record OfferStep(int percent, int amountThousands) {
    }
}
