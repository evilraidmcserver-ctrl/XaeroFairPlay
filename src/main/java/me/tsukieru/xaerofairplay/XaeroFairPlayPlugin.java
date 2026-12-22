package me.tsukieru.xaerofairplay;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Sends Xaero's documented fair-play system-message flags on join.
 * Only entity radar and cave mode are disabled; the surface minimap
 * and waypoints stay available. Modified clients can ignore the
 * flags, so this is fair-play enforcement, not anti-cheat.
 */
public final class XaeroFairPlayPlugin extends JavaPlugin implements Listener {

    // Xaero official control strings (section sign before every character).
    static final String RESET = "\u00a7r\u00a7e\u00a7s\u00a7e\u00a7t\u00a7x\u00a7a\u00a7e\u00a7r\u00a7o";
    static final String FAIR_PLAY = "\u00a7f\u00a7a\u00a7i\u00a7r\u00a7x\u00a7a\u00a7e\u00a7r\u00a7o";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        // Apply to players already online (e.g. after a hot load).
        for (Player player : Bukkit.getOnlinePlayers()) {
            scheduleApply(player);
        }
        getLogger().info("XaeroFairPlay enabled: entity radar and cave mode disabled for Xaero clients.");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        scheduleApply(event.getPlayer());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        if (getConfig().getBoolean("resend-on-world-change", false)) {
            scheduleApply(event.getPlayer());
        }
    }

    private void scheduleApply(Player player) {
        long delay = Math.max(0L, getConfig().getLong("delay-ticks", 20L));
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (player.isOnline()) {
                apply(player);
            }
        }, delay);
    }

    /** Returns true if the flags were sent. */
    boolean apply(Player player) {
        if (!getConfig().getBoolean("enabled", true)) {
            return false;
        }
        if (player.hasPermission("xaerofairplay.bypass")) {
            return false;
        }
        if (getConfig().getBoolean("exempt-op", false) && player.isOp()) {
            return false;
        }
        String bedrockPrefix = getConfig().getString("skip-name-prefix", ".");
        if (bedrockPrefix != null && !bedrockPrefix.isEmpty()
                && player.getName().startsWith(bedrockPrefix)) {
            // Bedrock has no Xaero; skip so no stray blank line shows.
            return false;
        }
        // Literal component text keeps the section-sign sequence intact;
        // legacy colour parsing would split it into styled segments.
        if (getConfig().getBoolean("send-reset-first", true)) {
            player.sendMessage(Component.text(RESET));
        }
        player.sendMessage(Component.text(FAIR_PLAY));
        String notice = getConfig().getString("notice-message", "");
        if (notice != null && !notice.isBlank()) {
            player.sendMessage(Component.text(notice.replace('&', '\u00a7')));
        }
        if (getConfig().getBoolean("debug-log", false)) {
            getLogger().info("Sent Xaero fair-play flags to " + player.getName());
        }
        return true;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            sender.sendMessage("XaeroFairPlay " + getPluginMeta().getVersion()
                    + " enabled=" + getConfig().getBoolean("enabled", true)
                    + " exempt-op=" + getConfig().getBoolean("exempt-op", false));
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            sender.sendMessage("XaeroFairPlay 設定已重新載入。");
            return true;
        }
        if (args[0].equalsIgnoreCase("apply")) {
            Player target;
            if (args.length >= 2) {
                target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage("找不到玩家：" + args[1]);
                    return true;
                }
            } else if (sender instanceof Player player) {
                target = player;
            } else {
                sender.sendMessage("用法：/xaerofairplay apply <玩家>");
                return true;
            }
            boolean sent = apply(target);
            sender.sendMessage(sent
                    ? "已送出 fair-play 旗標給 " + target.getName()
                    : target.getName() + " 被豁免或功能已關閉，未送出。");
            return true;
        }
        sender.sendMessage("用法：/xaerofairplay [status|reload|apply <玩家>]");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("status", "reload", "apply");
        }
        return List.of();
    }
}
