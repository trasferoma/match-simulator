package org.tasktelemetry.matchsimulator.league.save;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.Attachment;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationPhase;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationProfile;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalPrices;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalTalks;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TermPrice;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.AttachmentEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.MissedRoundsEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.MotiveEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.NegotiationEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TalksEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TermEntry;

final class NegotiationDocumentMapper {

    private static final String NEGOTIATION_FIELD = "negotiation";
    private static final String TALKS_FIELD = NEGOTIATION_FIELD + ".talks";
    private static final String ATTACHMENTS_FIELD = NEGOTIATION_FIELD + ".attachments";
    private static final String MISSED_ROUNDS_FIELD = NEGOTIATION_FIELD + ".missedRounds";

    private final SaveFileErrors errors;
    private final int mostBreaksOfClosedTalks = NegotiationProfile.defaults().reopening().maxBreaks() + 1;

    NegotiationDocumentMapper(SaveFileErrors errors) {
        this.errors = Objects.requireNonNull(errors, "save file errors must not be null");
    }

    NegotiationEntry toEntry(Season season) {
        if (!season.economy().isOpen()) {
            return null;
        }
        SeasonNegotiations negotiations = season.negotiations();
        PlayerKeyMapper keys = new PlayerKeyMapper(season.league());
        List<TalksEntry> talks = toTalksEntries(negotiations.talks(), keys);
        List<AttachmentEntry> attachments = toAttachmentEntries(negotiations.attachments(), keys);
        List<MissedRoundsEntry> missedRounds = toMissedRoundsEntries(season.missedRounds(), keys);
        return new NegotiationEntry(talks, attachments, missedRounds);
    }

    void restore(SeasonDocument document, Season season) {
        NegotiationEntry entry = document.negotiation();
        if (entry == null) {
            return;
        }
        requireFormatWithNegotiation(document.formatVersion());
        League league = season.league();
        SeasonNegotiations negotiations = toNegotiations(entry, league);
        MissedRoundsLedger missedRounds = toMissedRounds(entry, league);
        accept(NEGOTIATION_FIELD, season::recordNegotiations, negotiations);
        accept(MISSED_ROUNDS_FIELD, season::recordMissedRounds, missedRounds);
    }

    private List<TalksEntry> toTalksEntries(TalksBook book, PlayerKeyMapper keys) {
        return keys.entriesInSavedOrder(book.entries()).stream()
                .map(this::toTalksEntry)
                .toList();
    }

    private TalksEntry toTalksEntry(Map.Entry<PlayerKey, RenewalTalks> held) {
        PlayerKey key = held.getKey();
        RenewalTalks talks = held.getValue();
        RenewalPrices prices = talks.prices();
        String phase = talks.phase().name();
        List<MotiveEntry> motives = prices.motives().stream()
                .map(this::toMotiveEntry)
                .toList();
        List<TermEntry> terms = prices.terms().stream()
                .map(this::toTermEntry)
                .toList();
        return new TalksEntry(key.teamName(), key.playerName(), phase, prices.preferredYears(), motives, terms,
                talks.remainingGapPermille(), talks.patience(), talks.startPatience(), talks.breaks(),
                talks.reopenAfterRounds(), talks.lastYears());
    }

    private MotiveEntry toMotiveEntry(DemandMotive motive) {
        String reason = motive.reason().name();
        return new MotiveEntry(reason, motive.percent());
    }

    private TermEntry toTermEntry(TermPrice term) {
        return new TermEntry(term.years(), term.minimumThousands(), term.openingRequestThousands());
    }

    private List<AttachmentEntry> toAttachmentEntries(AttachmentBook book, PlayerKeyMapper keys) {
        return keys.entriesInSavedOrder(book.entries()).stream()
                .map(this::toAttachmentEntry)
                .toList();
    }

    private AttachmentEntry toAttachmentEntry(Map.Entry<PlayerKey, Attachment> held) {
        PlayerKey key = held.getKey();
        Attachment attachment = held.getValue();
        return new AttachmentEntry(key.teamName(), key.playerName(), attachment.playedPercent(),
                attachment.levelGapPercent());
    }

    private List<MissedRoundsEntry> toMissedRoundsEntries(MissedRoundsLedger ledger, PlayerKeyMapper keys) {
        return keys.entriesInSavedOrder(ledger.entries()).stream()
                .map(this::toMissedRoundsEntry)
                .toList();
    }

    private MissedRoundsEntry toMissedRoundsEntry(Map.Entry<PlayerKey, Integer> held) {
        PlayerKey key = held.getKey();
        return new MissedRoundsEntry(key.teamName(), key.playerName(), held.getValue());
    }

