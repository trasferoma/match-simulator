package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;

public final class CupBracketArranger {

    public List<List<CupTie>> arrange(List<CupTurnResult> turns) {
        int lastIndex = turns.size() - 1;
        List<CupTie> tiesOfTheLastTurn = turns.get(lastIndex).ties();
        Deque<List<CupTie>> arranged = new ArrayDeque<>();
        arranged.addFirst(tiesOfTheLastTurn);
        for (int index = lastIndex - 1; index >= 0; index--) {
            List<CupTie> laterTies = arranged.getFirst();
            List<CupTie> earlierTies = turns.get(index).ties();
            List<CupTie> feeders = arrangeFeeders(earlierTies, laterTies);
            arranged.addFirst(feeders);
        }
        return List.copyOf(arranged);
    }

    private List<CupTie> arrangeFeeders(List<CupTie> earlierTies, List<CupTie> laterTies) {
        return laterTies.stream()
                .flatMap(later -> feedersOf(later, earlierTies).stream())
                .toList();
    }

    private List<CupTie> feedersOf(CupTie later, List<CupTie> earlierTies) {
        CupTie homeFeeder = tieWonBy(later.home(), earlierTies);
        CupTie awayFeeder = tieWonBy(later.away(), earlierTies);
        return List.of(homeFeeder, awayFeeder);
    }

    private CupTie tieWonBy(String team, List<CupTie> ties) {
        return ties.stream()
                .filter(tie -> tie.winner().equals(team))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no tie of the earlier turn was won by " + team));
    }
}
