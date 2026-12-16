package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

public final class AttachmentMeter {

    private static final int FULL_PERCENT = 100;
    private static final int NO_PERCENT = 0;

    private final AttachmentProfile profile;
    private final PlayerValuer valuer;

    private AttachmentMeter(AttachmentProfile profile, PlayerValuer valuer) {
        this.profile = Objects.requireNonNull(profile, "attachment profile must not be null");
        this.valuer = Objects.requireNonNull(valuer, "player valuer must not be null");
    }

    public static AttachmentMeter of(AttachmentProfile profile, PlayerValuer valuer) {
        return new AttachmentMeter(profile, valuer);
    }

    public AttachmentBook measure(RatingLedger ratings, MissedRoundsLedger missed, int closedRounds,
            LeagueTeam newUserTeam, ContractBook nextContracts) {
        Objects.requireNonNull(ratings, "ratings must not be null");
        Objects.requireNonNull(missed, "missed rounds must not be null");
        Objects.requireNonNull(newUserTeam, "new user team must not be null");
        Objects.requireNonNull(nextContracts, "next contracts must not be null");
        List<Player> newRoster = newUserTeam.squad().players();
        double rosterMeanLevel = meanLevelOf(newRoster);
        Map<PlayerId, Attachment> entries = new LinkedHashMap<>();
        for (Player player : newRoster) {
            PlayerId id = newUserTeam.idOf(player.name());
            Optional<Integer> playedPercent = playedPercentOf(id, ratings, missed, closedRounds, nextContracts);
            if (playedPercent.isEmpty()) {
                continue;
            }
            int levelGapPercent = levelGapPercentOf(player, rosterMeanLevel);
            int playedPercentValue = playedPercent.get();
            Attachment attachment = new Attachment(playedPercentValue, levelGapPercent);
            entries.put(id, attachment);
        }
        return AttachmentBook.of(entries);
    }

    private Optional<Integer> playedPercentOf(PlayerId id, RatingLedger ratings, MissedRoundsLedger missed,
            int closedRounds, ContractBook nextContracts) {
        if (!hasExpiringContract(id, nextContracts)) {
            return Optional.empty();
        }
        Optional<SeasonPerformance> performance = ratings.performanceOf(id);
        int availableRounds = closedRounds - missed.roundsMissedBy(id);
        if (performance.isEmpty() || availableRounds <= 0) {
            return Optional.empty();
        }
        int minutesPlayed = performance.get().minutes();
        long availableMinutes = (long) availableRounds * profile.minutesPerRound();
        double rawPercent = (double) FULL_PERCENT * minutesPlayed / availableMinutes;
        long percent = Math.round(rawPercent);
        long atMostFull = Math.min(FULL_PERCENT, percent);
        long limited = Math.max(NO_PERCENT, atMostFull);
        return Optional.of((int) limited);
    }

    private boolean hasExpiringContract(PlayerId id, ContractBook contracts) {
        Optional<PlayerContract> contract = contracts.contractOf(id);
        return contract.isPresent() && contract.get().isExpiring();
    }

    private double meanLevelOf(List<Player> roster) {
        return roster.stream()
                .mapToDouble(valuer::levelFractionOf)
                .average()
                .orElse(NO_PERCENT);
    }

    private int levelGapPercentOf(Player player, double rosterMeanLevel) {
        double playerLevel = valuer.levelFractionOf(player);
        double gap = playerLevel - rosterMeanLevel;
        return (int) Math.round(gap * FULL_PERCENT);
    }
}
