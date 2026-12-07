package com.sotsuluna.mythicmobsextra.mechanics;

import com.sotsuluna.mythicmobsextra.MythicMobsExtraPlugin;
import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.adapters.AbstractLocation;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.ITargetedEntitySkill;
import io.lumine.mythic.api.skills.ITargetedLocationSkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import io.lumine.mythic.bukkit.MythicBukkit;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Boss AoE ground telegraph + delayed hit mechanic.
 * mme:telegraph{shape=CIRCLE|RING|CONE|LINE;radius=4;innerRadius=2;angle=90;length=10;width=2.5;delay=30;interval=5;color=#FF2222;hitColor=#FFAA00;damage="500";ignoreArmor=false;skill=""}
 */
public class TelegraphMechanic implements ITargetedLocationSkill, ITargetedEntitySkill {

    private final MythicMobsExtraPlugin plugin;
    private final String shape;
    private final String radiusFormula;
    private final String innerRadiusFormula;
    private final String angleFormula;
    private final String lengthFormula;
    private final String widthFormula;
    private final int delayTicks;
    private final int intervalTicks;
    private final Color telegraphColor;
    private final Color hitColor;
    private final String damageFormula;
    private final boolean ignoreArmor;
    private final Boolean targetPlayersOnly;
    private final String onHitSkill;

    public TelegraphMechanic(MythicMobsExtraPlugin plugin, MythicLineConfig mlc) {
        this.plugin = plugin;
        this.shape = mlc.getString(new String[]{"shape", "s"}, "CIRCLE").toUpperCase(Locale.ROOT);
        this.radiusFormula = mlc.getString(new String[]{"radius", "r"}, "4.0");
        this.innerRadiusFormula = mlc.getString(new String[]{"innerradius", "ir"}, "2.0");
        this.angleFormula = mlc.getString(new String[]{"angle", "a"}, "90.0");
        this.lengthFormula = mlc.getString(new String[]{"length", "l"}, "10.0");
        this.widthFormula = mlc.getString(new String[]{"width", "w"}, "2.5");
        this.delayTicks = Math.max(1, mlc.getInteger(new String[]{"delay", "d"}, 30));
        this.intervalTicks = Math.max(1, mlc.getInteger(new String[]{"interval", "i"}, 5));
        this.telegraphColor = parseHexColor(mlc.getString(new String[]{"color", "c"}, "#FF2222"), Color.fromRGB(255, 34, 34));
        this.hitColor = parseHexColor(mlc.getString(new String[]{"hitcolor", "hc"}, "#FFAA00"), Color.fromRGB(255, 170, 0));
        this.damageFormula = mlc.getString(new String[]{"damage", "dmg"}, "0");
        this.ignoreArmor = mlc.getBoolean(new String[]{"ignorearmor", "ia"}, false);
        this.targetPlayersOnly = mlc.getBooleanNullable(new String[]{"targetplayersonly", "playersonly"});
        this.onHitSkill = mlc.getString(new String[]{"skill", "onhitskill"}, "");
    }

    @Override
    public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
        Entity bukkit = BukkitAdapter.adapt(target);
        if (bukkit == null) return SkillResult.INVALID_TARGET;
        return startTelegraph(data, target, bukkit.getLocation().clone());
    }

    @Override
    public SkillResult castAtLocation(SkillMetadata data, AbstractLocation target) {
        Location loc = BukkitAdapter.adapt(target);
        if (loc == null || loc.getWorld() == null) return SkillResult.INVALID_TARGET;
        return startTelegraph(data, null, loc.clone());
    }

    private SkillResult startTelegraph(SkillMetadata data, AbstractEntity target, Location center) {
        Entity caster = (data.getCaster() != null && data.getCaster().getEntity() != null)
                ? BukkitAdapter.adapt(data.getCaster().getEntity()) : null;
        if (caster != null && center.getDirection().lengthSquared() < 1e-4) {
            center.setYaw(caster.getLocation().getYaw());
        } else if (caster != null && ("CONE".equals(shape) || "LINE".equals(shape))) {
            center.setYaw(caster.getLocation().getYaw());
        }

        double radius = Math.max(0.5, FormulaResolver.eval(radiusFormula, data, target, 4.0));
        double innerRadius = Math.max(0.0, FormulaResolver.eval(innerRadiusFormula, data, target, 2.0));
        double angleDeg = Math.max(5.0, Math.min(360.0, FormulaResolver.eval(angleFormula, data, target, 90.0)));
        double length = Math.max(1.0, FormulaResolver.eval(lengthFormula, data, target, 10.0));
        double width = Math.max(0.5, FormulaResolver.eval(widthFormula, data, target, 2.5));
        double damage = FormulaResolver.eval(damageFormula, data, target, 0.0);

        boolean playersOnly = targetPlayersOnly != null ? targetPlayersOnly : !(caster instanceof Player);
        Particle.DustOptions dust = new Particle.DustOptions(telegraphColor, 1.2f);
        Particle.DustOptions hitDust = new Particle.DustOptions(hitColor, 1.5f);

        final int[] elapsed = {0};
        final BukkitTask[] taskRef = new BukkitTask[1];

        taskRef[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (caster != null && !caster.isValid()) {
                if (taskRef[0] != null) taskRef[0].cancel();
                return;
            }

            if (elapsed[0] < delayTicks) {
                renderShape(center, radius, innerRadius, angleDeg, length, width, dust);
                elapsed[0] += intervalTicks;
                return;
            }

            // Detonate
            if (taskRef[0] != null) taskRef[0].cancel();
            renderShape(center, radius, innerRadius, angleDeg, length, width, hitDust);

            List<LivingEntity> victims = findVictims(center, caster, playersOnly, radius, innerRadius, angleDeg, length, width);
            for (LivingEntity victim : victims) {
                if (damage > 0.0) {
                    if (ignoreArmor) {
                        DamageSource.Builder b = DamageSource.builder(DamageType.GENERIC_KILL);
                        if (caster != null) b.withCausingEntity(caster).withDirectEntity(caster);
                        victim.damage(damage, b.build());
                    } else if (caster != null) {
                        victim.damage(damage, caster);
                    } else {
                        victim.damage(damage);
                    }
                }
                if (onHitSkill != null && !onHitSkill.isBlank() && caster != null) {
                    MythicBukkit.inst().getAPIHelper().castSkill(caster, onHitSkill, victim, center, null, null, 1.0f);
                }
            }
        }, 0L, intervalTicks);

        return SkillResult.SUCCESS;
    }

    private void renderShape(Location center, double radius, double innerRadius, double angleDeg,
                             double length, double width, Particle.DustOptions dust) {
        World world = center.getWorld();
        if (world == null) return;
        double y = center.getY() + 0.15;
        double yawRad = Math.toRadians(center.getYaw());
        Vector forward = new Vector(-Math.sin(yawRad), 0, Math.cos(yawRad)).normalize();
        Vector right = new Vector(forward.getZ(), 0, -forward.getX()).normalize();

        switch (shape) {
            case "RING" -> {
                spawnCircle(world, center.getX(), y, center.getZ(), radius, dust);
                if (innerRadius > 0.2) {
                    spawnCircle(world, center.getX(), y, center.getZ(), innerRadius, dust);
                }
            }
            case "CONE" -> {
                double halfRad = Math.toRadians(angleDeg / 2.0);
                int arcSteps = Math.max(8, (int) (angleDeg / 6.0));
                for (int i = 0; i <= arcSteps; i++) {
                    double a = -halfRad + (2.0 * halfRad * i / arcSteps);
                    Vector dir = rotateY(forward, a);
                    world.spawnParticle(Particle.DUST, center.getX() + dir.getX() * radius, y, center.getZ() + dir.getZ() * radius, 1, 0, 0, 0, 0, dust);
                }
                int sideSteps = Math.max(4, (int) (radius * 2));
                Vector leftEdge = rotateY(forward, -halfRad);
                Vector rightEdge = rotateY(forward, halfRad);
                for (int i = 1; i <= sideSteps; i++) {
                    double d = radius * i / sideSteps;
                    world.spawnParticle(Particle.DUST, center.getX() + leftEdge.getX() * d, y, center.getZ() + leftEdge.getZ() * d, 1, 0, 0, 0, 0, dust);
                    world.spawnParticle(Particle.DUST, center.getX() + rightEdge.getX() * d, y, center.getZ() + rightEdge.getZ() * d, 1, 0, 0, 0, 0, dust);
                }
            }
            case "LINE" -> {
                double halfW = width / 2.0;
                int lenSteps = Math.max(6, (int) (length * 2));
                for (int i = 0; i <= lenSteps; i++) {
                    double d = length * i / lenSteps;
                    double bx = center.getX() + forward.getX() * d;
                    double bz = center.getZ() + forward.getZ() * d;
                    world.spawnParticle(Particle.DUST, bx + right.getX() * halfW, y, bz + right.getZ() * halfW, 1, 0, 0, 0, 0, dust);
                    world.spawnParticle(Particle.DUST, bx - right.getX() * halfW, y, bz - right.getZ() * halfW, 1, 0, 0, 0, 0, dust);
                }
            }
            default -> spawnCircle(world, center.getX(), y, center.getZ(), radius, dust);
        }
    }

    private void spawnCircle(World world, double cx, double y, double cz, double radius, Particle.DustOptions dust) {
        int points = Math.max(16, (int) (radius * 8));
        for (int i = 0; i < points; i++) {
            double a = 2.0 * Math.PI * i / points;
            world.spawnParticle(Particle.DUST, cx + Math.cos(a) * radius, y, cz + Math.sin(a) * radius, 1, 0, 0, 0, 0, dust);
        }
    }

    private List<LivingEntity> findVictims(Location center, Entity caster, boolean playersOnly,
                                           double radius, double innerRadius, double angleDeg, double length, double width) {
        List<LivingEntity> out = new ArrayList<>();
        World world = center.getWorld();
        if (world == null) return out;

        double maxRange = "LINE".equals(shape) ? Math.hypot(length, width) + 1.0 : radius + 1.0;
        double yawRad = Math.toRadians(center.getYaw());
        Vector forward = new Vector(-Math.sin(yawRad), 0, Math.cos(yawRad)).normalize();
        Vector right = new Vector(forward.getZ(), 0, -forward.getX()).normalize();
        double halfAngleRad = Math.toRadians(angleDeg / 2.0);

        for (Entity e : world.getNearbyEntities(center, maxRange, 4.0, maxRange)) {
            if (!(e instanceof LivingEntity le) || le.isDead() || e.equals(caster)) continue;
            if (playersOnly && !(e instanceof Player)) continue;
            if (!playersOnly && (e instanceof Player) && caster instanceof Player && e.equals(caster)) continue;

            double dx = e.getLocation().getX() - center.getX();
            double dz = e.getLocation().getZ() - center.getZ();
            double horizDist = Math.hypot(dx, dz);

            boolean hit = switch (shape) {
                case "RING" -> horizDist <= radius && horizDist >= innerRadius;
                case "CONE" -> {
                    if (horizDist > radius) yield false;
                    if (horizDist < 0.2) yield true;
                    Vector toTarget = new Vector(dx / horizDist, 0, dz / horizDist);
                    double dot = Math.max(-1.0, Math.min(1.0, forward.dot(toTarget)));
                    yield Math.acos(dot) <= halfAngleRad;
                }
                case "LINE" -> {
                    double projForward = dx * forward.getX() + dz * forward.getZ();
                    double projRight = Math.abs(dx * right.getX() + dz * right.getZ());
                    yield projForward >= 0.0 && projForward <= length && projRight <= (width / 2.0);
                }
                default -> horizDist <= radius;
            };

            if (hit) {
                out.add(le);
            }
        }
        return out;
    }

    private static Vector rotateY(Vector v, double angleRad) {
        double cos = Math.cos(angleRad);
        double sin = Math.sin(angleRad);
        return new Vector(v.getX() * cos - v.getZ() * sin, v.getY(), v.getX() * sin + v.getZ() * cos);
    }

    private static Color parseHexColor(String hex, Color fallback) {
        try {
            String clean = hex.startsWith("#") ? hex.substring(1) : hex;
            int rgb = Integer.parseInt(clean, 16);
            return Color.fromRGB(rgb);
        } catch (Exception e) {
            return fallback;
        }
    }
}
