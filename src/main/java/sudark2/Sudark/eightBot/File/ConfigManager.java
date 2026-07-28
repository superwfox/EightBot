package sudark2.Sudark.eightBot.File;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class ConfigManager {

    private final URI websocketUri;
    private final String groupId;
    private final Set<String> admins;
    private final boolean bindingEnabled;
    private final String rejectMessage;
    private final Forwarding gameToGroup;
    private final Forwarding groupToGame;
    private final Commands commands;

    public ConfigManager(JavaPlugin plugin) {
        plugin.saveDefaultConfig();
        FileConfiguration config = plugin.getConfig();
        Consumer<String> warning = message -> plugin.getLogger().warning("配置错误: " + message);

        websocketUri = readWebsocketUri(config.getString("websocket.url"), warning);
        groupId = readNumericId(config.getString("qq.group-id"), "qq.group-id", warning);
        admins = readAdmins(config, warning);
        bindingEnabled = config.getBoolean("binding.enabled", false);
        rejectMessage = config.getString("binding.reject-message",
                "§b您尚未绑定QQ，无法进入服务器");
        gameToGroup = readForwarding(config, "forwarding.game-to-group", warning);
        groupToGame = readForwarding(config, "forwarding.group-to-game", warning);
        commands = new Commands(
                readCommand(config, "commands.bind", warning),
                readCommand(config, "commands.bind-confirm", warning),
                readCommand(config, "commands.server-status", warning),
                readCommand(config, "commands.server-picture", warning),
                readCommand(config, "commands.balance", warning),
                readCommand(config, "commands.console", warning),
                readCommand(config, "commands.mute-all", warning),
                readCommand(config, "commands.unmute-all", warning),
                readCommand(config, "commands.private-ban", warning)
        );
        warnDuplicateCommands(commands, warning);
    }

    private static URI readWebsocketUri(String value, Consumer<String> warning) {
        if (value == null || value.isBlank()) {
            warning.accept("websocket.url 不能为空，WebSocket 已停用");
            return null;
        }
        try {
            URI uri = new URI(value.trim());
            if (!("ws".equalsIgnoreCase(uri.getScheme()) || "wss".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) {
                warning.accept("websocket.url 必须是有效的 ws:// 或 wss:// 地址，WebSocket 已停用");
                return null;
            }
            return uri;
        } catch (URISyntaxException exception) {
            warning.accept("websocket.url 格式无效，WebSocket 已停用");
            return null;
        }
    }

    private static String readNumericId(String value, String path, Consumer<String> warning) {
        if (!validNumericId(value)) {
            warning.accept(path + " 必须是使用引号包裹的纯数字");
            return null;
        }
        return value.trim();
    }

    private static Set<String> readAdmins(FileConfiguration config, Consumer<String> warning) {
        Set<String> result = new LinkedHashSet<>();
        for (String value : config.getStringList("qq.admins")) {
            if (validNumericId(value)) {
                result.add(value.trim());
            } else {
                warning.accept("qq.admins 中存在非数字 QQ，已忽略");
            }
        }
        return Set.copyOf(result);
    }

    private static boolean validNumericId(String value) {
        if (value == null || !value.trim().matches("[0-9]+")) return false;
        try {
            return Long.parseLong(value.trim()) > 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private static Forwarding readForwarding(FileConfiguration config, String path,
                                             Consumer<String> warning) {
        boolean enabled = config.getBoolean(path + ".enabled", false);
        boolean requirePrefix = config.getBoolean(path + ".require-prefix", true);
        String prefix = config.getString(path + ".prefix", "");
        if (enabled && requirePrefix && (prefix == null || prefix.isEmpty())) {
            warning.accept(path + " 要求前缀但 prefix 为空，该方向转发已停用");
            enabled = false;
        }
        return new Forwarding(enabled, requirePrefix, prefix == null ? "" : prefix);
    }

    private static String readCommand(FileConfiguration config, String path, Consumer<String> warning) {
        String value = config.getString(path);
        if (value == null || value.isBlank()) {
            warning.accept(path + " 为空，对应命令已停用");
            return null;
        }
        return value;
    }

    private static void warnDuplicateCommands(Commands commands, Consumer<String> warning) {
        String[] paths = {"bind", "bind-confirm", "server-status", "server-picture", "balance",
                "console", "mute-all", "unmute-all", "private-ban"};
        String[] values = {commands.bind(), commands.bindConfirm(), commands.serverStatus(),
                commands.serverPicture(), commands.balance(), commands.console(), commands.muteAll(),
                commands.unmuteAll(), commands.privateBan()};
        Map<String, String> seen = new HashMap<>();
        for (int index = 0; index < values.length; index++) {
            if (values[index] == null) continue;
            String previous = seen.putIfAbsent(values[index], paths[index]);
            if (previous != null) {
                warning.accept("commands." + paths[index] + " 与 commands." + previous
                        + " 使用相同触发词，将按代码中的先后顺序处理");
            }
        }
    }

    public boolean websocketReady() { return websocketUri != null && groupId != null; }
    public URI websocketUri() { return websocketUri; }
    public String groupId() { return groupId; }
    public Set<String> admins() { return admins; }
    public boolean bindingEnabled() { return bindingEnabled; }
    public String rejectMessage() { return rejectMessage; }
    public Forwarding gameToGroup() { return gameToGroup; }
    public Forwarding groupToGame() { return groupToGame; }
    public Commands commands() { return commands; }

    public record Forwarding(boolean enabled, boolean requirePrefix, String prefix) { }

    public record Commands(String bind, String bindConfirm, String serverStatus,
                           String serverPicture, String balance, String console,
                           String muteAll, String unmuteAll, String privateBan) { }
}
