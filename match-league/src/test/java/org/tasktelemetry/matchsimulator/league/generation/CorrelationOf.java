package org.tasktelemetry.matchsimulator.league.generation;

final class CorrelationOf {

    private CorrelationOf() {
    }

    static double pearson(double[] first, double[] second) {
        double firstMean = meanOf(first);
        double secondMean = meanOf(second);
        double covariance = 0;
        double firstVariance = 0;
        double secondVariance = 0;
        for (int index = 0; index < first.length; index++) {
            double firstDeviation = first[index] - firstMean;
            double secondDeviation = second[index] - secondMean;
            covariance += firstDeviation * secondDeviation;
            firstVariance += firstDeviation * firstDeviation;
            secondVariance += secondDeviation * secondDeviation;
        }
        return covariance / Math.sqrt(firstVariance * secondVariance);
    }

    private static double meanOf(double[] values) {
        double sum = 0;
        for (double value : values) {
            sum += value;
        }
        return sum / values.length;
    }
}
