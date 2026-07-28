package sudark2.Sudark.eightBot.GameLogic;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import sudark2.Sudark.eightBot.BotLogic.AllowList;
import sudark2.Sudark.eightBot.BotLogic.BindingEntry;
import sudark2.Sudark.eightBot.BotLogic.BotEventHandler;
import sudark2.Sudark.eightBot.File.ConfigManager;
import sudark2.Sudark.eightBot.Websocket.OneBotClient;

public final class EventListener implements Listener {

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final AllowList allowList;
    private final OneBotClient client;
    private final LoginSecurity loginSecurity;

    public EventListener(JavaPlugin plugin, ConfigManager config, AllowList allowList,
                         OneBotClient client, LoginSecurity loginSecurity) {
        this.plugin = plugin;
        this.config = config;
        this.allowList = allowList;
        this.client = client;
        this.loginSecurity = loginSecurity;
    }

    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        String ip = event.getAddress().getHostAddress();
        if (loginSecurity.isBanned(ip)) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST,
                    legacy("§b你的 IP 已被绑定账号持有者封禁"));
            return;
        }
        if (!config.bindingEnabled()) return;

        BindingEntry binding = allowList.findByPlayer(event.getName()).orElse(null);
        if (!allowList.isLoaded() || binding == null) {
            String group = config.groupId() == null ? "未配置" : config.groupId();
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST,
                    legacy(config.rejectMessage().replace("{group}", group)));
            return;
        }
        String uuid = event.getUniqueId().toString();
        if (!uuid.equals(binding.uuid()) && allowList.updateUuid(event.getName(), event.getUniqueId())
                && client != null) {
            client.sendGroup(event.getName() + " 的 UUID 已自动更新");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        BindingEntry binding = allowList.findByPlayer(event.getPlayer().getName()).orElse(null);
        if (binding != null && !"null".equals(binding.level())) {
            try {
                float storedLevel = Float.parseFloat(binding.level());
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (!event.getPlayer().isOnline()) return;
                    int wholeLevel = Math.max(0, (int) storedLevel);
                    float progress = Math.max(0, Math.min(0.999F, storedLevel - wholeLevel));
                    event.getPlayer().setLevel(wholeLevel);
                    event.getPlayer().setExp(progress);
                    if (binding.totalExperience() != null) {
                        event.getPlayer().setTotalExperience(Integer.parseInt(binding.totalExperience()));
                    }
                }, 10L);
            } catch (NumberFormatException exception) {
                plugin.getLogger().warning("无法恢复玩家 " + event.getPlayer().getName() + " 的等级数据");
            }
        }
        loginSecurity.trackLogin(event.getPlayer(), config.commands().privateBan());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        String playerName = event.getPlayer().getName();
        float level = event.getPlayer().getLevel() + event.getPlayer().getExp();
        int totalExperience = event.getPlayer().getTotalExperience();
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin,
                () -> allowList.updateProgress(playerName, level, totalExperience));
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        if (client == null) return;
        String message = PlainTextComponentSerializer.plainText().serialize(event.message());
        String content = BotEventHandler.extractPayload(message, config.gameToGroup());
        if (content != null) {
            client.sendGroup("[MC] " + event.getPlayer().getName() + ": " + content);
        }
    }

    private Component legacy(String message) {
        return LegacyComponentSerializer.legacySection().deserialize(message);
    }
}
