package com.sotsuluna.mythicmobsextra.conditions;

import com.sotsuluna.mythicmobsextra.MythicMobsExtraPlugin;
import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.conditions.IEntityCondition;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataType;

/**
 * mme:phase{v="==2"} or mme:phase{phase=2} or mme:phase{min=2}
 */
public class BossPhaseCondition implements IEntityCondition {

    private final NamespacedKey phaseKey;
    private final String expr;
    private final Integer min;

    public BossPhaseCondition(MythicMobsExtraPlugin plugin, MythicLineConfig mlc) {
        this.phaseKey = plugin.getPhaseKey();
        this.expr = mlc.getString(new String[]{"value", "v", "phase", "p"}, "");
        String minStr = mlc.getString(new String[]{"min"}, "");
        this.min = minStr.isBlank() ? null : Integer.parseInt(minStr);
    }

    @Override
    public boolean check(AbstractEntity target) {
        Entity bukkit = BukkitAdapter.adapt(target);
        if (bukkit == null) return false;

        int phase = bukkit.getPersistentDataContainer().getOrDefault(phaseKey, PersistentDataType.INTEGER, 0);
        if (min != null && phase < min) return false;
        if (!expr.isBlank()) {
            return ConditionCompareHelper.matches(phase, expr);
        }
        return phase > 0;
    }
}
