package com.sotsuluna.mythicmobsextra.conditions;

import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.conditions.IEntityCondition;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.entity.Entity;

/**
 * mme:nearbyplayers{radius=32;v=">=2"} or mme:nearbyplayers{r=32;min=2;max=5}
 */
public class NearbyPlayersCondition implements IEntityCondition {

    private final double radius;
    private final String expr;
    private final Integer min;
    private final Integer max;

    public NearbyPlayersCondition(MythicLineConfig mlc) {
        this.radius = mlc.getDouble(new String[]{"radius", "r"}, 32.0);
        this.expr = mlc.getString(new String[]{"value", "v", "amount", "a"}, "");
        String minStr = mlc.getString(new String[]{"min"}, "");
        String maxStr = mlc.getString(new String[]{"max"}, "");
        this.min = minStr.isBlank() ? null : Integer.parseInt(minStr);
        this.max = maxStr.isBlank() ? null : Integer.parseInt(maxStr);
    }

    @Override
    public boolean check(AbstractEntity target) {
        Entity bukkit = BukkitAdapter.adapt(target);
        if (bukkit == null) return false;

        long count = FormulaResolver.countNearbyPlayers(bukkit, radius);
        if (min != null && count < min) return false;
        if (max != null && count > max) return false;
        if (!expr.isBlank()) {
            return ConditionCompareHelper.matches(count, expr);
        }
        return count > 0;
    }
}
