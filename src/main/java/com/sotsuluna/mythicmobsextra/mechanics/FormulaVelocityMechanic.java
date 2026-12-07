package com.sotsuluna.mythicmobsextra.mechanics;

import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.ITargetedEntitySkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;

import java.util.Locale;

/**
 * mme:velocity{x=0;y=0.5;z=0;mode=ADD|SET;relative=false;forward=0;up=0}
 */
public class FormulaVelocityMechanic implements ITargetedEntitySkill {

    private final String xFormula;
    private final String yFormula;
    private final String zFormula;
    private final String forwardFormula;
    private final String upFormula;
    private final boolean relative;
    private final String mode;

    public FormulaVelocityMechanic(MythicLineConfig mlc) {
        this.xFormula = mlc.getString(new String[]{"x"}, "0");
        this.yFormula = mlc.getString(new String[]{"y"}, "0");
        this.zFormula = mlc.getString(new String[]{"z"}, "0");
        this.forwardFormula = mlc.getString(new String[]{"forward", "f"}, "0");
        this.upFormula = mlc.getString(new String[]{"up", "u"}, "0");
        this.relative = mlc.getBoolean(new String[]{"relative", "rel"}, false);
        this.mode = mlc.getString(new String[]{"mode", "m"}, "ADD").toUpperCase(Locale.ROOT);
    }

    @Override
    public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
        Entity bukkitTarget = BukkitAdapter.adapt(target);
        if (bukkitTarget == null || !bukkitTarget.isValid()) {
            return SkillResult.INVALID_TARGET;
        }

        Vector delta;
        if (relative) {
            double forward = FormulaResolver.eval(forwardFormula, data, target, 0.0);
            double up = FormulaResolver.eval(upFormula, data, target, 0.0);
            Entity caster = (data.getCaster() != null && data.getCaster().getEntity() != null)
                    ? BukkitAdapter.adapt(data.getCaster().getEntity()) : bukkitTarget;

            Vector dir = bukkitTarget.getLocation().toVector().subtract(caster.getLocation().toVector());
            dir.setY(0);
            if (dir.lengthSquared() < 1e-6) {
                dir = caster.getLocation().getDirection().setY(0);
            }
            if (dir.lengthSquared() < 1e-6) {
                dir = new Vector(0, 0, 1);
            }
            dir.normalize();
            delta = dir.multiply(forward).setY(up);
        } else {
            double x = FormulaResolver.eval(xFormula, data, target, 0.0);
            double y = FormulaResolver.eval(yFormula, data, target, 0.0);
            double z = FormulaResolver.eval(zFormula, data, target, 0.0);
            delta = new Vector(x, y, z);
        }

        if ("SET".equals(mode)) {
            bukkitTarget.setVelocity(delta);
        } else {
            bukkitTarget.setVelocity(bukkitTarget.getVelocity().add(delta));
        }
        return SkillResult.SUCCESS;
    }
}
