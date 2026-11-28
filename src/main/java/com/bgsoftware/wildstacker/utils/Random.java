package com.bgsoftware.wildstacker.utils;

import java.util.concurrent.ThreadLocalRandom;

public final class Random {

    public static int nextChance(double chance, int bound) {
        if (bound <= 0 || chance <= 0)
            return 0;

        if (chance >= 100)
            return bound;

        double probability = chance / 100;
        double variance = bound * probability * (1 - probability);

        if (variance >= 25) {
            int result = (int) Math.round(nextGaussian() * Math.sqrt(variance) + bound * probability);
            return ensureRange(0, bound, result);
        }

        return probability <= 0.5 ? nextRareChance(probability, bound) :
                bound - nextRareChance(1 - probability, bound);
    }

    private static int nextRareChance(double probability, int bound) {
        double logFailureChance = Math.log1p(-probability);
        int result = 0;
        double position = -1;

        while (true) {
            position += 1 + Math.floor(Math.log(1 - ThreadLocalRandom.current().nextDouble()) / logFailureChance);

            if (position >= bound)
                return result;

            result++;
        }
    }

    public static int nextInt(int bound) {
        return ThreadLocalRandom.current().nextInt(bound);
    }

    public static int nextInt(int min, int max, int amount, double exp) {
        min *= amount;
        max *= amount;

        double power = Math.pow(nextFloat(), exp);
        double bound = ((double) (max - min + 1)) * power;
        int rounded = Math.max(1, (int) Math.round(bound));

        return nextInt(rounded) + min;
    }

    public static int nextInt(int min, int max, int amount) {
        min *= amount;
        max *= amount;

        if (amount < 10) {
            return nextInt(max - min + 1) + min;
        } else {
            int avg = getAverage(min, max);
            return ensureRange(min, max, (int) Math.round(nextGaussian() * getSD(max, avg) + avg));
        }
    }

    public static int nextIntSum(int min, int max, int amount) {
        if (amount <= 0 || max <= 0)
            return 0;

        if (min >= max)
            return min * amount;

        if (amount < 100) {
            int result = 0;

            for (int i = 0; i < amount; i++)
                result += Math.max(0, nextInt(max - min + 1) + min);

            return result;
        }

        int low = Math.max(min, 0);
        double range = max - min + 1;
        double average = (low + max) * (max - low + 1D) / 2 / range;
        double variance = (sumOfSquares(max) - sumOfSquares(low - 1)) / range - average * average;
        double sd = Math.sqrt(amount * variance);

        return ensureRange(low * amount, max * amount, (int) Math.round(nextGaussian() * sd + average * amount));
    }

    public static int nextLimitedIntSum(int min, int max, int bonusMin, int bonusMax, int limit, int amount) {
        if (amount <= 0 || limit <= 0)
            return 0;

        max = Math.max(min, max);
        bonusMax = Math.max(bonusMin, bonusMax);

        if (amount < 100) {
            int result = 0;

            for (int i = 0; i < amount; i++) {
                int base = Math.max(0, nextInt(max - min + 1) + min);
                int bonus = Math.max(0, nextInt(bonusMax - bonusMin + 1) + bonusMin);
                result += Math.min(limit, base + bonus);
            }

            return result;
        }

        double sum = 0;
        double sumOfSquares = 0;
        int lowest = limit;
        int highest = 0;

        for (int base = min; base <= max; base++) {
            for (int bonus = bonusMin; bonus <= bonusMax; bonus++) {
                int value = Math.min(limit, Math.max(0, base) + Math.max(0, bonus));
                sum += value;
                sumOfSquares += (double) value * value;
                lowest = Math.min(lowest, value);
                highest = Math.max(highest, value);
            }
        }

        double outcomes = (max - min + 1D) * (bonusMax - bonusMin + 1D);
        double average = sum / outcomes;
        double sd = Math.sqrt(amount * Math.max(0, sumOfSquares / outcomes - average * average));

        return ensureRange(lowest * amount, highest * amount, (int) Math.round(nextGaussian() * sd + average * amount));
    }

    private static double sumOfSquares(int max) {
        return max <= 0 ? 0 : max * (max + 1D) * (2D * max + 1) / 6;
    }

    private static double nextGaussian() {
        return ThreadLocalRandom.current().nextGaussian();
    }

    private static float nextFloat() {
        return ThreadLocalRandom.current().nextFloat();
    }

    private static int getAverage(int min, int max) {
        return (max + min) / 2;
    }

    private static int getSD(int max, int avg) {
        return (max - avg) / 3;
    }

    private static int ensureRange(int min, int max, int num) {
        return Math.min(max, Math.max(min, num));
    }

}
