package com.sotsuluna.mythicmobsextra.mechanics;

import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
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

import java.util.Locale;

/**
 * mme:potion{type=SPEED;duration="100 + <caster.level> * 2";amplifier="floor(<caster.level> / 10)";particles=true}
 */
public class FormulaPotionMechanic implements ITargetedEntitySkill {

    private final PotionEffectType effectType;
    private final String durationFormula;
    private final String amplifierFormula;
    private final boolean ambient;
    private final boolean particles;
    private final boolean icon;

    public FormulaPotionMechanic(MythicLineConfig mlc) {
        String rawType = mlc.getString(new String[]{"type", "t", "effect"}, "SPEED").trim();
        PotionEffectType found = Registry.EFFECT.get(NamespacedKey.minecraft(rawType.toLowerCase(Locale.ROOT)));
        if (found == null) {
            found = PotionEffectType.getByName(rawType.toUpperCase(Locale.ROOT));
        }
        this.effectType = found;
        this.durationFormula = mlc.getString(new String[]{"duration", "d", "ticks"}, "100");
        this.amplifierFormula = mlc.getString(new String[]{"amplifier", "amp", "level", "l"}, "0");
        this.ambient = mlc.getBoolean(new String[]{"ambient"}, false);
        this.particles = mlc.getBoolean(new String[]{"particles", "p"}, true);
        this.icon = mlc.getBoolean(new String[]{"icon", "i"}, true);
    }

    @Override
    public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
        if (effectType == null) {
            return SkillResult.INVALID_CONFIG;
        }
        Entity bukkitTarget = BukkitAdapter.adapt(target);
        if (!(bukkitTarget instanceof LivingEntity living) || living.isDead()) {
            return SkillResult.INVALID_TARGET;
        }

        int duration = Math.max(1, (int) Math.round(FormulaResolver.eval(durationFormula, data, target, 100.0)));
        int amplifier = Math.max(0, (int) Math.floor(FormulaResolver.eval(amplifierFormula, data, target, 0.0)));

        living.addPotionEffect(new PotionEffect(effectType, duration, amplifier, ambient, particles, icon));
        return SkillResult.SUCCESS;
    }
}
