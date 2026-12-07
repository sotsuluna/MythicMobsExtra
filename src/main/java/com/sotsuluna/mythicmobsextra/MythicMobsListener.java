package com.sotsuluna.mythicmobsextra;

import com.sotsuluna.mythicmobsextra.conditions.BossPhaseCondition;
import com.sotsuluna.mythicmobsextra.conditions.FormulaCondition;
import com.sotsuluna.mythicmobsextra.conditions.HasEffectCondition;
import com.sotsuluna.mythicmobsextra.conditions.HpPercentCondition;
import com.sotsuluna.mythicmobsextra.conditions.NearbyPlayersCondition;
import com.sotsuluna.mythicmobsextra.mechanics.BossPhaseMechanic;
import com.sotsuluna.mythicmobsextra.mechanics.BossScaleMechanic;
import com.sotsuluna.mythicmobsextra.mechanics.CureMechanic;
import com.sotsuluna.mythicmobsextra.mechanics.FormulaDamageMechanic;
import com.sotsuluna.mythicmobsextra.mechanics.FormulaHealMechanic;
import com.sotsuluna.mythicmobsextra.mechanics.FormulaPotionMechanic;
import com.sotsuluna.mythicmobsextra.mechanics.FormulaShieldMechanic;
import com.sotsuluna.mythicmobsextra.mechanics.FormulaVelocityMechanic;
import com.sotsuluna.mythicmobsextra.mechanics.SafeWarpMechanic;
import com.sotsuluna.mythicmobsextra.mechanics.TelegraphMechanic;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.bukkit.events.MythicConditionLoadEvent;
import io.lumine.mythic.bukkit.events.MythicMechanicLoadEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.Locale;

public class MythicMobsListener implements Listener {

    private final MythicMobsExtraPlugin plugin;

    public MythicMobsListener(MythicMobsExtraPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onMechanicLoad(MythicMechanicLoadEvent event) {
        String name = normalize(event.getMechanicName());
        MythicLineConfig cfg = event.getConfig();

        switch (name) {
            case "mme:damage", "mmedamage" -> event.register(new FormulaDamageMechanic(cfg));
            case "mme:heal", "mmeheal" -> event.register(new FormulaHealMechanic(cfg));
            case "mme:shield", "mmeshield" -> event.register(new FormulaShieldMechanic(plugin, cfg));
            case "mme:cure", "mmecure", "mme:removepotion", "mmeremovepotion" -> event.register(new CureMechanic(cfg));
            case "mme:potion", "mmepotion" -> event.register(new FormulaPotionMechanic(cfg));
            case "mme:velocity", "mmevelocity" -> event.register(new FormulaVelocityMechanic(cfg));
            case "mme:warp", "mmewarp" -> event.register(new SafeWarpMechanic(cfg));
            case "mme:telegraph", "mmetelegraph" -> event.register(new TelegraphMechanic(plugin, cfg));
            case "mme:scale", "mmescale" -> event.register(new BossScaleMechanic(plugin, cfg));
            case "mme:phase", "mmephase" -> event.register(new BossPhaseMechanic(plugin, cfg));
            default -> {
            }
        }
    }

    @EventHandler
    public void onConditionLoad(MythicConditionLoadEvent event) {
        String name = normalize(event.getConditionName());
        MythicLineConfig cfg = event.getConfig();

        switch (name) {
            case "mme:hppercent", "mmehppercent" -> event.register(new HpPercentCondition(cfg));
            case "mme:nearbyplayers", "mmenearbyplayers" -> event.register(new NearbyPlayersCondition(cfg));
            case "mme:haseffect", "mmehaseffect" -> event.register(new HasEffectCondition(cfg));
            case "mme:phase", "mmephase" -> event.register(new BossPhaseCondition(plugin, cfg));
            case "mme:formula", "mmeformula" -> event.register(new FormulaCondition(cfg));
            default -> {
            }
        }
    }

    private static String normalize(String raw) {
        return raw.trim().toLowerCase(Locale.ROOT).replace('_', ':');
    }
}
