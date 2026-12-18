package org.tasktelemetry.matchsimulator.league.generation;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalogReader;
import org.tasktelemetry.matchsimulator.league.generation.names.NameSelector;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class ReplacementPlayerGenerator {

    private static final String REPLACEMENT_STREAM = "replacement";
    private static final long UNUSED_SELECTOR_SEED = 0L;
    private static final int NO_LEVEL_SHIFT = 0;

    private final ReplacementProfile profile;
    private final RoleProfiles profiles;
    private final PlayerStrengthMeter strengthMeter;
    private final DevelopmentTraitsGenerator traitsGenerator;
    private final NameSelector names;

    public ReplacementPlayerGenerator(
            ReplacementProfile profile,
            RoleProfiles profiles,
            DevelopmentTraitsGenerator traitsGenerator,
            NameSelector names) {
        this.profile = Objects.requireNonNull(profile, "replacement profile must not be null");
        this.profiles = Objects.requireNonNull(profiles, "role profiles must not be null");
        this.strengthMeter = new PlayerStrengthMeter(this.profiles);
        this.traitsGenerator = Objects.requireNonNull(traitsGenerator, "traits generator must not be null");
        this.names = Objects.requireNonNull(names, "name selector must not be null");
    }

    public static ReplacementPlayerGenerator standard() {
        ReplacementProfile profile = ReplacementProfile.defaults();
        RoleProfiles roleProfiles = RoleProfiles.defaults();
        DevelopmentTraitsGenerator traitsGenerator = DevelopmentTraitsGenerator.standard();
        NameCatalog catalog = NameCatalogReader.standard().read();
        MatchRandom unusedRandom = new MatchRandom(UNUSED_SELECTOR_SEED);
        NameSelector selector = new NameSelector(catalog, unusedRandom);
        return new ReplacementPlayerGenerator(profile, roleProfiles, traitsGenerator, selector);
    }

    public Player replace(
            Player retired, List<Player> remaining, Collection<String> replacementNames, ReplacementRequest request) {
        Objects.requireNonNull(retired, "retired player must not be null");
        Objects.requireNonNull(remaining, "remaining players must not be null");
        Objects.requireNonNull(replacementNames, "replacement names must not be null");
        Objects.requireNonNull(request, "request must not be null");
        Set<String> takenNames = collectTakenNames(retired, remaining, replacementNames);
        return generateYoungster(retired.role(), remaining, takenNames, request);
    }

    public Player replaceRole(
            Role role, List<Player> survivors, Collection<String> takenNames, ReplacementRequest request) {
        Objects.requireNonNull(role, "role must not be null");
        Objects.requireNonNull(survivors, "survivors must not be null");
        Objects.requireNonNull(takenNames, "taken names must not be null");
        Objects.requireNonNull(request, "request must not be null");
        Set<String> unavailableNames = collectUnavailableNames(survivors, takenNames);
        return generateYoungster(role, survivors, unavailableNames, request);
    }

    public Player youngsterAt(
            Role role, int age, int strength, Collection<String> takenNames, ReplacementRequest request) {
        Objects.requireNonNull(role, "role must not be null");
        Objects.requireNonNull(takenNames, "taken names must not be null");
        Objects.requireNonNull(request, "request must not be null");
        MatchRandom random = createRandom(request.seed());
        Set<String> unavailableNames = new LinkedHashSet<>(takenNames);
        String name = drawFreeName(random, unavailableNames);
        PlayerAttributes attributes = generateAttributes(role, strength, NO_LEVEL_SHIFT, random);
        DevelopmentTraits traits = generateTraits(request, name);
        return new Player(name, role, age, attributes, traits);
    }

    private Player generateYoungster(
            Role role, List<Player> remaining, Set<String> takenNames, ReplacementRequest request) {
        MatchRandom random = createRandom(request.seed());
        String name = drawFreeName(random, takenNames);
        int age = drawAge(random);
        int strength = estimateStrength(remaining);
        int levelShift = calculateLevelShift(remaining, age);
        PlayerAttributes attributes = generateAttributes(role, strength, levelShift, random);
        DevelopmentTraits traits = generateTraits(request, name);
        return new Player(name, role, age, attributes, traits);
    }

    private String drawFreeName(MatchRandom random, Set<String> takenNames) {
        return names.freeNameFor(random, takenNames);
    }

    private int drawAge(MatchRandom random) {
        return random.nextIntInclusive(profile.minimumAge(), profile.maximumAge());
    }

    private DevelopmentTraits generateTraits(ReplacementRequest request, String name) {
        return traitsGenerator.traitsFor(request.seed(), request.teamName(), name);
    }

    private MatchRandom createRandom(long seed) {
        long streamId = SeedMixer.ofText(REPLACEMENT_STREAM);
        long streamSeed = SeedMixer.mix(seed, streamId);
        return new MatchRandom(streamSeed);
    }

    private Set<String> collectTakenNames(
            Player retired, List<Player> remaining, Collection<String> replacementNames) {
        Set<String> takenNames = new LinkedHashSet<>(replacementNames);
        takenNames.add(retired.name());
        remaining.forEach(player -> takenNames.add(player.name()));
        return takenNames;
    }

    private Set<String> collectUnavailableNames(List<Player> survivors, Collection<String> takenNames) {
        Set<String> unavailableNames = new LinkedHashSet<>(takenNames);
        survivors.forEach(player -> unavailableNames.add(player.name()));
        return unavailableNames;
    }

    private int estimateStrength(List<Player> remaining) {
        if (remaining.isEmpty()) {
            return profile.fallbackStrength();
        }
        long residualSum = remaining.stream()
                .mapToLong(strengthMeter::residualSumOf)
                .sum();
        long valueCount = (long) remaining.size() * PlayerStrengthMeter.ATTRIBUTES_PER_PLAYER;
        double meanStrength = (double) residualSum / valueCount;
        return (int) Math.round(meanStrength);
    }

    private int calculateLevelShift(List<Player> remaining, int age) {
        int ageShift = calculateAgeShift(remaining, age);
        return ageShift - profile.levelDiscount();
    }

    private int calculateAgeShift(List<Player> remaining, int age) {
        AgeProfile ageProfile = profile.ageProfile();
        double meanPenalty = meanPenaltyOf(remaining);
        int penalty = ageProfile.penaltyOf(age);
        return (int) Math.round(meanPenalty - penalty);
    }

    private double meanPenaltyOf(List<Player> remaining) {
        AgeProfile ageProfile = profile.ageProfile();
        IntStream ages = agesForMeanPenalty(remaining, ageProfile);
        return ages
                .map(ageProfile::penaltyOf)
                .average()
                .orElseThrow();
    }

    private IntStream agesForMeanPenalty(List<Player> remaining, AgeProfile ageProfile) {
        if (remaining.isEmpty()) {
            return IntStream.rangeClosed(ageProfile.minimumAge(), ageProfile.maximumAge());
        }
        return remaining.stream()
                .mapToInt(Player::age);
    }

    private PlayerAttributes generateAttributes(Role role, int strength, int levelShift, MatchRandom random) {
        AttributeOffsets offsets = profiles.offsetsOf(role);
        int passing = rate(strength, offsets.passing(), levelShift, random);
        int dribbling = rate(strength, offsets.dribbling(), levelShift, random);
        int shooting = rate(strength, offsets.shooting(), levelShift, random);
        int tackling = rate(strength, offsets.tackling(), levelShift, random);
        int positioning = rate(strength, offsets.positioning(), levelShift, random);
        int pace = rate(strength, offsets.pace(), levelShift, random);
        int aerial = rate(strength, offsets.aerial(), levelShift, random);
        int goalkeeping = rate(strength, offsets.goalkeeping(), levelShift, random);
        int staminaOffset = profiles.staminaOffsetOf(role);
        int stamina = clipToScale(strength + staminaOffset + levelShift);
        return new PlayerAttributes(passing, dribbling, shooting, tackling, positioning, pace, aerial, goalkeeping,
                stamina);
    }

    private int rate(int strength, int offset, int levelShift, MatchRandom random) {
        int variation = drawVariation(random);
        return clipToScale(strength + offset + variation + levelShift);
    }

    private int drawVariation(MatchRandom random) {
        int bound = profile.individualVariation();
        return random.nextIntInclusive(-bound, bound);
    }

    private int clipToScale(int value) {
        int atLeastMinimum = Math.max(value, PlayerAttributes.MIN_VALUE);
        return Math.min(atLeastMinimum, PlayerAttributes.MAX_VALUE);
    }
}
