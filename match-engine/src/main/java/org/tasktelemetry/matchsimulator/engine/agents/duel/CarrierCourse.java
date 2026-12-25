package org.tasktelemetry.matchsimulator.engine.agents.duel;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.config.agents.CarryConfig;

public final class CarrierCourse {

    private static final int NO_RELEASE = Integer.MAX_VALUE;

    private final CarryConfig.Course config;
    private final MatchRandom random;
    private int lengthwise;
    private int sideways;
    private boolean holding;
    private int releaseAt = NO_RELEASE;

    public CarrierCourse(CarryConfig.Course config, MatchRandom random) {
        this.config = config;
        this.random = random;
    }

    public void begin(double velocityX, double velocityY) {
        reset();
        remember(velocityX, velocityY);
    }

    public void reset() {
        lengthwise = 0;
        sideways = 0;
        holding = false;
        releaseAt = NO_RELEASE;
    }

    public boolean follow(double alongX, double alongY, double opponentDistance, int step) {
        if (opponentDistance > config.nearDistance()) {
            reset();
            remember(alongX, alongY);
            return true;
        }
        holding = isCommitted() || isStill(alongX, alongY) || turnsBack(alongX, alongY);
        if (!holding) {
            remember(alongX, alongY);
            return true;
        }
        if (opponentDistance <= config.attackedDistance() && !isCommitted()) {
            int longestWait = config.releaseSteps() + config.releaseSpreadSteps();
            releaseAt = step + random.nextIntInclusive(config.releaseSteps(), longestWait);
        }
        return false;
    }

    public boolean isHolding() {
        return holding;
    }

    public boolean isCommitted() {
        return releaseAt != NO_RELEASE;
    }

    public boolean isReleaseDue(int step) {
        return step >= releaseAt;
    }

    private boolean isStill(double alongX, double alongY) {
        return signOf(alongX) == 0 && signOf(alongY) == 0;
    }

    private boolean turnsBack(double alongX, double alongY) {
        return signOf(alongX) * lengthwise < 0 || signOf(alongY) * sideways < 0;
    }

    private void remember(double alongX, double alongY) {
        if (lengthwise == 0) {
            lengthwise = signOf(alongX);
        }
        if (sideways == 0) {
            sideways = signOf(alongY);
        }
    }

    private int signOf(double offset) {
        if (Math.abs(offset) < config.leastMovement()) {
            return 0;
        }
        return offset > 0 ? 1 : -1;
    }
}
