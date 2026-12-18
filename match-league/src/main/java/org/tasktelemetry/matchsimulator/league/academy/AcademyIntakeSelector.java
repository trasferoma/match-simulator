package org.tasktelemetry.matchsimulator.league.academy;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.generation.PlayerStrengthMeter;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitsProfile;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class AcademyIntakeSelector {

    private final SeriesLevelMeter levelMeter;
    private final AcademyCandidateGenerator candidateGenerator;
    private final AcademyAdmissionRule admissionRule;
    private final RosterLimitRule rosterRule;

    private AcademyIntakeSelector(
            SeriesLevelMeter levelMeter,
            AcademyCandidateGenerator candidateGenerator,
            AcademyAdmissionRule admissionRule,
            RosterLimitRule rosterRule) {
        this.levelMeter = levelMeter;
        this.candidateGenerator = candidateGenerator;
        this.admissionRule = admissionRule;
        this.rosterRule = rosterRule;
    }

    public static AcademyIntakeSelector standard() {
        AcademyProfile profile = AcademyProfile.defaults();
        return standard(profile);
    }

    public static AcademyIntakeSelector standard(AcademyProfile profile) {
        RosterLimitsProfile rosterProfile = MarketProfile.defaults().roster();
        ReplacementPlayerGenerator youngsters = ReplacementPlayerGenerator.standard();
        return using(profile, rosterProfile, youngsters);
    }

    public static AcademyIntakeSelector using(
            AcademyProfile profile, RosterLimitsProfile rosterProfile, ReplacementPlayerGenerator youngsters) {
        PlayerStrengthMeter strengthMeter = PlayerStrengthMeter.standard();
        SeriesLevelMeter levelMeter = new SeriesLevelMeter(strengthMeter);
        AcademyCandidateGenerator candidateGenerator =
                new AcademyCandidateGenerator(profile, rosterProfile, youngsters);
        AcademyAdmissionRule admissionRule = new AcademyAdmissionRule(profile, strengthMeter);
        RosterLimitRule rosterRule = RosterLimitRule.of(rosterProfile);
        return new AcademyIntakeSelector(levelMeter, candidateGenerator, admissionRule, rosterRule);
    }

    public AcademyIntakes intakesOf(League league, Collection<String> takenNames, long seed) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(takenNames, "taken names must not be null");
        Map<String, Double> levelByDivision = levelMeter.levelsOf(league);
        Set<String> unavailableNames = new LinkedHashSet<>(takenNames);
        Map<String, List<Player>> admittedByTeam = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            Map<String, List<Player>> admittedInGroup =
                    admitInGroup(group, levelByDivision, unavailableNames, seed);
            admittedByTeam.putAll(admittedInGroup);
        }
        return new AcademyIntakes(admittedByTeam);
    }

    private Map<String, List<Player>> admitInGroup(
            LeagueGroup group, Map<String, Double> levelByDivision, Set<String> unavailableNames, long seed) {
        Map<String, List<Player>> admittedByTeam = new LinkedHashMap<>();
        if (!levelByDivision.containsKey(group.division())) {
            return admittedByTeam;
        }
        double seriesLevel = levelByDivision.get(group.division());
        for (LeagueTeam team : group.teams()) {
            List<Player> admitted = admitInTeam(team, seriesLevel, unavailableNames, seed);
            if (!admitted.isEmpty()) {
                admittedByTeam.put(team.name(), admitted);
                reserveNamesOf(admitted, unavailableNames);
            }
        }
        return admittedByTeam;
    }

    private List<Player> admitInTeam(LeagueTeam team, double seriesLevel, Set<String> unavailableNames, long seed) {
        int placesLeft = rosterRule.placesLeft(team.squad());
        if (placesLeft == 0) {
            return List.of();
        }
        String teamName = team.name();
        long teamNameSeed = SeedMixer.ofText(teamName);
        long teamSeed = SeedMixer.mix(seed, teamNameSeed);
        List<Player> candidates =
                candidateGenerator.candidatesFor(teamName, seriesLevel, unavailableNames, teamSeed);
        return admissionRule.admit(candidates, seriesLevel, placesLeft);
    }

    private void reserveNamesOf(List<Player> admitted, Set<String> unavailableNames) {
        for (Player player : admitted) {
            unavailableNames.add(player.name());
        }
    }
}
