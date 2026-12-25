package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;

final class Trail {

    private final List<PitchPoint> points = new ArrayList<>();

    void extend(PitchPoint point) {
        points.add(point);
    }

    PitchPoint behind(double metres) {
        double left = metres;
        for (int index = points.size() - 1; index > 0; index--) {
            PitchPoint later = points.get(index);
            PitchPoint earlier = points.get(index - 1);
            double length = PitchGeometry.distance(later.x(), later.y(), earlier.x(), earlier.y());
            if (length > 0 && left <= length) {
                return between(later, earlier, left / length);
            }
            left -= length;
        }
        return points.getFirst();
    }

    private PitchPoint between(PitchPoint from, PitchPoint to, double share) {
        double x = from.x() + (to.x() - from.x()) * share;
        double y = from.y() + (to.y() - from.y()) * share;
        return new PitchPoint(x, y);
    }
}
