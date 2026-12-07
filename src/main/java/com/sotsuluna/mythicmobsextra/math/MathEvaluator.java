package com.sotsuluna.mythicmobsextra.math;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Pure Java recursive-descent math expression evaluator.
 * Supports +, -, *, /, %, ^, parentheses, unary +/-, and common functions:
 * min, max, clamp, floor, ceil, round, abs, sqrt, rand.
 */
public final class MathEvaluator {

    private final String expr;
    private int pos = -1;
    private int ch;

    private MathEvaluator(String expr) {
        this.expr = expr;
    }

    public static double evaluate(String expression) {
        if (expression == null || expression.isBlank()) {
            return 0.0;
        }
        MathEvaluator parser = new MathEvaluator(expression.trim());
        parser.nextChar();
        double value = parser.parseExpression();
        if (parser.pos < parser.expr.length()) {
            throw new IllegalArgumentException("Unexpected character '" + (char) parser.ch + "' at pos " + parser.pos + " in: " + expression);
        }
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0;
        }
        return value;
    }

    private void nextChar() {
        pos++;
        ch = (pos < expr.length()) ? expr.charAt(pos) : -1;
    }

    private void skipWhitespace() {
        while (ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n') {
            nextChar();
        }
    }

    private boolean eat(int charToEat) {
        skipWhitespace();
        if (ch == charToEat) {
            nextChar();
            return true;
        }
        return false;
    }

    private double parseExpression() {
        double x = parseTerm();
        for (;;) {
            if (eat('+')) {
                x += parseTerm();
            } else if (eat('-')) {
                x -= parseTerm();
            } else {
                return x;
            }
        }
    }

    private double parseTerm() {
        double x = parsePower();
        for (;;) {
            if (eat('*')) {
                x *= parsePower();
            } else if (eat('/')) {
                double denom = parsePower();
                x = (denom == 0.0) ? 0.0 : x / denom;
            } else if (eat('%')) {
                double denom = parsePower();
                x = (denom == 0.0) ? 0.0 : x % denom;
            } else {
                return x;
            }
        }
    }

    private double parsePower() {
        double x = parseFactor();
        if (eat('^')) {
            x = Math.pow(x, parsePower());
        }
        return x;
    }

    private double parseFactor() {
        if (eat('+')) {
            return parseFactor();
        }
        if (eat('-')) {
            return -parseFactor();
        }

        skipWhitespace();
        double x;
        int startPos = this.pos;

        if (eat('(')) {
            x = parseExpression();
            if (!eat(')')) {
                throw new IllegalArgumentException("Missing ')' in: " + expr);
            }
        } else if ((ch >= '0' && ch <= '9') || ch == '.') {
            while ((ch >= '0' && ch <= '9') || ch == '.') {
                nextChar();
            }
            String numStr = expr.substring(startPos, this.pos);
            x = Double.parseDouble(numStr);
        } else if (Character.isLetter(ch) || ch == '_') {
            while (Character.isLetterOrDigit(ch) || ch == '_') {
                nextChar();
            }
            String name = expr.substring(startPos, this.pos).toLowerCase();
            if (eat('(')) {
                List<Double> args = new ArrayList<>();
                if (!eat(')')) {
                    do {
                        args.add(parseExpression());
                    } while (eat(','));
                    if (!eat(')')) {
                        throw new IllegalArgumentException("Missing ')' after function args in: " + expr);
                    }
                }
                x = applyFunction(name, args);
            } else {
                x = switch (name) {
                    case "pi" -> Math.PI;
                    case "e" -> Math.E;
                    default -> throw new IllegalArgumentException("Unknown identifier '" + name + "' in: " + expr);
                };
            }
        } else {
            throw new IllegalArgumentException("Unexpected character '" + (char) ch + "' in: " + expr);
        }
        return x;
    }

    private double applyFunction(String name, List<Double> args) {
        return switch (name) {
            case "abs" -> Math.abs(reqArg(name, args, 0));
            case "floor" -> Math.floor(reqArg(name, args, 0));
            case "ceil" -> Math.ceil(reqArg(name, args, 0));
            case "round" -> (double) Math.round(reqArg(name, args, 0));
            case "sqrt" -> Math.sqrt(Math.max(0.0, reqArg(name, args, 0)));
            case "min" -> {
                double m = reqArg(name, args, 0);
                for (int i = 1; i < args.size(); i++) m = Math.min(m, args.get(i));
                yield m;
            }
            case "max" -> {
                double m = reqArg(name, args, 0);
                for (int i = 1; i < args.size(); i++) m = Math.max(m, args.get(i));
                yield m;
            }
            case "clamp" -> {
                double val = reqArg(name, args, 0);
                double lo = reqArg(name, args, 1);
                double hi = reqArg(name, args, 2);
                yield Math.max(lo, Math.min(hi, val));
            }
            case "rand" -> {
                if (args.isEmpty()) yield ThreadLocalRandom.current().nextDouble();
                if (args.size() == 1) yield ThreadLocalRandom.current().nextDouble(Math.max(0.0001, args.get(0)));
                double lo = args.get(0);
                double hi = args.get(1);
                yield (hi <= lo) ? lo : ThreadLocalRandom.current().nextDouble(lo, hi);
            }
            default -> throw new IllegalArgumentException("Unknown function '" + name + "' in: " + expr);
        };
    }

    private double reqArg(String name, List<Double> args, int idx) {
        if (idx >= args.size()) {
            throw new IllegalArgumentException("Function '" + name + "' requires at least " + (idx + 1) + " arguments");
        }
        return args.get(idx);
    }
}
