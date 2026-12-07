package com.sotsuluna.mythicmobsextra.mechanics;

import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.ITargetedEntitySkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

/**
 * mme:heal{a="<modifier.heal> * 1.2";percent=false;overheal=false;maxoverheal=20}
 */
public class FormulaHealMechanic implements ITargetedEntitySkill {

    private final String amountFormula;
    private final boolean percent;
    private final boolean overheal;
    private final String maxOverhealFormula;

    public FormulaHealMechanic(MythicLineConfig mlc) {
        this.amountFormula = mlc.getString(new String[]{"amount", "a", "heal", "h"}, "5.0");
        this.percent = mlc.getBoolean(new String[]{"percent", "p"}, false);
        this.overheal = mlc.getBoolean(new String[]{"overheal", "oh"}, false);
        this.maxOverhealFormula = mlc.getString(new String[]{"maxoverheal", "moh"}, "20.0");
    }

    @Override
    public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
        Entity bukkitTarget = BukkitAdapter.adapt(target);
        if (!(bukkitTarget instanceof LivingEntity living) || living.isDead()) {
            return SkillResult.INVALID_TARGET;
        }

        double raw = FormulaResolver.eval(amountFormula, data, target, 0.0);
        if (raw <= 0.0) {
            return SkillResult.CONDITION_FAILED;
        }

        double maxHp = FormulaResolver.maxHp(living);
        double healAmount = percent ? maxHp * (raw / 100.0) : raw;

        double current = living.getHealth();
        double next = current + healAmount;

        if (next <= maxHp) {
            living.setHealth(next);
        } else {
            living.setHealth(maxHp);
            if (overheal) {
                double overflow = next - maxHp;
                double cap = Math.max(0.0, FormulaResolver.eval(maxOverhealFormula, data, target, 20.0));
                double nextAbs = Math.min(cap, living.getAbsorptionAmount() + overflow);
                living.setAbsorptionAmount(nextAbs);
            }
        }
        return SkillResult.SUCCESS;
    }
}
