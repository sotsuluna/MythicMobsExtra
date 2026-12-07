package com.sotsuluna.mythicmobsextra.conditions;

import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.conditions.IEntityCondition;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

/**
 * mme:hppercent{v="<50"} or mme:hppercent{min=25;max=75}
 */
public class HpPercentCondition implements IEntityCondition {

    private final String expr;
    private final Double min;
    private final Double max;

    public HpPercentCondition(MythicLineConfig mlc) {
        this.expr = mlc.getString(new String[]{"value", "v", "amount", "a"}, "");
        String minStr = mlc.getString(new String[]{"min"}, "");
        String maxStr = mlc.getString(new String[]{"max"}, "");
        this.min = minStr.isBlank() ? null : Double.parseDouble(minStr);
        this.max = maxStr.isBlank() ? null : Double.parseDouble(maxStr);
    }

    @Override
    public boolean check(AbstractEntity target) {
        Entity bukkit = BukkitAdapter.adapt(target);
        if (!(bukkit instanceof LivingEntity living) || living.isDead()) {
            return false;
        }
        double pct = FormulaResolver.hpPercent(living);
        if (min != null && pct < min) return false;
        if (max != null && pct > max) return false;
        if (!expr.isBlank()) {
            return ConditionCompareHelper.matches(pct, expr);
        }
        return true;
    }
}
