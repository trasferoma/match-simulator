package org.tasktelemetry.matchsimulator.engine.agents.pitch;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class PitchAgents {

    private final List<Agent> agents = new ArrayList<>();
    private List<Agent> everyone = List.of();
    private List<Agent> home = List.of();
    private List<Agent> away = List.of();

    public Agent add(Player player, MatchSide side, Role sector, double x, double y) {
        Agent agent = new Agent(player, side, sector);
        agent.placeAt(x, y);
        agents.add(agent);
        refreshLineUps();
        return agent;
    }

    public void remove(Agent leaving) {
        int position = positionOf(leaving);
        agents.remove(position);
        leaving.left = true;
        refreshLineUps();
    }

    public Agent replace(Agent leaving, Player entering, Role sector) {
        int position = positionOf(leaving);
        Agent agent = new Agent(entering, leaving.side, sector);
        agent.moveTo(leaving.x, leaving.y, leaving.velocityX, leaving.velocityY);
        agent.headTo(leaving.targetX, leaving.targetY, leaving.targetSpeed);
        agents.set(position, agent);
        leaving.left = true;
        refreshLineUps();
        return agent;
    }

    public List<Agent> all() {
        return everyone;
    }

    public List<Agent> onSide(MatchSide side) {
        return side == MatchSide.HOME ? home : away;
    }

    public Agent of(MatchSide side, Player player) {
        for (Agent agent : agents) {
            if (agent.side == side && agent.player.equals(player)) {
                return agent;
            }
        }
        throw new IllegalArgumentException(player.name() + " is not on the pitch for " + side);
    }

    public Agent keeperOf(MatchSide side) {
        for (Agent agent : agents) {
            if (agent.side == side && agent.isGoalkeeper()) {
                return agent;
            }
        }
        throw new IllegalStateException("no goalkeeper on the pitch for " + side);
    }

    public void clearInvolvement() {
        for (Agent agent : agents) {
            agent.actingOnBall = false;
            agent.sprinting = false;
        }
    }

    public void recoverTheBeaten() {
        for (Agent agent : agents) {
            agent.beatenSteps = Math.max(0, agent.beatenSteps - 1);
        }
    }

    public void clearTasks() {
        for (Agent agent : agents) {
            agent.tasked = false;
        }
    }

    public void assignMarking(Agent marker, Agent threat) {
        for (Agent agent : onSide(marker.side)) {
            if (agent.isMarking(threat)) {
                agent.markedThreat = null;
            }
        }
        marker.markedThreat = threat;
    }

    private void refreshLineUps() {
        everyone = List.copyOf(agents);
        home = membersOf(MatchSide.HOME);
        away = membersOf(MatchSide.AWAY);
    }

    private List<Agent> membersOf(MatchSide side) {
        return agents.stream()
                .filter(agent -> agent.side == side)
                .toList();
    }

    private int positionOf(Agent agent) {
        int position = agents.indexOf(agent);
        if (position < 0) {
            throw new IllegalArgumentException(agent.player.name() + " is not on the pitch");
        }
        return position;
    }

    public static final class Agent {

        private final Player player;
        private final MatchSide side;
        private Role sector;
        private double pace;
        private double spentEnergy;
        private double runningSeconds;
        private double x;
        private double y;
        private double velocityX;
        private double velocityY;
        private double targetX;
        private double targetY;
        private double targetSpeed;
        private double depthShare;
        private double widthShare;
        private boolean actingOnBall;
        private boolean sprinting;
        private boolean repositioning;
        private boolean tasked;
        private boolean left;
        private int beatenSteps;
        private Agent markedThreat;

        private Agent(Player player, MatchSide side, Role sector) {
            this.player = Objects.requireNonNull(player, "agent player must not be null");
            this.side = Objects.requireNonNull(side, "agent side must not be null");
            this.sector = Objects.requireNonNull(sector, "agent sector must not be null");
            this.pace = player.attributes().pace();
        }

        public Player player() {
            return player;
        }

        public MatchSide side() {
            return side;
        }

        public Role sector() {
            return sector;
        }

        public boolean isGoalkeeper() {
            return sector == Role.GOALKEEPER;
        }

        public double pace() {
            return pace;
        }

        public double x() {
            return x;
        }

        public double y() {
            return y;
        }

        public double velocityX() {
            return velocityX;
        }

        public double velocityY() {
            return velocityY;
        }

        public double targetX() {
            return targetX;
        }

        public double targetY() {
            return targetY;
        }

        public double targetSpeed() {
            return targetSpeed;
        }

        public double depthShare() {
            return depthShare;
        }

        public double widthShare() {
            return widthShare;
        }

        public boolean actsOnBall() {
            return actingOnBall;
        }

        public boolean isSprinting() {
            return sprinting;
        }

        public boolean isRepositioning() {
            return repositioning;
        }

        public boolean hasTask() {
            return tasked;
        }

        public boolean hasLeft() {
            return left;
        }

        public boolean isBeaten() {
            return beatenSteps > 0;
        }

        public boolean isMarking(Agent threat) {
            return markedThreat == threat;
        }

        public void changeSector(Role newSector) {
            sector = Objects.requireNonNull(newSector, "agent sector must not be null");
        }

        public void spend(double energy) {
            spentEnergy += energy;
        }

        public double takeSpentEnergy() {
            double spent = spentEnergy;
            spentEnergy = 0;
            return spent;
        }

        public void ran(double seconds) {
            runningSeconds += seconds;
        }

        public double takeRunningSeconds() {
            double ran = runningSeconds;
            runningSeconds = 0;
            return ran;
        }

        public void usePace(double effectivePace) {
            pace = effectivePace;
        }

        public void placeAt(double newX, double newY) {
            moveTo(newX, newY, 0, 0);
            headTo(newX, newY, 0);
        }

        public void moveTo(double newX, double newY, double newVelocityX, double newVelocityY) {
            x = newX;
            y = newY;
            velocityX = newVelocityX;
            velocityY = newVelocityY;
        }

        public void headTo(double newTargetX, double newTargetY, double speed) {
            targetX = newTargetX;
            targetY = newTargetY;
            targetSpeed = speed;
        }

        public void moveAtSpeed(double speed) {
            targetSpeed = speed;
        }

        public void takeSpot(double newDepthShare, double newWidthShare) {
            depthShare = newDepthShare;
            widthShare = newWidthShare;
        }

        public void actOnBall() {
            actingOnBall = true;
        }

        public void sprint() {
            sprinting = true;
        }

        public void reposition(boolean moving) {
            repositioning = moving;
        }

        public void fallBehind(int steps) {
            beatenSteps = steps;
        }

        public void assignTask() {
            tasked = true;
        }
    }
}
