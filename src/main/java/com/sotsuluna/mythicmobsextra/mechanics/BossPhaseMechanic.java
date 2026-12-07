package com.sotsuluna.mythicmobsextra.mechanics;

import com.sotsuluna.mythicmobsextra.MythicMobsExtraPlugin;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.INoTargetSkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.time.Duration;
import java.util.Locale;

/**
 * Sets boss phase in PDC (prevents duplicate phase transitions) and optionally announces to nearby players.
 * mme:phase{phase=2;once=true;radius=40;message="&c&l[BOSS] 第2フェーズ移行！";title="&cPHASE 2";subtitle="&7本気を出してきた！";sound=ENTITY_WITHER_SPAWN}
 */
public class BossPhaseMechanic implements INoTargetSkill {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final NamespacedKey phaseKey;
    private final int phase;
    private final boolean once;
    private final double radius;
    private final String message;
    private final String title;
    private final String subtitle;
    private final Sound sound;

    public BossPhaseMechanic(MythicMobsExtraPlugin plugin, MythicLineConfig mlc) {
        this.phaseKey = plugin.getPhaseKey();
        this.phase = mlc.getInteger(new String[]{"phase", "p"}, 1);
        this.once = mlc.getBoolean(new String[]{"once"}, true);
        this.radius = mlc.getDouble(new String[]{"radius", "r"}, 40.0);
        this.message = mlc.getString(new String[]{"message", "msg"}, "");
        this.title = mlc.getString(new String[]{"title", "t"}, "");
        this.subtitle = mlc.getString(new String[]{"subtitle", "sub"}, "");
        String rawSound = mlc.getString(new String[]{"sound", "s"}, "");
        Sound parsed = null;
        if (!rawSound.isBlank()) {
            try {
                parsed = Sound.valueOf(rawSound.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
        }
        this.sound = parsed;
    }

    @Override
    public SkillResult cast(SkillMetadata data) {
        Entity caster = (data.getCaster() != null && data.getCaster().getEntity() != null)
                ? BukkitAdapter.adapt(data.getCaster().getEntity()) : null;
        if (caster == null) {
            return SkillResult.INVALID_TARGET;
        }

        int current = caster.getPersistentDataContainer().getOrDefault(phaseKey, PersistentDataType.INTEGER, 0);
        if (once && current >= phase) {
            return SkillResult.CONDITION_FAILED;
        }

        caster.getPersistentDataContainer().set(phaseKey, PersistentDataType.INTEGER, phase);

        double rSq = radius * radius;
        for (Player p : caster.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(caster.getLocation()) > rSq) continue;
            if (!message.isBlank()) {
                p.sendMessage(LEGACY.deserialize(message));
            }
            if (!title.isBlank() || !subtitle.isBlank()) {
                p.showTitle(Title.title(
                        LEGACY.deserialize(title),
                        LEGACY.deserialize(subtitle),
                        Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(2000), Duration.ofMillis(500))
                ));
            }
            if (sound != null) {
                p.playSound(p.getLocation(), sound, 1.0f, 1.0f);
            }
        }
        return SkillResult.SUCCESS;
    }
}