    private void requireFormatWithNegotiation(int formatVersion) {
        if (formatVersion < SeasonDocument.FIRST_VERSION_WITH_NEGOTIATION) {
            String detail = "the field is not part of format " + formatVersion + ", it starts from format "
                    + SeasonDocument.FIRST_VERSION_WITH_NEGOTIATION;
            throw errors.inconsistent(NEGOTIATION_FIELD, detail);
        }
    }

    private SeasonNegotiations toNegotiations(NegotiationEntry entry, League league) {
        TalksBook talks = toTalksBook(entry, league);
        AttachmentBook attachments = toAttachmentBook(entry, league);
        return new SeasonNegotiations(talks, attachments);
    }

    private TalksBook toTalksBook(NegotiationEntry entry, League league) {
        List<TalksEntry> talksEntries = requirePresent(entry.talks(), TALKS_FIELD);
        List<Map.Entry<PlayerKey, RenewalTalks>> talks = translateEach(talksEntries, TALKS_FIELD, this::toTalks);
        Map<PlayerKey, RenewalTalks> onePerPlayer = collectOnePerPlayer(talks, TALKS_FIELD, "talks");
        Map<PlayerId, RenewalTalks> byId = rosterIdsOf(onePerPlayer, TALKS_FIELD, league);
        return TalksBook.of(byId);
    }

    private AttachmentBook toAttachmentBook(NegotiationEntry entry, League league) {
        List<AttachmentEntry> attachmentEntries = requirePresent(entry.attachments(), ATTACHMENTS_FIELD);
        List<Map.Entry<PlayerKey, Attachment>> attachments = translateEach(attachmentEntries, ATTACHMENTS_FIELD,
                this::toAttachment);
        Map<PlayerKey, Attachment> onePerPlayer = collectOnePerPlayer(attachments, ATTACHMENTS_FIELD,
                "attachment");
        Map<PlayerId, Attachment> byId = rosterIdsOf(onePerPlayer, ATTACHMENTS_FIELD, league);
        return AttachmentBook.of(byId);
    }

    private MissedRoundsLedger toMissedRounds(NegotiationEntry entry, League league) {
        List<MissedRoundsEntry> missedEntries = requirePresent(entry.missedRounds(), MISSED_ROUNDS_FIELD);
        List<Map.Entry<PlayerKey, Integer>> missed = translateEach(missedEntries, MISSED_ROUNDS_FIELD,
                this::toMissedRoundsOfPlayer);
        Map<PlayerKey, Integer> onePerPlayer = collectOnePerPlayer(missed, MISSED_ROUNDS_FIELD, "missed rounds");
        Map<PlayerId, Integer> byId = rosterIdsOf(onePerPlayer, MISSED_ROUNDS_FIELD, league);
        return construct(MISSED_ROUNDS_FIELD, () -> MissedRoundsLedger.of(byId));
    }

    private Map.Entry<PlayerKey, RenewalTalks> toTalks(TalksEntry entry, String field) {
        PlayerKey key = toPlayerKey(entry.team(), entry.player(), field);
        String phaseText = requireMember(entry.phase(), field, "phase");
        NegotiationPhase phase = toEnum(NegotiationPhase.class, phaseText, field + ".phase");
        RenewalPrices prices = toPrices(entry, field);
        Integer remainingGap = requireMember(entry.remainingGapPermille(), field, "remainingGapPermille");
        Integer patience = requireMember(entry.patience(), field, "patience");
        Integer startPatience = requireMember(entry.startPatience(), field, "startPatience");
        Integer breaks = requireMember(entry.breaks(), field, "breaks");
        Integer reopenAfterRounds = requireMember(entry.reopenAfterRounds(), field, "reopenAfterRounds");
        Integer lastYears = requireMember(entry.lastYears(), field, "lastYears");
        RenewalTalks talks = construct(field, () -> new RenewalTalks(phase, prices, remainingGap, patience,
                startPatience, breaks, reopenAfterRounds, lastYears));
        requireTalksWithinTheProfile(talks, field);
        return Map.entry(key, talks);
    }

    private void requireTalksWithinTheProfile(RenewalTalks talks, String field) {
        if (talks.isOpen() && talks.patience() <= 0) {
            String detail = "open talks must have a positive patience, found " + talks.patience();
            throw errors.inconsistent(field + ".patience", detail);
        }
        if (talks.breaks() > mostBreaksOfClosedTalks) {
            String detail = "talks can break at most " + mostBreaksOfClosedTalks + " times, found "
                    + talks.breaks();
            throw errors.inconsistent(field + ".breaks", detail);
        }
    }

