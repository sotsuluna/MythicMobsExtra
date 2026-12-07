package com.sotsuluna.mythicmobsextra.mechanics;

import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.adapters.AbstractLocation;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.ITargetedEntitySkill;
import io.lumine.mythic.api.skills.ITargetedLocationSkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Entity;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Locale;

/**
 * Purpur 1.21.11-safe warp/blink/step mechanic.
 * FORWARD (default) = eye-direction blink: raycasts along the line of sight, stops at walls and lands on a safe standing spot.
 * mme:warp{distance=6;mode=FORWARD|BACKWARD|TO_TARGET|BEHIND_TARGET;safe=true;particle=PORTAL;sound=ENTITY_ENDERMAN_TELEPORT}
 */
public class SafeWarpMechanic implements ITargetedEntitySkill, ITargetedLocationSkill {

    private final String distanceFormula;
    private final String mode;
    private final boolean safe;
    private final Particle particle;
    private final Sound sound;

    public SafeWarpMechanic(MythicLineConfig mlc) {
        this.distanceFormula = mlc.getString(new String[]{"distance", "d"}, "6.0");
        this.mode = mlc.getString(new String[]{"mode", "m"}, "FORWARD").toUpperCase(Locale.ROOT);
        this.safe = mlc.getBoolean(new String[]{"safe"}, true);
        this.particle = parseParticle(mlc.getString(new String[]{"particle", "p"}, "PORTAL"));
        this.sound = parseSound(mlc.getString(new String[]{"sound", "s"}, "ENTITY_ENDERMAN_TELEPORT"));
    }

    @Override
    public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
        Entity caster = (data.getCaster() != null && data.getCaster().getEntity() != null)
                ? BukkitAdapter.adapt(data.getCaster().getEntity()) : null;
        Entity bukkitTarget = BukkitAdapter.adapt(target);
        if (caster == null || bukkitTarget == null) {
            return SkillResult.INVALID_TARGET;
        }

        double dist = Math.max(0.5, FormulaResolver.eval(distanceFormula, data, target, 6.0));
        Location dest;

        switch (mode) {
            case "TO_TARGET" -> dest = bukkitTarget.getLocation().clone();
            case "BEHIND_TARGET" -> {
                Vector back = bukkitTarget.getLocation().getDirection().setY(0).normalize().multiply(-1.5);
                dest = bukkitTarget.getLocation().clone().add(back);
                dest.setDirection(bukkitTarget.getLocation().toVector().subtract(dest.toVector()));
            }
            case "BACKWARD" -> dest = rayTraceDest(caster.getLocation(), caster.getLocation().getDirection().multiply(-1), dist);
            default -> dest = lookWarpDest(caster, dist);
        }

