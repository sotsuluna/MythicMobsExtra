package com.sotsuluna.mythicmobsextra.conditions;

import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.conditions.IEntityCondition;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;
import java.util.Set;

/**
 * mme:haseffect{type=POISON|NEGATIVE|ANY}
 */
public class HasEffectCondition implements IEntityCondition {

    private static final Set<PotionEffectType> NEGATIVE = Set.of(
            PotionEffectType.SLOWNESS, PotionEffectType.MINING_FATIGUE, PotionEffectType.INSTANT_DAMAGE,
            PotionEffectType.NAUSEA, PotionEffectType.BLINDNESS, PotionEffectType.HUNGER,
            PotionEffectType.WEAKNESS, PotionEffectType.POISON, PotionEffectType.WITHER,
            PotionEffectType.LEVITATION, PotionEffectType.UNLUCK, PotionEffectType.DARKNESS
    );

    private final String mode;
    private final PotionEffectType explicitType;

    public HasEffectCondition(MythicLineConfig mlc) {
        String raw = mlc.getString(new String[]{"type", "t", "effect"}, "NEGATIVE").trim();
        String upper = raw.toUpperCase(Locale.ROOT);
        if ("NEGATIVE".equals(upper) || "ANY".equals(upper)) {
            this.mode = upper;
            this.explicitType = null;
        } else {
            this.mode = "EXPLICIT";
            PotionEffectType t = Registry.EFFECT.get(NamespacedKey.minecraft(raw.toLowerCase(Locale.ROOT)));
            if (t == null) t = PotionEffectType.getByName(upper);
            this.explicitType = t;
        }
    }

    @Override
    public boolean check(AbstractEntity target) {
        Entity bukkit = BukkitAdapter.adapt(target);
        if (!(bukkit instanceof LivingEntity living)) return false;

        if ("ANY".equals(mode)) {
            return !living.getActivePotionEffects().isEmpty();
        }
        if ("NEGATIVE".equals(mode)) {
            for (PotionEffect pe : living.getActivePotionEffects()) {
                if (NEGATIVE.contains(pe.getType())) return true;
            }
            return false;
        }
        return explicitType != null && living.hasPotionEffect(explicitType);
    }
}
