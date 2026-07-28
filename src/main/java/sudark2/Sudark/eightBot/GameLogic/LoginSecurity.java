package sudark2.Sudark.eightBot.GameLogic;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import sudark2.Sudark.eightBot.BotLogic.AllowList;
import sudark2.Sudark.eightBot.BotLogic.BindingEntry;
import sudark2.Sudark.eightBot.Websocket.OneBotClient;

import java.net.InetSocketAddress;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class LoginSecurity {

    private final JavaPlugin plugin;
    private final AllowList allowList;
    private final OneBotClient client;
    private final ConcurrentMap<String, String> pendingIps = new ConcurrentHashMap<>();
    private final Set<String> bannedIps = ConcurrentHashMap.newKeySet();

    public LoginSecurity(JavaPlugin plugin, AllowList allowList, OneBotClient client) {
        this.plugin = plugin;
        this.allowList = allowList;
        this.client = client;
    }

    public boolean isBanned(String ip) {
        return ip != null && bannedIps.contains(ip);
    }

    public void trackLogin(Player player, String banCommand) {
        BindingEntry binding = allowList.findByPlayer(player.getName()).orElse(null);
        String ip = addressOf(player);
        if (binding == null || ip == null || banCommand == null) return;

        pendingIps.put(binding.qq(), ip);
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> pendingIps.remove(binding.qq(), ip), 300L * 20L);
        if (client != null) {
            client.sendPrivate(binding.qq(), "您的账号 " + player.getName()
                    + " 已上线。\n如果这不是本人操作，请在 5 分钟内发送：" + banCommand);
        }
    }

    public String banPendingLogin(String qq) {
        String ip = pendingIps.remove(qq);
        if (ip == null) return "没有可封禁的待确认登录 IP";
        bannedIps.add(ip);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (ip.equals(addressOf(player))) {
                    player.kick(LegacyComponentSerializer.legacySection()
                            .deserialize("§b你的 IP 已被绑定账号持有者封禁"));
                }
            }
        });
        return "已封禁该 IP";
    }

    private String addressOf(Player player) {
        InetSocketAddress address = player.getAddress();
        if (address == null || address.getAddress() == null) return null;
        return address.getAddress().getHostAddress();
    }
}
