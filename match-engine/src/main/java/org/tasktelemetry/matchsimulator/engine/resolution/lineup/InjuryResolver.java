package org.tasktelemetry.matchsimulator.engine.resolution.lineup;

import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.config.DurationRange;
import org.tasktelemetry.matchsimulator.engine.config.InjuryConfig;
import org.tasktelemetry.matchsimulator.engine.config.PlayStyleModifiers;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class InjuryResolver {

    private final InjuryConfig config;
    private final MatchRandom random;
    private final InjurySubstitution injurySubstitution;
    private final MinimumPlayersRule minimumPlayers;
    private final LineupRepair lineupRepair;
    private final PlayStyleModifiers playStyles;

    public InjuryResolver(InjuryConfig config, MatchRandom random, InjurySubstitution injurySubstitution,
            MinimumPlayersRule minimumPlayers, LineupRepair lineupRepair, PlayStyleModifiers playStyles) {
        this.config = config;
        this.random = random;
        this.injurySubstitution = injurySubstitution;
        this.minimumPlayers = minimumPlayers;
        this.lineupRepair = lineupRepair;
        this.playStyles = playStyles;
    }

    public double injuryProbability() {
        return config.probabilityPerAction();
    }

    public Optional<Player> injuredIn(TeamOnPitch team) {
        double chanceInjuryRisk = playStyles.effectOf(team.style()).chanceInjuryRisk();
        double probability = injuryProbability() * chanceInjuryRisk;
        if (!random.occurs(probability)) {
            return Optional.empty();
        }
        Player injured = pickAmongPlayersOnThePitch(team);
        return Optional.of(injured);
    }

    public int drawInjurySeconds() {
        DurationRange range = config.duration();
        return random.nextIntInclusive(range.minSeconds(), range.maxSeconds());
    }

    public boolean isInjuredByFoul(FoulSeverity foulSeverity, TeamOnPitch fouledTeam) {
        double foulInjuryRisk = playStyles.effectOf(fouledTeam.style()).foulInjuryRisk();
        double probability = config.foulInjuryProbability().get(foulSeverity) * foulInjuryRisk;
        return random.occurs(probability);
    }

    public double lightProbabilityOf(Player player) {
        double staminaAboveNeutral = player.attributes().stamina() - config.neutralStamina();
        double staminaShift = config.staminaSlope() * staminaAboveNeutral;
        return shiftOdds(config.lightShare(), staminaShift);
    }

    public InjurySeverity drawSeverity(Player injured) {
        double lightProbability = lightProbabilityOf(injured);
        double draw = random.nextDouble();
        if (draw < lightProbability) {
            return InjurySeverity.LIGHT;
        }
        double mediumShareOfTheRest = config.mediumShare() / (1.0 - config.lightShare());
        double mediumLimit = lightProbability + (1.0 - lightProbability) * mediumShareOfTheRest;
        if (draw < mediumLimit) {
            return InjurySeverity.MEDIUM;
        }
        return InjurySeverity.SERIOUS;
    }

    public LineupOutcome replaceInjured(TeamOnPitch team, Player injured) {
        Optional<Player> replacement = injurySubstitution.chooseReplacement(team, injured);
        if (replacement.isEmpty()) {
            return leaveWithoutReplacement(team, injured);
        }
        return bringInReplacement(team, injured, replacement.get());
    }

    private Player pickAmongPlayersOnThePitch(TeamOnPitch team) {
        List<Player> players = team.players();
        int index = random.nextIntInclusive(0, players.size() - 1);
        return players.get(index);
    }

    private LineupOutcome leaveWithoutReplacement(TeamOnPitch team, Player injured) {
        TeamOnPitch reduced = team.withoutPlayer(injured);
        List<Substitution> noSubstitutions = List.of();
        return countThenRepair(reduced, noSubstitutions);
    }

    private LineupOutcome bringInReplacement(TeamOnPitch team, Player injured, Player replacement) {
        TeamOnPitch changed = injurySubstitution.substitute(team, injured, replacement);
        Role sector = changed.roleOf(replacement);
        Substitution substitution = new Substitution(injured, replacement, sector, ChangeReason.INJURY);
        List<Substitution> substitutions = List.of(substitution);
        return countThenRepair(changed, substitutions);
    }

    private static double shiftOdds(double probability, double shift) {
        double odds = probability / (1.0 - probability);
        double shiftedOdds = odds * StrictMath.exp(shift);
        return shiftedOdds / (1.0 + shiftedOdds);
    }

    private LineupOutcome countThenRepair(TeamOnPitch team, List<Substitution> substitutions) {
        if (minimumPlayers.isBelowMinimum(team)) {
            return LineupOutcome.suspended(team);
        }
        RepairedLineup replaced = new RepairedLineup(team, substitutions, List.of());
        RepairedLineup repair = lineupRepair.repairAfterInjury(team);
        RepairedLineup combined = replaced.followedBy(repair);
        return LineupOutcome.continuing(combined);
    }
}
