package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.Skill;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.league.evolution.AgeSteps;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class SeasonEvolutionPresenter {

    private final UserMessages messages;
    private final RoleWording roleWording;
    private final StarRater starRater;
    private final TraitWording traitWording;
    private final MoneyFormatter moneyFormatter;

    public SeasonEvolutionPresenter(
            UserMessages leagueMessages, RoleWording roleWording, StarRater stars, TraitLevelProfile levels) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.roleWording = Objects.requireNonNull(roleWording, "role wording must not be null");
        this.starRater = Objects.requireNonNull(stars, "star rater must not be null");
        Objects.requireNonNull(levels, "trait levels must not be null");
        this.traitWording = new TraitWording(leagueMessages, levels);
        this.moneyFormatter = new MoneyFormatter(leagueMessages);
    }

    public static SeasonEvolutionPresenter italian() {
        UserMessages leagueMessages = LeaguePresenter.italianMessages();
        UserMessages liveMessages = UserMessages.italian();
        RoleWording roleWording = new RoleWording(liveMessages);
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale leagueScale = StarScaleDeriver.standard().derive(leagueProfile);
        StarRater stars = new StarRater(leagueScale);
        TraitLevelProfile levels = TraitLevelProfile.defaults();
        return new SeasonEvolutionPresenter(leagueMessages, roleWording, stars, levels);
    }

    public SeasonEvolutionView viewOf(RosterEvolution evolution) {
        Objects.requireNonNull(evolution, "roster evolution must not be null");
        List<Transfer> noSales = List.of();
        return describe(evolution, noSales);
    }

    public SeasonEvolutionView viewOfSeasonEvolution(SeasonEvolution evolution) {
        Objects.requireNonNull(evolution, "season evolution must not be null");
        RosterEvolution userRoster = evolution.userRoster()
                .orElseThrow(() -> new IllegalArgumentException("the season evolution has no user roster"));
        List<Transfer> userSales = evolution.userSales();
        return describe(userRoster, userSales);
    }

    private SeasonEvolutionView describe(RosterEvolution evolution, List<Transfer> userSales) {
        String title = titleOf(LeagueText.EVOLUTION_TITLE);
        List<EvolutionDelta> deltas = measureDeltas(evolution);
        List<SeasonEvolutionView.EvolvedGroup> stayingGroups = describeStayingGroups(deltas);
        String unchangedSummary = describeUnchanged(deltas);
        String retiredTitle = titleOf(LeagueText.EVOLUTION_RETIRED_TITLE);
        List<String> retired = describeRetired(evolution);
        String arrivedTitle = titleOf(LeagueText.EVOLUTION_ARRIVED_TITLE);
        List<SeasonEvolutionView.ArrivedLine> arrived = describeArrived(evolution);
        String releasedTitle = titleOf(LeagueText.EVOLUTION_RELEASED_TITLE);
        List<String> released = describeReleased(evolution);
        String soldTitle = titleOf(LeagueText.EVOLUTION_SOLD_TITLE);
        List<String> sold = describeSold(userSales);
        return new SeasonEvolutionView(title, stayingGroups, unchangedSummary, StarRater.MAX_STARS, retiredTitle,
                retired, arrivedTitle, arrived, releasedTitle, released, soldTitle, sold);
    }

    private String titleOf(LeagueText title) {
        return messages.text(title);
    }

    private List<EvolutionDelta> measureDeltas(RosterEvolution evolution) {
        return evolution.evolved().stream()
                .map(this::measureDelta)
                .toList();
    }

    private EvolutionDelta measureDelta(PlayerEvolution evolution) {
        Player before = evolution.before();
        Player after = evolution.after();
        int starsBefore = starRater.starsOf(before);
        int starsAfter = starRater.starsOf(after);
        int averageBefore = averageOfAllSkills(before);
        int averageAfter = averageOfAllSkills(after);
        return new EvolutionDelta(evolution, starsBefore, starsAfter, averageBefore, averageAfter);
    }

    private List<SeasonEvolutionView.EvolvedGroup> describeStayingGroups(List<EvolutionDelta> deltas) {
        List<EvolutionDelta> starsGained = selectStarsTrend(deltas, StarsTrend.GAINED);
        List<EvolutionDelta> starsLost = selectStarsTrend(deltas, StarsTrend.LOST);
        List<EvolutionDelta> averageOnly = selectAverageChangeOnly(deltas);
        SeasonEvolutionView.EvolvedGroup gainedGroup =
                describeGroup(LeagueText.EVOLUTION_STARS_GAINED_TITLE, starsGained);
        SeasonEvolutionView.EvolvedGroup lostGroup = describeGroup(LeagueText.EVOLUTION_STARS_LOST_TITLE, starsLost);
        SeasonEvolutionView.EvolvedGroup averageGroup =
                describeGroup(LeagueText.EVOLUTION_AVERAGE_CHANGED_TITLE, averageOnly);
        return Stream.of(gainedGroup, lostGroup, averageGroup)
                .filter(SeasonEvolutionView.EvolvedGroup::hasLines)
                .toList();
    }

    private List<EvolutionDelta> selectStarsTrend(List<EvolutionDelta> deltas, StarsTrend trend) {
        return deltas.stream()
                .filter(delta -> delta.starsTrend() == trend)
                .sorted(Comparator.comparingInt(EvolutionDelta::starsMagnitude)
                        .thenComparingInt(EvolutionDelta::averageMagnitude)
                        .reversed())
                .toList();
    }

    private List<EvolutionDelta> selectAverageChangeOnly(List<EvolutionDelta> deltas) {
        return deltas.stream()
                .filter(EvolutionDelta::hasSteadyStars)
                .filter(EvolutionDelta::hasChangedAverage)
                .sorted(Comparator.comparingInt(EvolutionDelta::averageDifference).reversed())
                .toList();
    }

    private SeasonEvolutionView.EvolvedGroup describeGroup(LeagueText title, List<EvolutionDelta> deltas) {
        String groupTitle = titleOf(title);
        List<SeasonEvolutionView.EvolvedLine> lines = deltas.stream()
                .map(this::describeEvolved)
                .toList();
        return new SeasonEvolutionView.EvolvedGroup(groupTitle, lines);
    }

    private String describeUnchanged(List<EvolutionDelta> deltas) {
        List<EvolutionDelta> unchanged = deltas.stream()
                .filter(EvolutionDelta::isUnchanged)
                .toList();
        int count = unchanged.size();
        if (count == 0) {
            return "";
        }
        if (count == 1) {
            return titleOf(LeagueText.EVOLUTION_UNCHANGED_ONE);
        }
        return messages.text(LeagueText.EVOLUTION_UNCHANGED_MANY, count);
    }

    private List<String> describeRetired(RosterEvolution evolution) {
        return evolution.retired().stream()
                .map(this::describeLeavingPlayer)
                .toList();
    }

    private List<String> describeReleased(RosterEvolution evolution) {
        return evolution.released().stream()
                .map(this::describeLeavingPlayer)
                .toList();
    }

    private List<String> describeSold(List<Transfer> userSales) {
        return userSales.stream()
                .map(this::describeSale)
                .toList();
    }

    private String describeSale(Transfer sale) {
        int priceThousands = sale.priceThousands();
        String price = moneyFormatter.formatPlayerAmount(priceThousands);
        String playerName = sale.playerName();
        String buyerTeam = sale.buyerTeam();
        return messages.text(LeagueText.EVOLUTION_SOLD_LINE, playerName, buyerTeam, price);
    }

    private List<SeasonEvolutionView.ArrivedLine> describeArrived(RosterEvolution evolution) {
        return evolution.arrived().stream()
                .map(this::describeArrivedPlayer)
                .toList();
    }

    private SeasonEvolutionView.EvolvedLine describeEvolved(EvolutionDelta delta) {
        PlayerEvolution evolution = delta.evolution();
        Player before = evolution.before();
        Player after = evolution.after();
        String ageText = describeAgeChange(before, after);
        String averageText = describeAverageChange(delta);
        String causeText = describeCause(evolution);
        return new SeasonEvolutionView.EvolvedLine(after.name(), ageText, averageText, delta.starsBefore(),
                delta.starsAfter(), delta.starsTrend(), causeText);
    }

    private String describeAgeChange(Player before, Player after) {
        int ageBefore = before.age();
        int ageAfter = after.age();
        return messages.text(LeagueText.AGE_CHANGE, ageBefore, ageAfter);
    }

    private String describeAverageChange(EvolutionDelta delta) {
        String variation = describeVariation(delta.averageDifference());
        return messages.text(LeagueText.AVERAGE_CHANGE, delta.averageBefore(), delta.averageAfter(), variation);
    }

    private String describeCause(PlayerEvolution evolution) {
        AgeSteps ageSteps = evolution.ageSteps();
        String physical = describeVariation(ageSteps.physical());
        String technical = describeVariation(ageSteps.technical());
        String experience = describeVariation(ageSteps.experience());
        String results = describeVariation(evolution.resultsStep());
        return messages.text(LeagueText.CAUSE_LINE, physical, technical, experience, results);
    }

    private String describeVariation(int variation) {
        if (variation > 0) {
            return messages.text(LeagueText.VARIATION_INCREASE, variation);
        }
        return String.valueOf(variation);
    }

    private String describeLeavingPlayer(Player player) {
        String roleText = roleWording.describe(player.role());
        return messages.text(LeagueText.RETIRED_LINE, player.name(), roleText, player.age());
    }

    private SeasonEvolutionView.ArrivedLine describeArrivedPlayer(Player player) {
        String roleText = roleWording.describe(player.role());
        String ageText = messages.text(LeagueText.AGE_LINE, player.age());
        int stars = starRater.starsOf(player);
        String starsText = messages.text(LeagueText.ARRIVED_STARS, stars);
        String growthText = traitWording.growthLineOf(player);
        String resilienceText = traitWording.resilienceLineOf(player);
        return new SeasonEvolutionView.ArrivedLine(player.name(), roleText, ageText, starsText, growthText,
                resilienceText);
    }

    private int averageOfAllSkills(Player player) {
        PlayerAttributes attributes = player.attributes();
        Skill[] allSkills = Skill.values();
        int sum = Arrays.stream(allSkills)
                .mapToInt(skill -> skill.valueIn(attributes))
                .sum();
        double average = (double) sum / allSkills.length;
        return (int) Math.round(average);
    }
}
