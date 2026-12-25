package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.List;
import java.util.stream.IntStream;

public record Ring(PitchPoint centre, double radius) {

    public PitchPoint at(double angle) {
        double x = centre.x() + radius * StrictMath.cos(angle);
        double y = centre.y() + radius * StrictMath.sin(angle);
        return new PitchPoint(x, y);
    }

    public List<PitchPoint> spread(int count) {
        return IntStream.range(0, count)
                .mapToObj(index -> at(2 * Math.PI * index / count))
                .toList();
    }
}