        return performTeleport(caster, dest);
    }

    @Override
    public SkillResult castAtLocation(SkillMetadata data, AbstractLocation target) {
        Entity caster = (data.getCaster() != null && data.getCaster().getEntity() != null)
                ? BukkitAdapter.adapt(data.getCaster().getEntity()) : null;
        if (caster == null) {
            return SkillResult.INVALID_TARGET;
        }
        Location dest = BukkitAdapter.adapt(target);
        dest.setYaw(caster.getLocation().getYaw());
        dest.setPitch(caster.getLocation().getPitch());
        return performTeleport(caster, dest);
    }

    private static boolean isSafeStanding(Block feet) {
        return feet.isPassable() && feet.getRelative(BlockFace.UP).isPassable();
    }

    /** Line-of-sight blink (ported from MMOCoreTreeLines /safewarp). */
    private Location lookWarpDest(Entity casterEntity, double range) {
        Location base = casterEntity.getLocation();
        Location eye = (casterEntity instanceof LivingEntity le) ? le.getEyeLocation() : base.clone().add(0, 1.62, 0);
        Vector dir = eye.getDirection().normalize();
        double maxRange = Math.max(1.0, Math.min(100.0, range));
        if (!safe) {
            Location d = eye.clone().add(dir.clone().multiply(maxRange)).subtract(0, 1.62, 0);
            d.setYaw(eye.getYaw());
            d.setPitch(eye.getPitch());
            return d;
        }
        RayTraceResult hit = eye.getWorld().rayTraceBlocks(eye, dir, maxRange, FluidCollisionMode.NEVER, true);
        Block target;
        if (hit != null && hit.getHitBlock() != null) {
            Block hitBlock = hit.getHitBlock();
            org.bukkit.block.BlockFace face = hit.getHitBlockFace();
            target = (face == BlockFace.UP) ? hitBlock.getRelative(BlockFace.UP)
                    : (face != null ? hitBlock.getRelative(face) : hitBlock.getRelative(BlockFace.UP));
            if (face != BlockFace.UP && !isSafeStanding(target) && isSafeStanding(hitBlock.getRelative(BlockFace.UP))) {
                target = hitBlock.getRelative(BlockFace.UP);
            }
            if (!isSafeStanding(target)) {
                if (isSafeStanding(target.getRelative(BlockFace.DOWN))) target = target.getRelative(BlockFace.DOWN);
                else if (isSafeStanding(target.getRelative(BlockFace.UP))) target = target.getRelative(BlockFace.UP);
            }
        } else {
            Block b = eye.clone().add(dir.clone().multiply(maxRange)).getBlock();
            Block chosen = b;
            for (int dy = 0; dy <= 5; dy++) {
                Block c = b.getRelative(0, -dy, 0);
                if (!c.getRelative(BlockFace.DOWN).isPassable() && isSafeStanding(c)) { chosen = c; break; }
            }
            target = chosen;
        }
        Location dest = target.getLocation().add(0.5, 0.0, 0.5);
        dest.setYaw(eye.getYaw());
        dest.setPitch(eye.getPitch());
        return dest;
    }

    private Location rayTraceDest(Location origin, Vector direction, double distance) {
        Vector dir = direction.clone().normalize();
        if (!safe) {
            Location dest = origin.clone().add(dir.multiply(distance));
            dest.setYaw(origin.getYaw());
            dest.setPitch(origin.getPitch());
            return dest;
        }
        Location eye = origin.clone().add(0, 1.0, 0);
        RayTraceResult hit = origin.getWorld().rayTraceBlocks(eye, dir, distance, FluidCollisionMode.NEVER, true);
        Location dest;
        if (hit != null && hit.getHitPosition() != null) {
            Vector hitVec = hit.getHitPosition().subtract(dir.clone().multiply(0.6));
            dest = hitVec.toLocation(origin.getWorld());
            dest.setY(Math.max(origin.getY() - 1.0, dest.getY() - 1.0));
        } else {
            dest = origin.clone().add(dir.multiply(distance));
        }
        dest.setYaw(origin.getYaw());
        dest.setPitch(origin.getPitch());
        return dest;
    }

    private SkillResult performTeleport(Entity caster, Location dest) {
        Location from = caster.getLocation().clone();
        if (particle != null) {
            from.getWorld().spawnParticle(particle, from.clone().add(0, 1.0, 0), 16, 0.3, 0.5, 0.3, 0.05);
        }
        if (sound != null) {
            from.getWorld().playSound(from, sound, 0.8f, 1.1f);
        }

        caster.teleport(dest);

        if (particle != null) {
            dest.getWorld().spawnParticle(particle, dest.clone().add(0, 1.0, 0), 16, 0.3, 0.5, 0.3, 0.05);
        }
        return SkillResult.SUCCESS;
    }

    private static Particle parseParticle(String name) {
        if (name == null || name.isBlank() || "NONE".equalsIgnoreCase(name)) return null;
        try {
            return Particle.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Particle.PORTAL;
        }
    }

    private static Sound parseSound(String name) {
        if (name == null || name.isBlank() || "NONE".equalsIgnoreCase(name)) return null;
        try {
            return Sound.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
