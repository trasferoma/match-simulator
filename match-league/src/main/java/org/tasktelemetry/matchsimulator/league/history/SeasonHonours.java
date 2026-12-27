package org.tasktelemetry.matchsimulator.league.history;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;

public record SeasonHonours(List<GroupTable> tables, Optional<String> cupWinner,
        Map<String, CupSummary> cupResults) {

    private static final List<GroupTable> NO_TABLES = List.of();
    private static final Optional<String> NO_CUP_WINNER = Optional.empty();
    private static final Map<String, CupSummary> NO_CUP_RESULTS = Collections.emptySortedMap();
    private static final CupSummary WON_CUP = new CupSummary(CupResultKind.WINNER, 0, 0);
    private static final SeasonHonours NONE = new SeasonHonours(NO_TABLES, NO_CUP_WINNER);

    public SeasonHonours {
        Objects.requireNonNull(tables, "honours tables must not be null");
        Objects.requireNonNull(cupWinner, "honours cup winner must not be null");
        Objects.requireNonNull(cupResults, "honours cup results must not be null");
        tables = List.copyOf(tables);
        cupResults = Collections.unmodifiableSortedMap(new TreeMap<>(cupResults));
    }

    public SeasonHonours(List<GroupTable> tables, Optional<String> cupWinner) {
        this(tables, cupWinner, NO_CUP_RESULTS);
    }

    public static SeasonHonours none() {
        return NONE;
    }

    public Optional<CupSummary> cupResultOf(String teamName) {
        CupSummary archived = cupResults.get(teamName);
        return Optional.ofNullable(archived)
                .or(() -> winningResultOf(teamName));
    }

    private Optional<CupSummary> winningResultOf(String teamName) {
        return cupWinner.filter(teamName::equals)
                .map(winner -> WON_CUP);
    }
}
