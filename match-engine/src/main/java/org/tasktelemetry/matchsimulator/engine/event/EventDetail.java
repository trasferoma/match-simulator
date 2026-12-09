package org.tasktelemetry.matchsimulator.engine.event;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public sealed interface EventDetail {

    static EventDetail none() {
        return new NoDetail();
    }

    static EventDetail stoppageAnnounced(int minutes) {
        return new StoppageAnnounced(minutes);
    }

    static EventDetail shot(ShotProfile profile) {
        return new Shot(profile);
    }

    static EventDetail save(ShotProfile profile, SaveQuality saveQuality) {
        return new Save(profile, saveQuality);
    }

    static EventDetail goal(ShotProfile profile, GoalContext context) {
        return new Goal(profile, context);
    }

    static EventDetail foul(FoulSeverity severity, boolean penalty) {
        return new Foul(severity, penalty);
    }

    static EventDetail suspension(MatchSide responsibleSide, Score fieldScore, Score officialScore) {
        return new Suspension(responsibleSide, fieldScore, officialScore);
    }

    static EventDetail styleChange(PlayStyle from, PlayStyle to, ChangeReason reason) {
        return new StyleChange(from, to, reason);
    }

    static EventDetail lineupChange(Role sector, ChangeReason reason, Deployment before, Deployment after) {
        return new LineupChange(sector, reason, before, after);
    }

    static EventDetail playerRemoved(Deployment deploymentAfter) {
        return new PlayerRemoved(deploymentAfter);
    }

    static EventDetail injury(InjurySeverity severity, InjuryOrigin origin, Deployment deploymentAfter) {
        return new PlayerInjured(severity, origin, deploymentAfter);
    }

    static EventDetail fatigue(FatigueBand band) {
        return new Fatigue(band);
    }

    static EventDetail pass(Player receiver, MatchSide receiverSide) {
        return new Pass(receiver, receiverSide);
    }

    static EventDetail shootoutKick(ShootoutKickOutcome outcome, int homeScore, int awayScore, int kickNumber) {
        return new ShootoutKick(outcome, homeScore, awayScore, kickNumber);
    }

    record NoDetail() implements EventDetail {
    }

    record Pass(Player receiver, MatchSide receiverSide) implements EventDetail {

        public Pass {
            Objects.requireNonNull(receiver, "pass receiver must not be null");
            Objects.requireNonNull(receiverSide, "pass receiver side must not be null");
        }
    }

    record StoppageAnnounced(int minutes) implements EventDetail {

        public StoppageAnnounced {
            if (minutes < 1) {
                throw new IllegalArgumentException("announced stoppage must be at least 1 minute, was " + minutes);
            }
        }
    }

    record Shot(ShotProfile profile) implements EventDetail {

        public Shot {
            Objects.requireNonNull(profile, "shot profile must not be null");
        }
    }

    record Save(ShotProfile profile, SaveQuality saveQuality) implements EventDetail {

        public Save {
            Objects.requireNonNull(profile, "shot profile must not be null");
            Objects.requireNonNull(saveQuality, "save quality must not be null");
        }
    }

    record Goal(ShotProfile profile, GoalContext context) implements EventDetail {

        public Goal {
            Objects.requireNonNull(profile, "shot profile must not be null");
            Objects.requireNonNull(context, "goal context must not be null");
        }
    }

    record Foul(FoulSeverity severity, boolean penalty) implements EventDetail {

        public Foul {
            Objects.requireNonNull(severity, "foul severity must not be null");
        }
    }

    record Suspension(MatchSide responsibleSide, Score fieldScore, Score officialScore) implements EventDetail {

        public Suspension {
            Objects.requireNonNull(responsibleSide, "responsible side must not be null");
            Objects.requireNonNull(fieldScore, "field score must not be null");
            Objects.requireNonNull(officialScore, "official score must not be null");
        }
    }

    record StyleChange(PlayStyle from, PlayStyle to, ChangeReason reason) implements EventDetail {

        public StyleChange {
            Objects.requireNonNull(from, "previous style must not be null");
            Objects.requireNonNull(to, "new style must not be null");
            Objects.requireNonNull(reason, "change reason must not be null");
            if (from == to) {
                throw new IllegalArgumentException("a style change must change the style, both were " + from);
            }
        }
    }

    record LineupChange(Role sector, ChangeReason reason, Deployment before, Deployment after)
            implements EventDetail {

        public LineupChange {
            Objects.requireNonNull(sector, "sector must not be null");
            Objects.requireNonNull(reason, "change reason must not be null");
            Objects.requireNonNull(before, "deployment before the change must not be null");
            Objects.requireNonNull(after, "deployment after the change must not be null");
        }

        public boolean changesDeployment() {
            return !before.equals(after);
        }
    }

    record PlayerRemoved(Deployment deploymentAfter) implements EventDetail {

        public PlayerRemoved {
            Objects.requireNonNull(deploymentAfter, "deployment after the removal must not be null");
        }
    }

    record PlayerInjured(InjurySeverity severity, InjuryOrigin origin, Deployment deploymentAfter)
            implements EventDetail {

        public PlayerInjured {
            Objects.requireNonNull(severity, "injury severity must not be null");
            Objects.requireNonNull(origin, "injury origin must not be null");
            Objects.requireNonNull(deploymentAfter, "deployment after the injury must not be null");
        }
    }

    record Fatigue(FatigueBand band) implements EventDetail {

        public Fatigue {
            Objects.requireNonNull(band, "fatigue band must not be null");
        }
    }

    record ShootoutKick(ShootoutKickOutcome outcome, int homeScore, int awayScore, int kickNumber)
            implements EventDetail {

        public ShootoutKick {
            Objects.requireNonNull(outcome, "shootout kick outcome must not be null");
            if (homeScore < 0 || awayScore < 0) {
                throw new IllegalArgumentException("shootout scores must not be negative, were " + homeScore
                        + " and " + awayScore);
            }
            if (kickNumber < 1) {
                throw new IllegalArgumentException("shootout kick number starts from 1, was " + kickNumber);
            }
        }
    }
}
