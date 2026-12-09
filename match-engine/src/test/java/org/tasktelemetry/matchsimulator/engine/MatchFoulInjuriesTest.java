package org.tasktelemetry.matchsimulator.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.InjuryConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.event.InjuryOrigin;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class MatchFoulInjuriesTest {

    private static final int MATCHES = 150;
    private static final double LIGHT_FOUL_INJURY = 0.05;
    private static final double HARD_FOUL_INJURY = 0.15;
    private static final double RECKLESS_FOUL_INJURY = 0.30;
    private static final Set<EventType> BETWEEN_A_FOUL_AND_ITS_INJURY = EnumSet.of(EventType.PLAYER_TIRED,
            EventType.PLAYER_RECOVERED, EventType.YELLOW_CARD, EventType.SECOND_YELLOW_CARD, EventType.RED_CARD,
            EventType.SUBSTITUTION, EventType.PLAYER_MOVED);

    private final Team home = TestTeams.team("Home", PlayStyle.BALANCED, 60);
    private final Team away = TestTeams.team("Away", PlayStyle.BALANCED, 60);
    private final List<List<MatchEvent>> matches = playMany(withFoulInjuries(), MATCHES);

    @Test
    void everyInjuryOfFoulOriginFollowsAFoulAndItsCards() {
        List<Integer> foulInjuryIndexes = new ArrayList<>();
        for (List<MatchEvent> events : matches) {
            foulInjuryIndexes.addAll(foulInjuryIndexesOf(events));
        }

        assertThat(foulInjuryIndexes).isNotEmpty();
        for (List<MatchEvent> events : matches) {
            for (int index : foulInjuryIndexesOf(events)) {
                assertThat(foulBefore(events, index)).isPresent();
            }
        }
    }

    @Test
    void theInjuredPlayerOfAFoulInjuryIsTheFouledOneOnTheSideOfTheAttacker() {
        int checked = 0;
        for (List<MatchEvent> events : matches) {
            for (int index : foulInjuryIndexesOf(events)) {
                MatchEvent foul = foulBefore(events, index).orElseThrow();
                MatchEvent injury = events.get(index);
                assertThat(injury.participants().primary()).isEqualTo(foul.participants().secondary());
                assertThat(injury.participants().primarySide()).isEqualTo(foul.participants().secondarySide());
                assertThat(injury.side()).isEqualTo(foul.side());
                assertThat(injury.participants().secondary()).isEmpty();
                checked++;
            }
        }
        assertThat(checked).isPositive();
    }

    @Test
    void theFrequencyOfFoulInjuriesFollowsTheProbabilityOfTheSeverityOfTheFoul() {
        Map<FoulSeverity, Integer> fouls = new EnumMap<>(FoulSeverity.class);
        Map<FoulSeverity, Integer> injuries = new EnumMap<>(FoulSeverity.class);
        for (List<MatchEvent> events : matches) {
            countFouls(events, fouls);
            countFoulInjuries(events, injuries);
        }

        double light = rate(injuries, fouls, FoulSeverity.LIGHT);
        double hard = rate(injuries, fouls, FoulSeverity.HARD);
        double reckless = rate(injuries, fouls, FoulSeverity.RECKLESS);
        assertThat(light).isCloseTo(LIGHT_FOUL_INJURY, within(0.04));
        assertThat(hard).isCloseTo(HARD_FOUL_INJURY, within(0.06));
        assertThat(reckless).isCloseTo(RECKLESS_FOUL_INJURY, within(0.10));
        assertThat(light).isLessThan(hard);
        assertThat(hard).isLessThan(reckless);
    }

    @Test
    void theSameSeedPlaysTheSameMatchWithTheFoulInjuries() {
        EngineConfig config = withFoulInjuries();

        List<MatchEvent> first = play(config, 5L);
        List<MatchEvent> second = play(config, 5L);

        assertThat(first).containsExactlyElementsOf(second);
    }

    @Test
    void aMatchWithoutFoulsHasOnlyInjuriesOfChanceOrigin() {
        EngineConfig base = TestConfigs.withoutFouls(EngineConfig.defaults());
        InjuryConfig frequent = new InjuryConfig(0.01, base.injury().duration());
        EngineConfig config = TestConfigs.withInjury(base, frequent);

        List<MatchEvent> injuries = playMany(config, 40).stream()
                .flatMap(List::stream)
                .filter(event -> event.type() == EventType.INJURY)
                .toList();

        assertThat(injuries).isNotEmpty().allSatisfy(injury ->
                assertThat(((EventDetail.PlayerInjured) injury.detail()).origin()).isEqualTo(InjuryOrigin.CHANCE));
    }

    private List<Integer> foulInjuryIndexesOf(List<MatchEvent> events) {
        List<Integer> indexes = new ArrayList<>();
        for (int index = 0; index < events.size(); index++) {
            if (isFoulInjury(events.get(index))) {
                indexes.add(index);
            }
        }
        return indexes;
    }

    private boolean isFoulInjury(MatchEvent event) {
        return event.type() == EventType.INJURY
                && ((EventDetail.PlayerInjured) event.detail()).origin() == InjuryOrigin.FOUL;
    }

    private Optional<MatchEvent> foulBefore(List<MatchEvent> events, int injuryIndex) {
        int index = injuryIndex - 1;
        while (index >= 0 && BETWEEN_A_FOUL_AND_ITS_INJURY.contains(events.get(index).type())) {
            index--;
        }
        if (index < 0 || events.get(index).type() != EventType.FOUL) {
            return Optional.empty();
        }
        return Optional.of(events.get(index));
    }

    private void countFouls(List<MatchEvent> events, Map<FoulSeverity, Integer> fouls) {
        for (MatchEvent event : events) {
            if (event.type() == EventType.FOUL) {
                fouls.merge(foulSeverityOf(event), 1, Integer::sum);
            }
        }
    }

    private void countFoulInjuries(List<MatchEvent> events, Map<FoulSeverity, Integer> injuries) {
        for (int index : foulInjuryIndexesOf(events)) {
            MatchEvent foul = foulBefore(events, index).orElseThrow();
            injuries.merge(foulSeverityOf(foul), 1, Integer::sum);
        }
    }

    private FoulSeverity foulSeverityOf(MatchEvent foul) {
        return ((EventDetail.Foul) foul.detail()).severity();
    }

    private double rate(Map<FoulSeverity, Integer> injuries, Map<FoulSeverity, Integer> fouls,
            FoulSeverity severity) {
        return injuries.getOrDefault(severity, 0) / (double) fouls.get(severity);
    }

    private EngineConfig withFoulInjuries() {
        EngineConfig base = EngineConfig.defaults();
        InjuryConfig current = base.injury();
        Map<FoulSeverity, Double> foulProbability = new EnumMap<>(FoulSeverity.class);
        foulProbability.put(FoulSeverity.LIGHT, LIGHT_FOUL_INJURY);
        foulProbability.put(FoulSeverity.HARD, HARD_FOUL_INJURY);
        foulProbability.put(FoulSeverity.RECKLESS, RECKLESS_FOUL_INJURY);
        InjuryConfig injury = new InjuryConfig(current.probabilityPerAction(), current.duration(),
                current.lightShare(), current.mediumShare(), current.neutralStamina(), current.staminaSlope(),
                foulProbability);
        return TestConfigs.withInjury(base, injury);
    }

    private List<List<MatchEvent>> playMany(EngineConfig config, int count) {
        List<List<MatchEvent>> played = new ArrayList<>();
        for (long seed = 1; seed <= count; seed++) {
            played.add(play(config, seed));
        }
        return played;
    }

    private List<MatchEvent> play(EngineConfig config, long seed) {
        Match match = new MatchEngine(config).start(home, away, seed);
        while (!match.isFinished()) {
            match.step();
        }
        return match.events();
    }
}
