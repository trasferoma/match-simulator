package org.tasktelemetry.matchsimulator.league.academy;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DevelopmentTraitsGenerator;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementProfile;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalogReader;
import org.tasktelemetry.matchsimulator.league.generation.names.NameSelector;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public final class AcademyLeagues {

    public static final long LEAGUE_SEED = 7L;

    private static final RoleProfiles ROLE_PROFILES = RoleProfiles.defaults();
    private static final int TACTICAL_READING = 50;
    private static final int NO_VARIATION = 0;
    private static final long UNUSED_NAME_SEED = 0L;

    private AcademyLeagues() {
    }

    public static Player playerOfStrength(String name, Role role, int strength) {
        PlayerAttributes attributes = ROLE_PROFILES.typicalAttributesOf(role, strength);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }

    public static Squad squadOfStrength(
            String name, int strength, int goalkeepers, int defenders, int midfielders, int forwards) {
        List<Player> players = new ArrayList<>();
        players.addAll(playersOf(name, Role.GOALKEEPER, goalkeepers, strength));
        players.addAll(playersOf(name, Role.DEFENDER, defenders, strength));
        players.addAll(playersOf(name, Role.MIDFIELDER, midfielders, strength));
        players.addAll(playersOf(name, Role.FORWARD, forwards, strength));
        CoachAttributes coachAttributes = new CoachAttributes(TACTICAL_READING);
        CoachProfile coach = new CoachProfile(name + " coach", coachAttributes);
        return new Squad(name, coach, players);
    }

    public static Squad eighteenOfStrength(String name, int strength) {
        return squadOfStrength(name, strength, 2, 6, 6, 4);
    }

    public static LeagueGroup groupOf(String division, int index, Squad first, Squad second, Squad third,
            Squad fourth) {
        List<Squad> squads = List.of(first, second, third, fourth);
        List<LeagueTeam> teams = squads.stream()
                .map(squad -> new LeagueTeam(squad, TeamTier.MEDIUM))
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(
                first.name(), second.name(), third.name(), fourth.name());
        return new LeagueGroup(division, index, teams, calendar);
    }

    public static LeagueGroup groupOfEighteens(String division, int index, int strength) {
        String prefix = division + index + " ";
        Squad first = eighteenOfStrength(prefix + "Alpha", strength);
        Squad second = eighteenOfStrength(prefix + "Beta", strength);
        Squad third = eighteenOfStrength(prefix + "Gamma", strength);
        Squad fourth = eighteenOfStrength(prefix + "Delta", strength);
        return groupOf(division, index, first, second, third, fourth);
    }

    public static League leagueOf(LeagueGroup... groups) {
        return new League(LEAGUE_SEED, List.of(groups), null);
    }

    public static AcademyProfile alwaysAdmitting() {
        return new AcademyProfile(5, 2, 16, 17, 2, 0, 6, 100, 0, 0);
    }

    public static ReplacementPlayerGenerator youngstersWithoutVariation() {
        ReplacementProfile standard = ReplacementProfile.defaults();
        AgeProfile ageProfile = AgeProfile.defaults();
        ReplacementProfile steady = new ReplacementProfile(standard.fallbackStrength(), standard.minimumAge(),
                standard.maximumAge(), NO_VARIATION, standard.levelDiscount(), ageProfile);
        DevelopmentTraitsGenerator traitsGenerator = DevelopmentTraitsGenerator.standard();
        NameCatalog catalog = NameCatalogReader.standard().read();
        MatchRandom unusedRandom = new MatchRandom(UNUSED_NAME_SEED);
        NameSelector names = new NameSelector(catalog, unusedRandom);
        return new ReplacementPlayerGenerator(steady, ROLE_PROFILES, traitsGenerator, names);
    }

    private static List<Player> playersOf(String squadName, Role role, int count, int strength) {
        List<Player> players = new ArrayList<>();
        for (int number = 1; number <= count; number++) {
            String playerName = squadName + " " + role + " " + number;
            players.add(playerOfStrength(playerName, role, strength));
        }
        return players;
    }
}
