package org.tasktelemetry.matchsimulator.league.academy;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementRequest;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitsProfile;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class AcademyCandidateGenerator {

    private static final String ACADEMY_STREAM = "academy";
    private static final double PERCENT_SCALE = 100.0;

    private final AcademyProfile profile;
    private final RosterLimitsProfile rosterProfile;
    private final ReplacementPlayerGenerator youngsters;

    public AcademyCandidateGenerator(
            AcademyProfile profile, RosterLimitsProfile rosterProfile, ReplacementPlayerGenerator youngsters) {
        this.profile = Objects.requireNonNull(profile, "academy profile must not be null");
        this.rosterProfile = Objects.requireNonNull(rosterProfile, "roster limits profile must not be null");
        this.youngsters = Objects.requireNonNull(youngsters, "youngster generator must not be null");
    }

    public List<Player> candidatesFor(
            String teamName, double seriesLevel, Collection<String> unavailableNames, long teamSeed) {
        Set<String> namesInUse = new LinkedHashSet<>(unavailableNames);
        List<Player> candidates = new ArrayList<>();
        for (int index = 0; index < profile.candidateCount(); index++) {
            long candidateSeed = SeedMixer.mix(teamSeed, index);
            Player candidate = generateCandidate(teamName, seriesLevel, namesInUse, candidateSeed);
            namesInUse.add(candidate.name());
            candidates.add(candidate);
        }
        return List.copyOf(candidates);
    }

    private Player generateCandidate(String teamName, double seriesLevel, Set<String> namesInUse, long candidateSeed) {
        MatchRandom random = createRandom(candidateSeed);
        int age = drawAge(random);
        Role role = drawRole(random);
        int strength = drawStrength(random, seriesLevel);
        ReplacementRequest request = new ReplacementRequest(teamName, candidateSeed);
        return youngsters.youngsterAt(role, age, strength, namesInUse, request);
    }

    private MatchRandom createRandom(long candidateSeed) {
        long streamId = SeedMixer.ofText(ACADEMY_STREAM);
        long streamSeed = SeedMixer.mix(candidateSeed, streamId);
        return new MatchRandom(streamSeed);
    }

    private int drawAge(MatchRandom random) {
        int minimumAge = profile.minimumAge();
        int maximumAge = profile.maximumAge();
        return random.nextIntInclusive(minimumAge, maximumAge);
    }

    private Role drawRole(MatchRandom random) {
        int totalWeight = rosterProfile.targetByRole().values().stream()
                .mapToInt(Integer::intValue)
                .sum();
        int remainingWeight = random.nextIntInclusive(1, totalWeight);
        for (Role role : Role.values()) {
            remainingWeight -= rosterProfile.targetByRole().get(role);
            if (remainingWeight <= 0) {
                return role;
            }
        }
        throw new IllegalStateException("role weights exhausted before the drawn value");
    }

    private int drawStrength(MatchRandom random, double seriesLevel) {
        int firstSpread = drawLevelSpread(random);
        int secondSpread = drawLevelSpread(random);
        int talentBonus = drawTalentBonus(random);
        double target = seriesLevel - profile.levelGap() + firstSpread + secondSpread + talentBonus;
        return (int) Math.round(target);
    }

    private int drawLevelSpread(MatchRandom random) {
        int spread = profile.levelSpread();
        return random.nextIntInclusive(-spread, spread);
    }

    private int drawTalentBonus(MatchRandom random) {
        double talentProbability = profile.talentPercent() / PERCENT_SCALE;
        boolean isTalent = random.occurs(talentProbability);
        return isTalent ? profile.talentBonus() : 0;
    }
}
