package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ContractDesk;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.RenewalOutcome;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class RenewalTalksDesk {

    private static final int NO_YEARS = 0;
    private static final int NO_AMOUNT = 0;
    private static final int NO_BREAKS = 0;
    private static final int NO_REOPEN_ROUND = 0;

    private final ContractDesk contractDesk;
    private final RenewalPricesBuilder pricesBuilder;
    private final OfferResponseRule responseRule;
    private final AskingPriceRule askingPrice;
    private final PatienceRule patienceRule;
    private final ReopeningRule reopeningRule;

    private RenewalTalksDesk(ContractDesk contractDesk, RenewalPricesBuilder pricesBuilder,
            OfferResponseRule responseRule, AskingPriceRule askingPrice, PatienceRule patienceRule,
            ReopeningRule reopeningRule) {
        this.contractDesk = contractDesk;
        this.pricesBuilder = pricesBuilder;
        this.responseRule = responseRule;
        this.askingPrice = askingPrice;
        this.patienceRule = patienceRule;
        this.reopeningRule = reopeningRule;
    }

    public static RenewalTalksDesk of(ContractDesk contractDesk, RenewalPricesBuilder pricesBuilder,
            OfferResponseRule responseRule, AskingPriceRule askingPrice, PatienceRule patienceRule,
            ReopeningRule reopeningRule) {
        Objects.requireNonNull(contractDesk, "contract desk must not be null");
        Objects.requireNonNull(pricesBuilder, "renewal prices builder must not be null");
        Objects.requireNonNull(responseRule, "offer response rule must not be null");
        Objects.requireNonNull(askingPrice, "asking price rule must not be null");
        Objects.requireNonNull(patienceRule, "patience rule must not be null");
        Objects.requireNonNull(reopeningRule, "reopening rule must not be null");
        return new RenewalTalksDesk(contractDesk, pricesBuilder, responseRule, askingPrice, patienceRule,
                reopeningRule);
    }

    public RenewalTalks talksOf(Season season, int playerIndex) {
        Optional<TalksOutcome> contractRefusal = contractRefusalOf(season, playerIndex);
        if (contractRefusal.isPresent()) {
            throw new IllegalStateException("there are no talks for the player: " + contractRefusal.get());
        }
        Subject subject = subjectAt(season, playerIndex);
        return registeredOrProspectiveTalksOf(season, subject);
    }

    public TalksReply offer(Season season, int playerIndex, int years, int offerThousands) {
        Optional<TalksOutcome> contractRefusal = contractRefusalOf(season, playerIndex);
        if (contractRefusal.isPresent()) {
            return refusedWith(contractRefusal.get());
        }
        Subject subject = subjectAt(season, playerIndex);
        RenewalTalks talks = registeredOrProspectiveTalksOf(season, subject);
        Optional<TalksOutcome> phaseRefusal = refusalToAnOffer(season, talks);
        if (phaseRefusal.isPresent()) {
            return refusedWith(phaseRefusal.get());
        }
        OfferResponse response = answerOffer(season, talks, years, offerThousands);
        return concludeOffer(season, subject, years, response);
    }

    public TalksReply reopen(Season season, int playerIndex) {
        Optional<TalksOutcome> contractRefusal = contractRefusalOf(season, playerIndex);
        if (contractRefusal.isPresent()) {
            return refusedWith(contractRefusal.get());
        }
        Subject subject = subjectAt(season, playerIndex);
        Optional<RenewalTalks> registered = registeredTalksOf(season, subject);
        if (registered.isEmpty()) {
            return refusedWith(TalksOutcome.NOT_BROKEN);
        }
        RenewalTalks talks = registered.get();
        Optional<TalksOutcome> phaseRefusal = refusalToReopening(season, talks);
        if (phaseRefusal.isPresent()) {
            return refusedWith(phaseRefusal.get());
        }
        return reopenTalks(season, subject, talks);
    }

    private OfferResponse answerOffer(Season season, RenewalTalks talks, int years, int offerThousands) {
        int closedRounds = season.closedRoundCount();
        return responseRule.respond(talks, years, offerThousands, closedRounds);
    }

    private Optional<TalksOutcome> contractRefusalOf(Season season, int playerIndex) {
        Optional<RenewalOutcome> refusal = contractDesk.refusalOf(season, playerIndex);
        return refusal.map(this::talksOutcomeOf);
    }

    private TalksOutcome talksOutcomeOf(RenewalOutcome outcome) {
        return switch (outcome) {
            case SIGNED -> TalksOutcome.SIGNED;
            case NOT_EXPIRING -> TalksOutcome.NOT_EXPIRING;
            case ALREADY_RENEWED -> TalksOutcome.ALREADY_RENEWED;
            case SEASON_OVER -> TalksOutcome.SEASON_OVER;
            case NO_ECONOMY -> TalksOutcome.NO_ECONOMY;
        };
    }

    private TalksReply refusedWith(TalksOutcome outcome) {
        return new TalksReply(outcome, NO_YEARS, NO_AMOUNT);
    }

    private Subject subjectAt(Season season, int playerIndex) {
        Player player = contractDesk.userPlayerAt(season, playerIndex);
        String teamName = season.league().userTeamName();
        PlayerKey key = new PlayerKey(teamName, player.name());
        PlayerContract contract = contractDesk.contractOf(season, key);
        return new Subject(playerIndex, key, player, contract);
    }

    private Optional<RenewalTalks> registeredTalksOf(Season season, Subject subject) {
        TalksBook book = season.negotiations().talks();
        return book.talksOf(subject.key());
    }

    private RenewalTalks registeredOrProspectiveTalksOf(Season season, Subject subject) {
        Optional<RenewalTalks> registered = registeredTalksOf(season, subject);
        return registered.orElseGet(() -> prospectiveTalksOf(season, subject));
    }

    private RenewalTalks prospectiveTalksOf(Season season, Subject subject) {
        RenewalPrices prices = frozenPricesOf(season, subject);
        int patience = initialPatienceOf(prices);
        return new RenewalTalks(NegotiationPhase.OPEN, prices, RenewalTalks.FULL_GAP_PERMILLE, patience, patience,
                NO_BREAKS, NO_REOPEN_ROUND, prices.preferredYears());
    }

    private RenewalPrices frozenPricesOf(Season season, Subject subject) {
        SeasonPodiums podiums = contractDesk.podiumsOf(season);
        String teamName = season.league().userTeamName();
        AttachmentBook attachments = season.negotiations().attachments();
        return pricesBuilder.build(subject.player(), subject.contract(), podiums, teamName, attachments,
                subject.key());
    }

    private int initialPatienceOf(RenewalPrices prices) {
        int attachmentPoints = attachmentPointsOf(prices);
        return patienceRule.initialFor(attachmentPoints);
    }

    private int attachmentPointsOf(RenewalPrices prices) {
        return prices.motives().stream()
                .filter(this::isAttachmentMotive)
                .mapToInt(DemandMotive::percent)
                .sum();
    }

    private boolean isAttachmentMotive(DemandMotive motive) {
        DemandReason reason = motive.reason();
        return reason == DemandReason.REGULAR_STARTER
                || reason == DemandReason.LITTLE_PLAYING_TIME
                || reason == DemandReason.COMFORTABLE_IN_TEAM
                || reason == DemandReason.OUTGROWN_TEAM;
    }

    private Optional<TalksOutcome> refusalToAnOffer(Season season, RenewalTalks talks) {
        return switch (talks.phase()) {
            case OPEN -> Optional.empty();
            case CLOSED -> Optional.of(TalksOutcome.ALREADY_CLOSED);
            case BROKEN -> brokenTalksRefusal(season, talks);
        };
    }

    private Optional<TalksOutcome> brokenTalksRefusal(Season season, RenewalTalks brokenTalks) {
        TalksOutcome reason = reasonToReopenFirst(season, brokenTalks);
        return Optional.of(reason);
    }

    private TalksOutcome reasonToReopenFirst(Season season, RenewalTalks brokenTalks) {
        Optional<TalksOutcome> obstacle = reopeningObstacleOf(season, brokenTalks);
        return obstacle.orElse(TalksOutcome.MUST_REOPEN);
    }

    private Optional<TalksOutcome> refusalToReopening(Season season, RenewalTalks talks) {
        return switch (talks.phase()) {
            case OPEN -> Optional.of(TalksOutcome.NOT_BROKEN);
            case CLOSED -> Optional.of(TalksOutcome.ALREADY_CLOSED);
            case BROKEN -> reopeningObstacleOf(season, talks);
        };
    }

    private Optional<TalksOutcome> reopeningObstacleOf(Season season, RenewalTalks brokenTalks) {
        int closedRounds = season.closedRoundCount();
        int roundCount = roundCountOf(season);
        if (reopeningRule.canReopenNow(brokenTalks, closedRounds, roundCount)) {
            return Optional.empty();
        }
        if (reopeningRule.canEverReopen(brokenTalks, roundCount)) {
            return Optional.of(TalksOutcome.WAIT_TO_REOPEN);
        }
        return Optional.of(TalksOutcome.NOT_REOPENABLE);
    }

    private int roundCountOf(Season season) {
        return season.league().groups().get(0).calendar().roundCount();
    }

    private TalksReply concludeOffer(Season season, Subject subject, int years, OfferResponse response) {
        int amount = response.amountThousands();
        if (response.outcome() == TalksOutcome.SIGNED) {
            return signRenewal(season, subject, years, amount);
        }
        recordTalks(season, subject, response.talks());
        return new TalksReply(response.outcome(), years, amount);
    }

    private TalksReply signRenewal(Season season, Subject subject, int years, int amountThousands) {
        AgreedRenewal renewal = new AgreedRenewal(amountThousands, years);
        RenewalOutcome outcome = contractDesk.renewAt(season, subject.index(), renewal);
        forgetTalks(season, subject);
        TalksOutcome talksOutcome = talksOutcomeOf(outcome);
        return new TalksReply(talksOutcome, years, amountThousands);
    }

    private TalksReply reopenTalks(Season season, Subject subject, RenewalTalks brokenTalks) {
        RenewalTalks reopened = reopenedWithRestartedPatience(brokenTalks);
        recordTalks(season, subject, reopened);
        int years = reopened.lastYears();
        int request = askingPrice.requestFor(reopened, years);
        return new TalksReply(TalksOutcome.TALKS_REOPENED, years, request);
    }

    private RenewalTalks reopenedWithRestartedPatience(RenewalTalks brokenTalks) {
        RenewalTalks reopened = brokenTalks.reopened();
        int restartedPatience = initialPatienceOf(brokenTalks.prices());
        int patience = Math.min(restartedPatience, reopened.startPatience());
        return reopened.withPatience(patience);
    }

    private void recordTalks(Season season, Subject subject, RenewalTalks talks) {
        SeasonNegotiations negotiations = season.negotiations();
        TalksBook updatedBook = negotiations.talks().with(subject.key(), talks);
        SeasonNegotiations updated = negotiations.withTalks(updatedBook);
        season.recordNegotiations(updated);
    }

    private void forgetTalks(Season season, Subject subject) {
        SeasonNegotiations negotiations = season.negotiations();
        TalksBook updatedBook = negotiations.talks().without(subject.key());
        SeasonNegotiations updated = negotiations.withTalks(updatedBook);
        season.recordNegotiations(updated);
    }

    private record Subject(int index, PlayerKey key, Player player, PlayerContract contract) {
    }
}
