package com.sotsuluna.mythicmobsextra.mechanics;

import com.sotsuluna.mythicmobsextra.MythicMobsExtraPlugin;
import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import com.sotsuluna.mythicmobsextra.math.MathEvaluator;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.INoTargetSkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataType;

/**
 * Scales a boss mob's MaxHP dynamically based on nearby players.
 * mme:scale{radius=40;multiplier="1 + 0.5 * (players - 1)";minPlayers=1;maxPlayers=10}
 */
public class BossScaleMechanic implements INoTargetSkill {

    private final NamespacedKey scaledKey;
    private final double radius;
    private final String multiplierFormula;
    private final int minPlayers;
    private final int maxPlayers;

    public BossScaleMechanic(MythicMobsExtraPlugin plugin, MythicLineConfig mlc) {
        this.scaledKey = new NamespacedKey(plugin, "scaled");
        this.radius = mlc.getDouble(new String[]{"radius", "r"}, 40.0);
        this.multiplierFormula = mlc.getString(new String[]{"multiplier", "mult", "m"}, "1 + 0.5 * (players - 1)");
        this.minPlayers = Math.max(1, mlc.getInteger(new String[]{"minplayers", "min"}, 1));
        this.maxPlayers = Math.max(this.minPlayers, mlc.getInteger(new String[]{"maxplayers", "max"}, 10));
    }

    @Override
    public SkillResult cast(SkillMetadata data) {
        Entity caster = (data.getCaster() != null && data.getCaster().getEntity() != null)
                ? BukkitAdapter.adapt(data.getCaster().getEntity()) : null;
        if (!(caster instanceof LivingEntity living) || living.isDead()) {
            return SkillResult.INVALID_TARGET;
        }

        if (living.getPersistentDataContainer().has(scaledKey, PersistentDataType.BYTE)) {
            return SkillResult.CONDITION_FAILED;
        }

        long rawCount = FormulaResolver.countNearbyPlayers(living, radius);
        long clamped = Math.max(minPlayers, Math.min(maxPlayers, rawCount));

        String resolved = multiplierFormula
                .replace("players", String.valueOf(clamped))
                .replace("<players>", String.valueOf(clamped));
        resolved = FormulaResolver.resolvePlaceholders(resolved, data, null);

        double mult;
        try {
            mult = Math.max(0.1, MathEvaluator.evaluate(resolved));
        } catch (Exception e) {
            mult = 1.0;
        }

        AttributeInstance maxAttr = living.getAttribute(Attribute.MAX_HEALTH);
        if (maxAttr != null) {
            double oldMax = maxAttr.getBaseValue();
            double newMax = Math.max(1.0, oldMax * mult);
            double ratio = oldMax > 0.0 ? living.getHealth() / oldMax : 1.0;
            maxAttr.setBaseValue(newMax);
            living.setHealth(Math.min(newMax, Math.max(1.0, newMax * ratio)));
        }

        living.getPersistentDataContainer().set(scaledKey, PersistentDataType.BYTE, (byte) 1);
        return SkillResult.SUCCESS;
    }
}
