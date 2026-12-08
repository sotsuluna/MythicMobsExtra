package com.sotsuluna.mythicmobsextra;

import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.mobs.ActiveMob;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MobNameplateListener implements Listener {

    private static final double PROXIMITY_RADIUS = 20.0;
    private static final double PROXIMITY_RADIUS_SQUARED = PROXIMITY_RADIUS * PROXIMITY_RADIUS;
    private static final long HP_DISPLAY_DURATION_MS = 5000L;
    private static final long UPDATE_PERIOD_TICKS = 2L;
    private static final double HEAD_OFFSET_Y = 0.55;

    private final JavaPlugin plugin;
    private final NamespacedKey baseNameKey;
    private final Map<UUID, NameplateEntry> activeNameplates = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastDamagedAt = new ConcurrentHashMap<>();
    private BukkitTask trackingTask;

    private static final class NameplateEntry {
        UUID displayUuid;
        String lastFormatted;
    }

    public MobNameplateListener(JavaPlugin plugin) {
        this.plugin = plugin;
        this.baseNameKey = new NamespacedKey(plugin, "mme_base_name");
        start();
    }

    public void start() {
        if (trackingTask != null) {
            trackingTask.cancel();
        }
        trackingTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickNameplates, UPDATE_PERIOD_TICKS, UPDATE_PERIOD_TICKS);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        if (!isEligibleTarget(entity)) return;
        suppressVanillaNameplate(entity);
        lastDamagedAt.put(entity.getUniqueId(), System.currentTimeMillis());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (entity.isValid() && !entity.isDead() && isNearAnyPlayer(entity)) {
                updateOrCreateNameplate(entity, System.currentTimeMillis());
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeal(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        UUID uuid = entity.getUniqueId();
        if (!activeNameplates.containsKey(uuid)) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (entity.isValid() && !entity.isDead() && isNearAnyPlayer(entity)) {
                updateOrCreateNameplate(entity, System.currentTimeMillis());
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        if (!isEligibleType(entity)) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (entity.isValid() && isEligibleTarget(entity)) {
                suppressVanillaNameplate(entity);
            }
        }, 1L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity raw : event.getEntities()) {
            if (raw instanceof LivingEntity entity && isEligibleTarget(entity)) {
                suppressVanillaNameplate(entity);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        UUID uuid = event.getEntity().getUniqueId();
        lastDamagedAt.remove(uuid);
        removeNameplate(uuid);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        for (Entity entity : event.getEntities()) {
            UUID uuid = entity.getUniqueId();
            lastDamagedAt.remove(uuid);
            removeNameplate(uuid);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityRemove(EntityRemoveEvent event) {
        UUID uuid = event.getEntity().getUniqueId();
        lastDamagedAt.remove(uuid);
        removeNameplate(uuid);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPluginDisable(PluginDisableEvent event) {
        if (event.getPlugin().equals(plugin)) {
            cleanupAll();
        }
    }

    private void tickNameplates() {
        long now = System.currentTimeMillis();
        Map<UUID, LivingEntity> nearbyTargets = new HashMap<>();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.isOnline()) continue;
            Location playerLoc = player.getLocation();
            World world = playerLoc.getWorld();
            if (world == null) continue;

            for (Entity nearby : player.getNearbyEntities(PROXIMITY_RADIUS, PROXIMITY_RADIUS, PROXIMITY_RADIUS)) {
                if (!(nearby instanceof LivingEntity entity)) continue;
                UUID uuid = entity.getUniqueId();
                if (nearbyTargets.containsKey(uuid)) continue;
                if (!entity.isValid() || entity.isDead()) continue;
                if (!world.equals(entity.getWorld())) continue;
                if (entity.getLocation().distanceSquared(playerLoc) > PROXIMITY_RADIUS_SQUARED) continue;
                if (!isEligibleTarget(entity)) continue;
                nearbyTargets.put(uuid, entity);
            }
        }

        Set<UUID> seenInRange = new HashSet<>(nearbyTargets.keySet());
        for (LivingEntity entity : nearbyTargets.values()) {
            updateOrCreateNameplate(entity, now);
        }

        for (UUID existingUuid : new ArrayList<>(activeNameplates.keySet())) {
            if (!seenInRange.contains(existingUuid)) {
                removeNameplate(existingUuid);
            }
        }

        lastDamagedAt.entrySet().removeIf(entry -> now - entry.getValue() > HP_DISPLAY_DURATION_MS);
    }

    private boolean isNearAnyPlayer(LivingEntity entity) {
        World world = entity.getWorld();
        if (world == null) return false;
        Location entityLoc = entity.getLocation();
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(entityLoc) <= PROXIMITY_RADIUS_SQUARED) {
                return true;
            }
        }
        return false;
    }

    private boolean isEligibleType(LivingEntity entity) {
        if (entity instanceof Player || entity instanceof ArmorStand) return false;
        return !entity.hasMetadata("NPC");
    }

    private boolean isEligibleTarget(LivingEntity entity) {
        if (!isEligibleType(entity)) return false;
        Optional<ActiveMob> optMob = MythicBukkit.inst().getMobManager().getActiveMob(entity.getUniqueId());
        return optMob.isPresent() || entity instanceof Monster;
    }

    private void suppressVanillaNameplate(LivingEntity entity) {
        if (entity.isCustomNameVisible()) {
            entity.setCustomNameVisible(false);
        }
    }

    private void updateOrCreateNameplate(LivingEntity entity, long now) {
        UUID entityUuid = entity.getUniqueId();
        if (!entity.isValid() || entity.isDead()) {
            removeNameplate(entityUuid);
            return;
        }

        Optional<ActiveMob> optMob = MythicBukkit.inst().getMobManager().getActiveMob(entityUuid);
        if (optMob.isEmpty() && !(entity instanceof Monster)) {
            removeNameplate(entityUuid);
            return;
        }

        suppressVanillaNameplate(entity);

        String baseName = resolveBaseName(entity, optMob);
        int level = 1;
        if (optMob.isPresent()) {
            level = Math.max(1, (int) Math.round(optMob.get().getLevel()));
        }

        Long damagedAt = lastDamagedAt.get(entityUuid);
        boolean showHp = damagedAt != null && (now - damagedAt) <= HP_DISPLAY_DURATION_MS;
        if (damagedAt != null && !showHp) {
            lastDamagedAt.remove(entityUuid);
        }

        String formatted;
        if (showHp) {
            AttributeInstance maxAttr = entity.getAttribute(Attribute.MAX_HEALTH);
            double maxHp = maxAttr != null ? maxAttr.getValue() : 20.0;
            double hp = Math.max(0.0, Math.min(maxHp, entity.getHealth()));
            double ratio = maxHp > 0 ? hp / maxHp : 0.0;

            int totalBars = 10;
            int filled = (int) Math.round(ratio * totalBars);
            if (hp > 0 && filled == 0) filled = 1;
            String barColor = ratio > 0.5 ? "§a" : (ratio > 0.25 ? "§e" : "§c");

            StringBuilder bar = new StringBuilder();
            bar.append(barColor);
            for (int i = 0; i < filled; i++) bar.append("█");
            bar.append("§7");
            for (int i = filled; i < totalBars; i++) bar.append("░");

            formatted = String.format("§eLv.%d §f%s §8[%s§8] §f%d/%d",
                    level, baseName, bar, (int) Math.ceil(hp), (int) Math.ceil(maxHp));
        } else {
            formatted = String.format("§eLv.%d §f%s", level, baseName);
        }

        Location targetLoc = entity.getLocation().add(0.0, entity.getHeight() + HEAD_OFFSET_Y, 0.0);
        NameplateEntry entry = activeNameplates.computeIfAbsent(entityUuid, k -> new NameplateEntry());
        TextDisplay display = resolveOrCreateDisplay(targetLoc, entry, formatted);
        if (display == null) {
            removeNameplate(entityUuid);
            return;
        }

        if (!formatted.equals(entry.lastFormatted)) {
            display.text(LegacyComponentSerializer.legacySection().deserialize(formatted));
            entry.lastFormatted = formatted;
        }

        if (!display.getWorld().equals(targetLoc.getWorld())
                || display.getLocation().distanceSquared(targetLoc) > 1.0e-5) {
            display.teleport(targetLoc);
        }
    }

    private String resolveBaseName(LivingEntity entity, Optional<ActiveMob> optMob) {
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        String baseName = pdc.get(baseNameKey, PersistentDataType.STRING);
        if (baseName != null) {
            return baseName;
        }

        String raw = null;
        if (optMob.isPresent()) {
            raw = optMob.get().getDisplayName();
        }
        if (raw == null || raw.isBlank()) {
            raw = entity.getCustomName();
        }
        if (raw == null || raw.isBlank()) {
            raw = entity.getType().name();
        }
        pdc.set(baseNameKey, PersistentDataType.STRING, raw);
        return raw;
    }

    private TextDisplay resolveOrCreateDisplay(Location targetLoc, NameplateEntry entry, String initialFormatted) {
        if (entry.displayUuid != null) {
            Entity existing = Bukkit.getEntity(entry.displayUuid);
            if (existing instanceof TextDisplay td && td.isValid() && !td.isDead()
                    && td.getWorld().equals(targetLoc.getWorld())) {
                return td;
            }
            if (existing != null) {
                existing.remove();
            }
        }

        World world = targetLoc.getWorld();
        if (world == null) return null;

        Component initialText = LegacyComponentSerializer.legacySection().deserialize(initialFormatted);
        TextDisplay display = world.spawn(targetLoc, TextDisplay.class, td -> {
            td.setPersistent(false);
            td.setBillboard(Display.Billboard.CENTER);
            td.setAlignment(TextDisplay.TextAlignment.CENTER);
            td.setSeeThrough(false);
            td.setShadowed(true);
            td.setDefaultBackground(false);
            td.setBackgroundColor(Color.fromARGB(130, 0, 0, 0));
            td.setViewRange(0.5f);
            td.setTeleportDuration(2);
            td.text(initialText);
        });

        entry.displayUuid = display.getUniqueId();
        entry.lastFormatted = initialFormatted;
        return display;
    }

    public void removeNameplate(UUID entityUuid) {
        NameplateEntry entry = activeNameplates.remove(entityUuid);
        if (entry == null) return;

        if (entry.displayUuid != null) {
            Entity display = Bukkit.getEntity(entry.displayUuid);
            if (display != null) {
                display.remove();
            }
            entry.displayUuid = null;
        }
    }

    public void cleanupAll() {
        if (trackingTask != null) {
            trackingTask.cancel();
            trackingTask = null;
        }
        lastDamagedAt.clear();
        for (UUID uuid : new ArrayList<>(activeNameplates.keySet())) {
            removeNameplate(uuid);
        }
    }
}
