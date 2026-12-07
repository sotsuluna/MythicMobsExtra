package com.sotsuluna.mythicmobsextra;

import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import com.sotsuluna.mythicmobsextra.math.MathEvaluator;
import io.lumine.mythic.bukkit.BukkitAdapter;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public class MmeCommand implements CommandExecutor, TabCompleter {

    private static final List<String> MECHANICS = List.of(
            "mme:damage", "mme:heal", "mme:shield", "mme:cure",
            "mme:potion", "mme:velocity", "mme:warp",
            "mme:telegraph", "mme:scale", "mme:phase"
    );

    private static final List<String> CONDITIONS = List.of(
            "mme:hppercent", "mme:nearbyplayers", "mme:haseffect",
            "mme:phase", "mme:formula"
    );

    private final MythicMobsExtraPlugin plugin;

    public MmeCommand(MythicMobsExtraPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || "help".equalsIgnoreCase(args[0])) {
            sender.sendMessage("§6[MythicMobsExtra] §fCommands:");
            sender.sendMessage("§e/mme list §7- 登録済みメカニック・条件一覧");
            sender.sendMessage("§e/mme eval <formula> §7- 数式評価テスト");
            sender.sendMessage("§e/mme reload §7- プラグイン設定リロード");
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                sender.sendMessage("§6[MythicMobsExtra] §aMechanics (" + MECHANICS.size() + "): §f" + String.join(", ", MECHANICS));
                sender.sendMessage("§6[MythicMobsExtra] §bConditions (" + CONDITIONS.size() + "): §f" + String.join(", ", CONDITIONS));
                return true;
            }
            case "eval" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /mme eval <formula>");
                    return true;
                }
                String formula = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
                String resolved = (sender instanceof Player p)
                        ? FormulaResolver.resolvePlaceholders(formula, null, BukkitAdapter.adapt(p))
                        : formula;
                try {
                    double val = MathEvaluator.evaluate(resolved);
                    sender.sendMessage("§6[MythicMobsExtra] §fExpr: §7" + resolved + " §f=> §a" + val);
                } catch (Exception ex) {
                    sender.sendMessage("§cError evaluating '" + resolved + "': " + ex.getMessage());
                }
                return true;
            }
            case "reload" -> {
                plugin.reloadConfig();
                sender.sendMessage("§6[MythicMobsExtra] §aConfig reloaded.");
                return true;
            }
            default -> {
                sender.sendMessage("§cUnknown subcommand. Use /mme help");
                return true;
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("list", "eval", "reload", "help").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }
}
