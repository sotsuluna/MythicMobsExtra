package com.sotsuluna.mythicmobsextra.mechanics;

import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.ITargetedEntitySkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * mme:damage{a="<modifier.damage> * 0.5";pi=true;type=PHYSICAL|MAGIC|TRUE;kb=true;critchance=0;critmult=1.5}
 */
public class FormulaDamageMechanic implements ITargetedEntitySkill {

    private final String amountFormula;
    private final boolean preventImmunity;
    private final boolean ignoreArmor;
    private final boolean knockback;
    private final String damageType;
    private final String critChanceFormula;
    private final String critMultFormula;

    public FormulaDamageMechanic(MythicLineConfig mlc) {
        this.amountFormula = mlc.getString(new String[]{"amount", "a", "damage", "d"}, "1.0");
        this.preventImmunity = mlc.getBoolean(new String[]{"preventimmunity", "pi", "pk"}, false);
        this.ignoreArmor = mlc.getBoolean(new String[]{"ignorearmor", "ia"}, false);
        this.knockback = mlc.getBoolean(new String[]{"knockback", "kb"}, true);
        this.damageType = mlc.getString(new String[]{"type", "t"}, "PHYSICAL").toUpperCase(Locale.ROOT);
        this.critChanceFormula = mlc.getString(new String[]{"critchance", "cc"}, "0");
        this.critMultFormula = mlc.getString(new String[]{"critmult", "cm"}, "1.5");
    }

    @Override
    public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
        Entity bukkitTarget = BukkitAdapter.adapt(target);
        if (!(bukkitTarget instanceof LivingEntity livingTarget) || livingTarget.isDead()) {
            return SkillResult.INVALID_TARGET;
        }

        double amount = FormulaResolver.eval(amountFormula, data, target, 0.0);
        if (amount <= 0.0) {
            return SkillResult.CONDITION_FAILED;
        }

        double critChance = FormulaResolver.eval(critChanceFormula, data, target, 0.0);
        if (critChance > 0.0 && ThreadLocalRandom.current().nextDouble() < critChance) {
            double critMult = FormulaResolver.eval(critMultFormula, data, target, 1.5);
            amount *= Math.max(1.0, critMult);
        }

        Entity casterEntity = (data.getCaster() != null && data.getCaster().getEntity() != null)
                ? BukkitAdapter.adapt(data.getCaster().getEntity())
                : null;

        int savedNoDamageTicks = livingTarget.getNoDamageTicks();
        if (preventImmunity) {
            livingTarget.setNoDamageTicks(0);
        }

        Vector savedVel = knockback ? null : livingTarget.getVelocity().clone();

        if (ignoreArmor || "TRUE".equals(damageType)) {
            DamageSource.Builder builder = DamageSource.builder(DamageType.GENERIC_KILL);
            if (casterEntity != null) {
                builder.withCausingEntity(casterEntity).withDirectEntity(casterEntity);
            }
            livingTarget.damage(amount, builder.build());
        } else if ("MAGIC".equals(damageType)) {
            DamageSource.Builder builder = DamageSource.builder(DamageType.MAGIC);
            if (casterEntity != null) {
                builder.withCausingEntity(casterEntity).withDirectEntity(casterEntity);
            }
            livingTarget.damage(amount, builder.build());
        } else {
            if (casterEntity != null) {
                livingTarget.damage(amount, casterEntity);
            } else {
                livingTarget.damage(amount);
            }
        }

        if (!knockback && savedVel != null && !livingTarget.isDead()) {
            livingTarget.setVelocity(savedVel);
        }
        if (preventImmunity && !livingTarget.isDead()) {
            livingTarget.setNoDamageTicks(0);
        } else if (savedNoDamageTicks > 0 && !livingTarget.isDead()) {
            // Preserve default behavior
        }

        return SkillResult.SUCCESS;
    }
}
