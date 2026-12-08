package com.sotsuluna.mythicmobsextra;

import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.mobs.ActiveMob;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Optional;

public final class MobNameplateListener implements Listener {

    private final JavaPlugin plugin;
    private final NamespacedKey baseNameKey;

    public MobNameplateListener(JavaPlugin plugin) {
        this.plugin = plugin;
        this.baseNameKey = new NamespacedKey(plugin, "mme_base_name");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        LivingEntity entity = event.getEntity();
        Bukkit.getScheduler().runTaskLater(plugin, () -> updateNameplate(entity), 2L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        Bukkit.getScheduler().runTask(plugin, () -> updateNameplate(entity));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeal(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        Bukkit.getScheduler().runTask(plugin, () -> updateNameplate(entity));
    }

    public void updateNameplate(LivingEntity entity) {
        if (!entity.isValid() || entity.isDead()) return;
        if (entity instanceof Player || entity instanceof ArmorStand) return;
        if (entity.hasMetadata("NPC")) return;

        Optional<ActiveMob> optMob = MythicBukkit.inst().getMobManager().getActiveMob(entity.getUniqueId());
        if (optMob.isEmpty() && !(entity instanceof Monster)) return;

        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        String baseName = pdc.get(baseNameKey, PersistentDataType.STRING);
        if (baseName == null) {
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
            baseName = raw;
            pdc.set(baseNameKey, PersistentDataType.STRING, baseName);
        }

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

        entity.customName(LegacyComponentSerializer.legacySection().deserialize(formatted));
        entity.setCustomNameVisible(true);
    }
}
