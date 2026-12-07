package com.sotsuluna.mythicmobsextra.conditions;

import com.sotsuluna.mythicmobsextra.math.MathEvaluator;

/**
 * Parses comparison strings like "<50", ">=25", "=2", "20..50", "20to50", or single numbers.
 */
public final class ConditionCompareHelper {

    private ConditionCompareHelper() {
    }

    public static boolean matches(double actual, String expr) {
        if (expr == null || expr.isBlank()) {
            return true;
        }
        String s = expr.trim();
        if (s.contains("..")) {
            String[] parts = s.split("\\.\\.", 2);
            double lo = MathEvaluator.evaluate(parts[0]);
            double hi = MathEvaluator.evaluate(parts[1]);
            return actual >= lo && actual <= hi;
        }
        if (s.toLowerCase().contains("to")) {
            String[] parts = s.toLowerCase().split("to", 2);
            double lo = MathEvaluator.evaluate(parts[0]);
            double hi = MathEvaluator.evaluate(parts[1]);
            return actual >= lo && actual <= hi;
        }
        if (s.startsWith("<=")) return actual <= MathEvaluator.evaluate(s.substring(2));
        if (s.startsWith(">=")) return actual >= MathEvaluator.evaluate(s.substring(2));
        if (s.startsWith("==")) return Math.abs(actual - MathEvaluator.evaluate(s.substring(2))) < 1e-6;
        if (s.startsWith("!=")) return Math.abs(actual - MathEvaluator.evaluate(s.substring(2))) >= 1e-6;
        if (s.startsWith("<")) return actual < MathEvaluator.evaluate(s.substring(1));
        if (s.startsWith(">")) return actual > MathEvaluator.evaluate(s.substring(1));
        if (s.startsWith("=")) return Math.abs(actual - MathEvaluator.evaluate(s.substring(1))) < 1e-6;

        return Math.abs(actual - MathEvaluator.evaluate(s)) < 1e-6;
    }

    public static boolean compareOp(double left, String op, double right) {
        return switch (op.trim()) {
            case "<" -> left < right;
            case "<=" -> left <= right;
            case ">" -> left > right;
            case ">=" -> left >= right;
            case "=", "==" -> Math.abs(left - right) < 1e-6;
            case "!=", "<>" -> Math.abs(left - right) >= 1e-6;
            default -> false;
        };
    }
}
