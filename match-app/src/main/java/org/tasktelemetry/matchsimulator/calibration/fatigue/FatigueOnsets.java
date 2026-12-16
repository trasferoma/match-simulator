package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.tasktelemetry.matchsimulator.coach.reading.PlayedTime;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

final class FatigueOnsets {

    private final Map<MatchSide, Map<Player, Double>> firstTired = emptyBySide();
    private final Map<MatchSide, Map<Player, Double>> firstExhausted = emptyBySide();

    static FatigueOnsets from(List<MatchEvent> events) {
        FatigueOnsets onsets = new FatigueOnsets();
        for (MatchEvent event : events) {
            onsets.register(event);
        }
        return onsets;
    }

    Map<Player, Double> firstTiredOf(MatchSide side) {
        return firstTired.get(side);
    }

    Map<Player, Double> firstExhaustedOf(MatchSide side) {
        return firstExhausted.get(side);
    }

    private void register(MatchEvent event) {
        if (event.type() != EventType.PLAYER_TIRED) {
            return;
        }
        Player player = playerOf(event);
        FatigueBand band = bandOf(event);
        if (player.role() == Role.GOALKEEPER || band == FatigueBand.FRESH) {
            return;
        }
        double minute = minuteOf(event);
        MatchSide side = event.side();
        firstTired.get(side).putIfAbsent(player, minute);
        if (band == FatigueBand.EXHAUSTED) {
            firstExhausted.get(side).putIfAbsent(player, minute);
        }
    }

    private Player playerOf(MatchEvent event) {
        return event.participants().primary()
                .orElseThrow(() -> new IllegalStateException(event.type() + " event without a primary player"));
    }

    private FatigueBand bandOf(MatchEvent event) {
        if (event.detail() instanceof EventDetail.Fatigue fatigue) {
            return fatigue.band();
        }
        throw new IllegalStateException(event.type() + " event without the detail of a fatigue band");
    }

    private double minuteOf(MatchEvent event) {
        MatchTime time = event.time();
        PlayedTime playedTime = PlayedTime.at(time);
        return (double) playedTime.seconds() / MatchPeriod.SECONDS_PER_MINUTE;
    }

    private static Map<MatchSide, Map<Player, Double>> emptyBySide() {
        Map<MatchSide, Map<Player, Double>> bySide = new EnumMap<>(MatchSide.class);
        for (MatchSide side : MatchSide.values()) {
            Map<Player, Double> noOnsets = new LinkedHashMap<>();
            bySide.put(side, noOnsets);
        }
        return bySide;
    }
}