    private RenewalPrices toPrices(TalksEntry entry, String field) {
        Integer preferredYears = requireMember(entry.preferredYears(), field, "preferredYears");
        String motivesField = field + ".motives";
        List<MotiveEntry> motiveEntries = requirePresent(entry.motives(), motivesField);
        List<DemandMotive> motives = translateEach(motiveEntries, motivesField, this::toMotive);
        String termsField = field + ".terms";
        List<TermEntry> termEntries = requirePresent(entry.terms(), termsField);
        List<TermPrice> terms = translateEach(termEntries, termsField, this::toTerm);
        return construct(field, () -> new RenewalPrices(preferredYears, motives, terms));
    }

    private DemandMotive toMotive(MotiveEntry entry, String field) {
        String reasonText = requireMember(entry.reason(), field, "reason");
        DemandReason reason = toEnum(DemandReason.class, reasonText, field + ".reason");
        Integer percent = requireMember(entry.percent(), field, "percent");
        return construct(field, () -> new DemandMotive(reason, percent));
    }

    private TermPrice toTerm(TermEntry entry, String field) {
        Integer years = requireMember(entry.years(), field, "years");
        Integer minimum = requireMember(entry.minimumThousands(), field, "minimumThousands");
        Integer opening = requireMember(entry.openingRequestThousands(), field, "openingRequestThousands");
        return construct(field, () -> new TermPrice(years, minimum, opening));
    }

    private Map.Entry<PlayerKey, Attachment> toAttachment(AttachmentEntry entry, String field) {
        PlayerKey key = toPlayerKey(entry.team(), entry.player(), field);
        Integer playedPercent = requireMember(entry.playedPercent(), field, "playedPercent");
        Integer levelGapPercent = requireMember(entry.levelGapPercent(), field, "levelGapPercent");
        Attachment attachment = construct(field, () -> new Attachment(playedPercent, levelGapPercent));
        return Map.entry(key, attachment);
    }

    private Map.Entry<PlayerKey, Integer> toMissedRoundsOfPlayer(MissedRoundsEntry entry, String field) {
        PlayerKey key = toPlayerKey(entry.team(), entry.player(), field);
        Integer rounds = requireMember(entry.rounds(), field, "rounds");
        return Map.entry(key, rounds);
    }

    private PlayerKey toPlayerKey(String teamValue, String playerValue, String field) {
        String team = requireMember(teamValue, field, "team");
        String player = requireMember(playerValue, field, "player");
        return construct(field, () -> new PlayerKey(team, player));
    }

    private <V> Map<PlayerId, V> rosterIdsOf(Map<PlayerKey, V> entries, String field, League league) {
        Map<PlayerId, V> byId = new LinkedHashMap<>();
        for (Map.Entry<PlayerKey, V> entry : entries.entrySet()) {
            PlayerKey key = entry.getKey();
            PlayerId id = construct(field, () -> league.idOf(key.teamName(), key.playerName()));
            byId.put(id, entry.getValue());
        }
        return byId;
    }

    private <V> Map<PlayerKey, V> collectOnePerPlayer(List<Map.Entry<PlayerKey, V>> entries, String field,
            String kind) {
        Map<PlayerKey, V> collected = new LinkedHashMap<>();
        for (Map.Entry<PlayerKey, V> entry : entries) {
            requireNotCollectedYet(collected, entry.getKey(), field, kind);
            collected.put(entry.getKey(), entry.getValue());
        }
        return collected;
    }

    private void requireNotCollectedYet(Map<PlayerKey, ?> collected, PlayerKey key, String field, String kind) {
        if (collected.containsKey(key)) {
            String detail = "more than one " + kind + " for " + key.playerName() + " of " + key.teamName();
            throw errors.inconsistent(field, detail);
        }
    }

    private <E extends Enum<E>> E toEnum(Class<E> type, String text, String field) {
        return construct(field, () -> Enum.valueOf(type, text));
    }

    private <E, T> List<T> translateEach(List<E> entries, String listField, BiFunction<E, String, T> translation) {
        List<T> translated = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = listField + "[" + index + "]";
            E listed = entries.get(index);
            E entry = requirePresent(listed, field);
            T element = translation.apply(entry, field);
            translated.add(element);
        }
        return translated;
    }

    private <T> void accept(String location, Consumer<T> recording, T value) {
        try {
            recording.accept(value);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(location, exception);
        }
    }

    private <T> T construct(String location, Supplier<T> construction) {
        try {
            return construction.get();
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(location, exception);
        }
    }

    private <T> T requireMember(T value, String field, String member) {
        return requirePresent(value, field + "." + member);
    }

    private <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw errors.missingField(field);
        }
        return value;
    }
}
