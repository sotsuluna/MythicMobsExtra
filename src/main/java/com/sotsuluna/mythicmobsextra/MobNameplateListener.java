package com.sotsuluna.mythicmobsextra;

import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.mobs.ActiveMob;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.NamespacedKey;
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
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MobNameplateListener implements Listener {

    private static final long HIDE_DELAY_TICKS = 8L * 20L; // 8 seconds
    private static final float PASSENGER_Y_OFFSET = 0.45f;

    private final JavaPlugin plugin;
    private final NamespacedKey baseNameKey;
    private final Map<UUID, NameplateEntry> activeNameplates = new ConcurrentHashMap<>();

    private static final class NameplateEntry {
        UUID displayUuid;
        BukkitTask hideTask;
    }

    public MobNameplateListener(JavaPlugin plugin) {
        this.plugin = plugin;
        this.baseNameKey = new NamespacedKey(plugin, "mme_base_name");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        if (!isEligibleType(entity)) return;
        Bukkit.getScheduler().runTask(plugin, () -> updateNameplate(entity, true));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeal(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        if (!activeNameplates.containsKey(entity.getUniqueId())) return;
        Bukkit.getScheduler().runTask(plugin, () -> updateNameplate(entity, false));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        removeNameplate(event.getEntity().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        for (Entity entity : event.getEntities()) {
            removeNameplate(entity.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityRemove(EntityRemoveEvent event) {
        removeNameplate(event.getEntity().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPluginDisable(PluginDisableEvent event) {
        if (event.getPlugin().equals(plugin)) {
            cleanupAll();
        }
    }

    private boolean isEligibleType(LivingEntity entity) {
        if (entity instanceof Player || entity instanceof ArmorStand) return false;
        return !entity.hasMetadata("NPC");
    }

    public void updateNameplate(LivingEntity entity, boolean refreshTimer) {
        UUID entityUuid = entity.getUniqueId();
        if (!entity.isValid() || entity.isDead()) {
            removeNameplate(entityUuid);
            return;
        }
        if (!isEligibleType(entity)) return;

        Optional<ActiveMob> optMob = MythicBukkit.inst().getMobManager().getActiveMob(entityUuid);
        if (optMob.isEmpty() && !(entity instanceof Monster)) return;

        if (!refreshTimer && !activeNameplates.containsKey(entityUuid)) {
            return;
        }

        String baseName = resolveBaseName(entity, optMob);
        int level = 1;
        if (optMob.isPresent()) {
            level = Math.max(1, (int) Math.round(optMob.get().getLevel()));
        }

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

        String formatted = String.format("§eLv.%d §f%s §8[%s§8] §f%d/%d",
                level, baseName, bar, (int) Math.ceil(hp), (int) Math.ceil(maxHp));
        Component textComponent = LegacyComponentSerializer.legacySection().deserialize(formatted);

        NameplateEntry entry = activeNameplates.computeIfAbsent(entityUuid, k -> new NameplateEntry());
        TextDisplay display = resolveOrCreateDisplay(entity, entry, textComponent);
        if (display == null) {
            removeNameplate(entityUuid);
            return;
        }

        display.text(textComponent);

        if (refreshTimer) {
            if (entry.hideTask != null) {
                entry.hideTask.cancel();
            }
            entry.hideTask = Bukkit.getScheduler().runTaskLater(plugin, () -> removeNameplate(entityUuid), HIDE_DELAY_TICKS);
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

    private TextDisplay resolveOrCreateDisplay(LivingEntity entity, NameplateEntry entry, Component initialText) {
        if (entry.displayUuid != null) {
            Entity existing = Bukkit.getEntity(entry.displayUuid);
            if (existing instanceof TextDisplay td && td.isValid() && !td.isDead()
                    && td.getWorld().equals(entity.getWorld())) {
                if (!entity.getPassengers().contains(td) && !entity.addPassenger(td)) {
                    td.teleport(entity.getLocation());
                }
                return td;
            }
            if (existing != null) {
                existing.remove();
            }
        }

        if (entity.getWorld() == null) return null;

        TextDisplay display = entity.getWorld().spawn(entity.getLocation(), TextDisplay.class, td -> {
            td.setPersistent(false);
            td.setBillboard(Display.Billboard.CENTER);
            td.setAlignment(TextDisplay.TextAlignment.CENTER);
            td.setSeeThrough(false);
            td.setShadowed(true);
            td.setDefaultBackground(false);
            td.setBackgroundColor(Color.fromARGB(130, 0, 0, 0));
            td.setViewRange(0.5f);
            td.setTransformation(new Transformation(
                    new Vector3f(0f, PASSENGER_Y_OFFSET, 0f),
                    new AxisAngle4f(),
                    new Vector3f(1f, 1f, 1f),
                    new AxisAngle4f()
            ));
            td.text(initialText);
        });

        if (!entity.addPassenger(display)) {
            display.setTransformation(new Transformation(
                    new Vector3f(0f, (float) (entity.getHeight() + 0.5), 0f),
                    new AxisAngle4f(),
                    new Vector3f(1f, 1f, 1f),
                    new AxisAngle4f()
            ));
        }

        entry.displayUuid = display.getUniqueId();
        return display;
    }

    public void removeNameplate(UUID entityUuid) {
        NameplateEntry entry = activeNameplates.remove(entityUuid);
        if (entry == null) return;

        if (entry.hideTask != null) {
            entry.hideTask.cancel();
            entry.hideTask = null;
        }
        if (entry.displayUuid != null) {
            Entity display = Bukkit.getEntity(entry.displayUuid);
            if (display != null) {
                display.remove();
            }
            entry.displayUuid = null;
        }
    }

    public void cleanupAll() {
        for (UUID uuid : new ArrayList<>(activeNameplates.keySet())) {
            removeNameplate(uuid);
        }
    }
}
