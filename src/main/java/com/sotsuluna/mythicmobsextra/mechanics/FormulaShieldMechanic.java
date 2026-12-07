package com.sotsuluna.mythicmobsextra.mechanics;

import com.sotsuluna.mythicmobsextra.MythicMobsExtraPlugin;
import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.ITargetedEntitySkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

/**
 * Purpur 1.21.11-safe absorption shield mechanic.
 * mme:shield{a="<modifier.shield> * 1.0";duration=100;stack=false}
 */
public class FormulaShieldMechanic implements ITargetedEntitySkill {

    private final MythicMobsExtraPlugin plugin;
    private final String amountFormula;
    private final String durationFormula;
    private final boolean stack;

    public FormulaShieldMechanic(MythicMobsExtraPlugin plugin, MythicLineConfig mlc) {
        this.plugin = plugin;
        this.amountFormula = mlc.getString(new String[]{"amount", "a", "shield", "s"}, "10.0");
        this.durationFormula = mlc.getString(new String[]{"duration", "d", "ticks"}, "100");
        this.stack = mlc.getBoolean(new String[]{"stack"}, false);
    }

    @Override
    public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
        Entity bukkitTarget = BukkitAdapter.adapt(target);
        if (!(bukkitTarget instanceof LivingEntity living) || living.isDead()) {
            return SkillResult.INVALID_TARGET;
        }

        double shield = Math.max(0.0, FormulaResolver.eval(amountFormula, data, target, 0.0));
        long duration = Math.max(1L, Math.round(FormulaResolver.eval(durationFormula, data, target, 100.0)));
        if (shield <= 0.0) {
            return SkillResult.CONDITION_FAILED;
        }

        double prev = living.getAbsorptionAmount();
        double added;
        if (stack) {
            living.setAbsorptionAmount(prev + shield);
            added = shield;
        } else {
            double targetAbs = Math.max(prev, shield);
            added = Math.max(0.0, targetAbs - prev);
            living.setAbsorptionAmount(targetAbs);
        }

        if (added > 0.0) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (living.isValid() && !living.isDead()) {
                    living.setAbsorptionAmount(Math.max(0.0, living.getAbsorptionAmount() - added));
                }
            }, duration);
        }

        return SkillResult.SUCCESS;
    }
}
