package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.Skill;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.league.evolution.AgeSteps;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class SeasonEvolutionPresenter {

    private final UserMessages messages;
    private final RoleWording roleWording;
    private final StarRater starRater;
    private final TraitWording traitWording;

    public SeasonEvolutionPresenter(
            UserMessages leagueMessages, RoleWording roleWording, StarRater stars, TraitLevelProfile levels) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.roleWording = Objects.requireNonNull(roleWording, "role wording must not be null");
        this.starRater = Objects.requireNonNull(stars, "star rater must not be null");
        Objects.requireNonNull(levels, "trait levels must not be null");
        this.traitWording = new TraitWording(leagueMessages, levels);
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
        String title = titleOf(LeagueText.EVOLUTION_TITLE);
        String stayingTitle = titleOf(LeagueText.EVOLUTION_STAYING_TITLE);
        List<SeasonEvolutionView.EvolvedLine> staying = describeStaying(evolution);
        String retiredTitle = titleOf(LeagueText.EVOLUTION_RETIRED_TITLE);
        List<String> retired = describeRetired(evolution);
        String arrivedTitle = titleOf(LeagueText.EVOLUTION_ARRIVED_TITLE);
        List<SeasonEvolutionView.ArrivedLine> arrived = describeArrived(evolution);
        return new SeasonEvolutionView(title, stayingTitle, staying, retiredTitle, retired, arrivedTitle, arrived);
    }

    private String titleOf(LeagueText title) {
        return messages.text(title);
    }

    private List<SeasonEvolutionView.EvolvedLine> describeStaying(RosterEvolution evolution) {
        return evolution.evolved().stream()
                .map(this::describeEvolved)
                .toList();
    }

    private List<String> describeRetired(RosterEvolution evolution) {
        return evolution.retired().stream()
                .map(this::describeRetiredPlayer)
                .toList();
    }

    private List<SeasonEvolutionView.ArrivedLine> describeArrived(RosterEvolution evolution) {
        return evolution.arrived().stream()
                .map(this::describeArrivedPlayer)
                .toList();
    }

    private SeasonEvolutionView.EvolvedLine describeEvolved(PlayerEvolution evolution) {
        Player before = evolution.before();
        Player after = evolution.after();
        String ageText = describeAgeChange(before, after);
        String averageText = describeAverageChange(before, after);
        String starsText = describeStarsChange(before, after);
        String causeText = describeCause(evolution);
        return new SeasonEvolutionView.EvolvedLine(after.name(), ageText, averageText, starsText, causeText);
    }

    private String describeAgeChange(Player before, Player after) {
        int ageBefore = before.age();
        int ageAfter = after.age();
        return messages.text(LeagueText.AGE_CHANGE, ageBefore, ageAfter);
    }

    private String describeAverageChange(Player before, Player after) {
        int averageBefore = averageOfAllSkills(before);
        int averageAfter = averageOfAllSkills(after);
        int difference = averageAfter - averageBefore;
        String variation = describeVariation(difference);
        return messages.text(LeagueText.AVERAGE_CHANGE, averageBefore, averageAfter, variation);
    }

    private String describeStarsChange(Player before, Player after) {
        int starsBefore = starRater.starsOf(before);
        int starsAfter = starRater.starsOf(after);
        return messages.text(LeagueText.STARS_CHANGE, starsBefore, starsAfter);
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

    private String describeRetiredPlayer(Player player) {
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
