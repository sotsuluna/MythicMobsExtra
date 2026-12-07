package com.sotsuluna.mythicmobsextra.mechanics;

import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.ITargetedEntitySkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Replacement for MythicMobs cure/removepotion (unavailable in Free).
 * mme:cure{type=NEGATIVE|POSITIVE|ALL|POISON,WITHER;max=0}
 */
public class CureMechanic implements ITargetedEntitySkill {

    private static final Set<PotionEffectType> NEGATIVE_TYPES = Set.of(
            PotionEffectType.SLOWNESS,
            PotionEffectType.MINING_FATIGUE,
            PotionEffectType.INSTANT_DAMAGE,
            PotionEffectType.NAUSEA,
            PotionEffectType.BLINDNESS,
            PotionEffectType.HUNGER,
            PotionEffectType.WEAKNESS,
            PotionEffectType.POISON,
            PotionEffectType.WITHER,
            PotionEffectType.LEVITATION,
            PotionEffectType.UNLUCK,
            PotionEffectType.DARKNESS,
            PotionEffectType.OOZING,
            PotionEffectType.WEAVING,
            PotionEffectType.INFESTED,
            PotionEffectType.WIND_CHARGED,
            PotionEffectType.BAD_OMEN,
            PotionEffectType.RAID_OMEN,
            PotionEffectType.TRIAL_OMEN
    );

    private final String mode;
    private final Set<PotionEffectType> explicitTypes;
    private final int maxRemove;

    public CureMechanic(MythicLineConfig mlc) {
        String rawType = mlc.getString(new String[]{"type", "t", "effects"}, "NEGATIVE").trim();
        this.maxRemove = mlc.getInteger(new String[]{"max", "limit"}, 0);

        String upper = rawType.toUpperCase(Locale.ROOT);
        if ("NEGATIVE".equals(upper) || "POSITIVE".equals(upper) || "ALL".equals(upper)) {
            this.mode = upper;
            this.explicitTypes = Set.of();
        } else {
            this.mode = "LIST";
            this.explicitTypes = new HashSet<>();
            for (String part : rawType.split(",")) {
                String clean = part.trim().toLowerCase(Locale.ROOT);
                if (clean.isEmpty()) continue;
                PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(clean));
                if (type == null) {
                    type = PotionEffectType.getByName(clean.toUpperCase(Locale.ROOT));
                }
                if (type != null) {
                    explicitTypes.add(type);
                }
            }
        }
    }

    @Override
    public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
        Entity bukkitTarget = BukkitAdapter.adapt(target);
        if (!(bukkitTarget instanceof LivingEntity living) || living.isDead()) {
            return SkillResult.INVALID_TARGET;
        }

        List<PotionEffectType> toRemove = new ArrayList<>();
        for (PotionEffect effect : living.getActivePotionEffects()) {
            PotionEffectType type = effect.getType();
            boolean match = switch (mode) {
                case "ALL" -> true;
                case "NEGATIVE" -> NEGATIVE_TYPES.contains(type);
                case "POSITIVE" -> !NEGATIVE_TYPES.contains(type);
                default -> explicitTypes.contains(type);
            };
            if (match) {
                toRemove.add(type);
            }
        }

        if (toRemove.isEmpty()) {
            return SkillResult.CONDITION_FAILED;
        }

        int removed = 0;
        for (PotionEffectType type : toRemove) {
            if (maxRemove > 0 && removed >= maxRemove) break;
            living.removePotionEffect(type);
            removed++;
        }
        return SkillResult.SUCCESS;
    }
}
