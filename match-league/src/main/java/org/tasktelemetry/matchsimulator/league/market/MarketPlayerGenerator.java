package org.tasktelemetry.matchsimulator.league.market;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.AttributeOffsets;
import org.tasktelemetry.matchsimulator.league.generation.DevelopmentTraitsGenerator;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalogReader;
import org.tasktelemetry.matchsimulator.league.generation.names.NameSelector;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class MarketPlayerGenerator {

    private static final String PLAYER_STREAM = "market player";
    private static final String TALENT_STREAM = "market talents";
    private static final String MARKET_TEAM = "market";
    private static final long UNUSED_SELECTOR_SEED = 0L;
    private static final int NO_UNSOLD_SEASONS = 0;
    private static final int PERCENT_SCALE = 100;
    private static final int FIRST_RANK = 1;
    private static final int FIRST_ROLE_CYCLE_START = 0;
    private static final List<Role> ROLE_CYCLE = List.of(
            Role.GOALKEEPER, Role.DEFENDER, Role.MIDFIELDER, Role.DEFENDER, Role.MIDFIELDER,
            Role.FORWARD, Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD, Role.DEFENDER);

    private final MarketSizeProfile size;
    private final LeagueProfile leagueProfile;
    private final InitialContractGenerator contractGenerator;
    private final RoleProfiles roleProfiles;
    private final DevelopmentTraitsGenerator traitsGenerator;
    private final NameSelector names;

    private MarketPlayerGenerator(MarketSizeProfile size, LeagueProfile leagueProfile,
            InitialContractGenerator contractGenerator, RoleProfiles roleProfiles,
            DevelopmentTraitsGenerator traitsGenerator, NameSelector names) {
        this.size = size;
        this.leagueProfile = leagueProfile;
        this.contractGenerator = contractGenerator;
        this.roleProfiles = roleProfiles;
        this.traitsGenerator = traitsGenerator;
        this.names = names;
    }

    public static MarketPlayerGenerator of(MarketSizeProfile size, LeagueProfile leagueProfile,
            InitialContractGenerator contractGenerator) {
        Objects.requireNonNull(size, "market size profile must not be null");
        Objects.requireNonNull(leagueProfile, "league profile must not be null");
        Objects.requireNonNull(contractGenerator, "initial contract generator must not be null");
        RoleProfiles roleProfiles = RoleProfiles.defaults();
        DevelopmentTraitsGenerator traitsGenerator = DevelopmentTraitsGenerator.standard();
        NameCatalog catalog = NameCatalogReader.standard().read();
        MatchRandom unusedRandom = new MatchRandom(UNUSED_SELECTOR_SEED);
        NameSelector selector = new NameSelector(catalog, unusedRandom);
        return new MarketPlayerGenerator(size, leagueProfile, contractGenerator, roleProfiles, traitsGenerator,
                selector);
    }

    public List<FreeAgent> generate(int seriesRank, int count, PlayerId firstId, Collection<String> takenNames,
            long seed) {
        return generate(seriesRank, count, firstId, FIRST_ROLE_CYCLE_START, takenNames, seed);
    }

    public List<FreeAgent> generate(int seriesRank, int count, PlayerId firstId, int roleCycleStart,
            Collection<String> takenNames, long seed) {
        Objects.requireNonNull(firstId, "first player id must not be null");
        Objects.requireNonNull(takenNames, "taken names must not be null");
        requireKnownSeries(seriesRank);
        requireNotNegativeCount(count);
        requireNotNegativeRoleCycleStart(roleCycleStart);
        List<Integer> strengths = strengthsOfSeries(seriesRank);
        Set<Integer> talentPositions = drawTalentPositions(count, firstId, seed);
        Set<String> unavailableNames = new LinkedHashSet<>(takenNames);
        List<FreeAgent> freeAgents = new ArrayList<>();
        for (int position = 0; position < count; position++) {
            int idValue = firstId.value() + position;
            PlayerId id = PlayerId.of(idValue);
            Role role = roleAt(roleCycleStart + position);
            boolean talent = talentPositions.contains(position);
            FreeAgent freeAgent = generateFreeAgent(id, role, strengths, talent, unavailableNames, seed);
            unavailableNames.add(freeAgent.player().name());
            freeAgents.add(freeAgent);
        }
        return List.copyOf(freeAgents);
    }

    private FreeAgent generateFreeAgent(PlayerId id, Role role, List<Integer> strengths, boolean talent,
            Set<String> unavailableNames, long seed) {
        MatchRandom random = randomOf(seed, id);
        int strength = drawStrength(strengths, random);
        int age = drawAge(random);
        String name = names.freeNameFor(random, unavailableNames);
        PlayerAttributes attributes = generateAttributes(role, strength, age, random);
        DevelopmentTraits traits = generateTraits(seed, name, talent, random);
        Player player = new Player(name, role, age, attributes, traits);
        int referenceSalary = referenceSalaryOf(player, id, seed);
        return new FreeAgent(id, player, referenceSalary, NO_UNSOLD_SEASONS);
    }

    private int referenceSalaryOf(Player player, PlayerId id, long seed) {
        String contractTeam = MARKET_TEAM + " " + id.value();
        PlayerContract contract = contractGenerator.contractOf(player, contractTeam, seed);
        return contract.salaryThousands();
    }

    private List<Integer> strengthsOfSeries(int seriesRank) {
        List<DivisionProfile> divisions = leagueProfile.divisions();
        DivisionProfile division = divisions.get(seriesRank - FIRST_RANK);
        List<Integer> strengths = new ArrayList<>();
        for (TierBand band : division.bands()) {
            for (int teamIndex = 0; teamIndex < band.count(); teamIndex++) {
                int strength = division.strengthOf(band, teamIndex);
                strengths.add(strength);
            }
        }
        return strengths;
    }

    private Set<Integer> drawTalentPositions(int count, PlayerId firstId, long seed) {
        int talentCount = talentCountOf(count);
        MatchRandom random = talentRandomOf(seed, firstId);
        List<Integer> positions = new ArrayList<>();
        for (int position = 0; position < count; position++) {
            positions.add(position);
        }
        Set<Integer> talentPositions = new LinkedHashSet<>();
        for (int drawn = 0; drawn < talentCount; drawn++) {
            int lastIndex = positions.size() - 1;
            int index = random.nextIntInclusive(0, lastIndex);
            Integer position = positions.remove(index);
            talentPositions.add(position);
        }
        return talentPositions;
    }

    private int talentCountOf(int count) {
        int scaledCount = count * size.talentPercent();
        int roundingHalf = PERCENT_SCALE / 2;
        return (scaledCount + roundingHalf) / PERCENT_SCALE;
    }

    private int drawStrength(List<Integer> strengths, MatchRandom random) {
        int lastIndex = strengths.size() - 1;
        int index = random.nextIntInclusive(0, lastIndex);
        return strengths.get(index);
    }

    private int drawAge(MatchRandom random) {
        return random.nextIntInclusive(size.minimumAge(), size.maximumAge());
    }

    private DevelopmentTraits generateTraits(long seed, String name, boolean talent, MatchRandom random) {
        DevelopmentTraits drawn = traitsGenerator.traitsFor(seed, MARKET_TEAM, name);
        int growth = growthOf(drawn, talent, random);
        return new DevelopmentTraits(growth, drawn.resilience());
    }

    private int growthOf(DevelopmentTraits drawn, boolean talent, MatchRandom random) {
        int threshold = size.talentMinimumGrowth();
        if (talent) {
            return random.nextIntInclusive(threshold, DevelopmentTraits.MAX_VALUE);
        }
        int belowThreshold = Math.max(DevelopmentTraits.MIN_VALUE, threshold - 1);
        return Math.min(drawn.growth(), belowThreshold);
    }

    private PlayerAttributes generateAttributes(Role role, int strength, int age, MatchRandom random) {
        AttributeOffsets offsets = roleProfiles.offsetsOf(role);
        int agePenalty = agePenaltyOf(age);
        int passing = rate(strength, offsets.passing(), agePenalty, random);
        int dribbling = rate(strength, offsets.dribbling(), agePenalty, random);
        int shooting = rate(strength, offsets.shooting(), agePenalty, random);
        int tackling = rate(strength, offsets.tackling(), agePenalty, random);
        int positioning = rate(strength, offsets.positioning(), agePenalty, random);
        int pace = rate(strength, offsets.pace(), agePenalty, random);
        int aerial = rate(strength, offsets.aerial(), agePenalty, random);
        int goalkeeping = rate(strength, offsets.goalkeeping(), agePenalty, random);
        int staminaOffset = roleProfiles.staminaOffsetOf(role);
        int stamina = clipToScale(strength + staminaOffset - agePenalty);
        return new PlayerAttributes(passing, dribbling, shooting, tackling, positioning, pace, aerial, goalkeeping,
                stamina);
    }

    private int agePenaltyOf(int age) {
        AgeProfile ageProfile = leagueProfile.ageProfile();
        return ageProfile.penaltyOf(age);
    }

    private int rate(int strength, int offset, int agePenalty, MatchRandom random) {
        int bound = leagueProfile.individualVariation();
        int variation = random.nextIntInclusive(-bound, bound);
        return clipToScale(strength + offset + variation - agePenalty);
    }

    private static int clipToScale(int value) {
        int atLeastMinimum = Math.max(value, PlayerAttributes.MIN_VALUE);
        return Math.min(atLeastMinimum, PlayerAttributes.MAX_VALUE);
    }

    private static Role roleAt(int position) {
        int cycleIndex = position % ROLE_CYCLE.size();
        return ROLE_CYCLE.get(cycleIndex);
    }

    private static MatchRandom randomOf(long seed, PlayerId id) {
        long streamId = SeedMixer.ofText(PLAYER_STREAM);
        long streamSeed = SeedMixer.mix(seed, streamId);
        long playerSeed = SeedMixer.mix(streamSeed, id.value());
        return new MatchRandom(playerSeed);
    }

    private static MatchRandom talentRandomOf(long seed, PlayerId firstId) {
        long streamId = SeedMixer.ofText(TALENT_STREAM);
        long streamSeed = SeedMixer.mix(seed, streamId);
        long batchSeed = SeedMixer.mix(streamSeed, firstId.value());
        return new MatchRandom(batchSeed);
    }

    private void requireKnownSeries(int seriesRank) {
        int seriesCount = leagueProfile.divisions().size();
        if (seriesRank < FIRST_RANK || seriesRank > seriesCount) {
            throw new IllegalArgumentException("series rank must be between " + FIRST_RANK + " and " + seriesCount
                    + ", found " + seriesRank);
        }
    }

    private static void requireNotNegativeRoleCycleStart(int roleCycleStart) {
        if (roleCycleStart < 0) {
            throw new IllegalArgumentException("role cycle start must not be negative, found " + roleCycleStart);
        }
    }

    private static void requireNotNegativeCount(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("player count must not be negative, found " + count);
        }
    }
}
