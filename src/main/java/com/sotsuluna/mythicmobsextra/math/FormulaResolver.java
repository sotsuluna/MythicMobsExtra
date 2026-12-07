package com.sotsuluna.mythicmobsextra.math;

import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.placeholders.PlaceholderString;
import io.lumine.mythic.bukkit.BukkitAdapter;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves MythicMobs placeholders (<modifier.*>, <caster.*>, <target.*>),
 * built-in MythicMobsExtra tokens, and PlaceholderAPI (%...%), then evaluates
 * the resulting expression using MathEvaluator.
 */
public final class FormulaResolver {

    private static final Pattern MM_TOKEN_PATTERN = Pattern.compile("<([^<>]+)>");

    private FormulaResolver() {
    }

    public static double eval(String rawFormula, SkillMetadata data, AbstractEntity target, double fallback) {
        if (rawFormula == null || rawFormula.isBlank()) {
            return fallback;
        }
        String resolved = resolvePlaceholders(rawFormula, data, target);
        try {
            return MathEvaluator.evaluate(resolved);
        } catch (Exception ex) {
            return fallback;
        }
    }

    public static String resolvePlaceholders(String input, SkillMetadata data, AbstractEntity target) {
        if (input == null || input.isEmpty()) {
            return "";
        }

        // Resolve each <...> token individually so MythicMobs Free does not fail on math operators
        Matcher matcher = MM_TOKEN_PATTERN.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String fullToken = matcher.group(0);
            String inner = matcher.group(1).toLowerCase(Locale.ROOT);
            String replacement = resolveBuiltInToken(inner, data, target);

            if (replacement == null && data != null) {
                try {
                    PlaceholderString ps = PlaceholderString.of(fullToken);
                    String mmVal = (target != null) ? ps.get(data, target) : ps.get(data);
                    if (mmVal != null && !mmVal.equals(fullToken)) {
                        replacement = mmVal;
                    }
                } catch (Exception ignored) {
                }
            }

            if (replacement == null) {
                replacement = "0";
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        String result = sb.toString();

        // PlaceholderAPI support if installed
        if (result.indexOf('%') >= 0 && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            Player papiPlayer = pickPlayer(data, target);
            result = PlaceholderAPI.setPlaceholders(papiPlayer, result);
        }

        return result;
    }

    private static String resolveBuiltInToken(String token, SkillMetadata data, AbstractEntity target) {
        LivingEntity casterLiving = (data != null && data.getCaster() != null && data.getCaster().getEntity() != null)
                ? asLiving(data.getCaster().getEntity()) : null;
        LivingEntity targetLiving = (target != null) ? asLiving(target) : null;

        return switch (token) {
            case "caster.hp" -> casterLiving != null ? num(casterLiving.getHealth()) : null;
            case "caster.maxhp" -> casterLiving != null ? num(maxHp(casterLiving)) : null;
            case "caster.hp_percent", "mme.caster_hp_percent" ->
                    casterLiving != null ? num(hpPercent(casterLiving)) : null;
            case "target.hp" -> targetLiving != null ? num(targetLiving.getHealth()) : null;
            case "target.maxhp" -> targetLiving != null ? num(maxHp(targetLiving)) : null;
            case "target.hp_percent", "mme.target_hp_percent" ->
                    targetLiving != null ? num(hpPercent(targetLiving)) : null;
            case "mme.nearby_players" -> {
                Entity ref = casterLiving != null ? casterLiving : targetLiving;
                if (ref == null) yield "1";
                long count = countNearbyPlayers(ref, 32.0);
                yield String.valueOf(Math.max(1L, count));
            }
            default -> null;
        };
    }

    public static long countNearbyPlayers(Entity center, double radius) {
        double rSq = radius * radius;
        long count = 0;
        for (Player p : center.getWorld().getPlayers()) {
            if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR || p.getGameMode() == GameMode.CREATIVE) {
                continue;
            }
            if (p.getLocation().distanceSquared(center.getLocation()) <= rSq) {
                count++;
            }
        }
        return count;
    }

    public static double maxHp(LivingEntity entity) {
        AttributeInstance attr = entity.getAttribute(Attribute.MAX_HEALTH);
        return attr != null ? attr.getValue() : 20.0;
    }

    public static double hpPercent(LivingEntity entity) {
        double max = maxHp(entity);
        return max <= 0.0 ? 0.0 : (entity.getHealth() / max) * 100.0;
    }

    private static LivingEntity asLiving(AbstractEntity ae) {
        Entity bukkit = BukkitAdapter.adapt(ae);
        return (bukkit instanceof LivingEntity le) ? le : null;
    }

    private static Player pickPlayer(SkillMetadata data, AbstractEntity target) {
        if (target != null && BukkitAdapter.adapt(target) instanceof Player p) {
            return p;
        }
        if (data != null && data.getCaster() != null && data.getCaster().getEntity() != null
                && BukkitAdapter.adapt(data.getCaster().getEntity()) instanceof Player p) {
            return p;
        }
        return null;
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }
}
