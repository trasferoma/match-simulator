package org.tasktelemetry.matchsimulator.coach.lineup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.config.FormationCatalog;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

final class FallbackStarterPicker {

    private final FormationCatalog catalog;
    private final StarterPicker starterPicker;
    private final RosterRanking ranking;

    public FallbackStarterPicker(FormationCatalog catalog, StarterPicker starterPicker, RosterRanking ranking) {
        this.catalog = catalog;
        this.starterPicker = starterPicker;
        this.ranking = ranking;
    }

    public FallbackStarters pick(List<Player> available, int targetGrade) {
        Formation formation = pickFormationWithFewestOutOfPosition(available, targetGrade);
        List<Player> naturalStarters = starterPicker.pick(available, formation);
        List<Role> vacancies = listVacancies(available, formation);
        List<Player> remaining = withoutPlayers(available, naturalStarters);
        Map<Player, Role> fillers = fillVacancies(vacancies, remaining);
        List<Player> starters = joinInRosterOrder(available, naturalStarters, fillers);
        return new FallbackStarters(formation, starters, fillers);
    }

    private Formation pickFormationWithFewestOutOfPosition(List<Player> available, int targetGrade) {
        Comparator<Formation> fewestOutOfPositionThenClosestGrade = Comparator
                .comparingInt((Formation formation) -> listVacancies(available, formation).size())
                .thenComparingInt(formation -> distanceFromGrade(formation, targetGrade));
        return catalog.formations().stream()
                .sorted(fewestOutOfPositionThenClosestGrade)
                .findFirst()
                .orElseThrow();
    }

    private int distanceFromGrade(Formation formation, int targetGrade) {
        int difference = formation.grade() - targetGrade;
        return Math.abs(difference);
    }

    private List<Role> listVacancies(List<Player> available, Formation formation) {
        List<Role> vacancies = new ArrayList<>();
        for (Role role : Role.values()) {
            int missing = countMissingIn(role, available, formation);
            List<Role> missingRoles = Collections.nCopies(missing, role);
            vacancies.addAll(missingRoles);
        }
        return vacancies;
    }

    private int countMissingIn(Role role, List<Player> available, Formation formation) {
        long naturals = available.stream()
                .filter(player -> player.role() == role)
                .count();
        long shortage = formation.playersIn(role) - naturals;
        return (int) Math.max(0, shortage);
    }

    private Map<Player, Role> fillVacancies(List<Role> vacancies, List<Player> candidates) {
        Map<Player, Role> fillers = new LinkedHashMap<>();
        List<Player> remaining = candidates;
        for (Role vacancy : vacancies) {
            Player filler = bestFillerFor(vacancy, remaining);
            fillers.put(filler, vacancy);
            List<Player> used = List.of(filler);
            remaining = withoutPlayers(remaining, used);
        }
        return fillers;
    }

    private Player bestFillerFor(Role vacancy, List<Player> candidates) {
        if (vacancy == Role.GOALKEEPER) {
            return ranking.bestInGoalFirst(candidates).getFirst();
        }
        List<Player> outfield = ranking.bestFirstOutfield(candidates);
        if (outfield.isEmpty()) {
            return ranking.bestInGoalFirst(candidates).getFirst();
        }
        return outfield.getFirst();
    }

    private List<Player> withoutPlayers(List<Player> players, List<Player> excluded) {
        return players.stream()
                .filter(player -> !excluded.contains(player))
                .toList();
    }

    private List<Player> joinInRosterOrder(List<Player> roster, List<Player> naturalStarters,
            Map<Player, Role> fillers) {
        List<Player> starters = new ArrayList<>(naturalStarters);
        starters.addAll(fillers.keySet());
        return ranking.inRosterOrder(roster, starters);
    }

    record FallbackStarters(Formation formation, List<Player> starters, Map<Player, Role> startingSectors) {
    }
}
