package sudark2.Sudark.eightBot.BotLogic;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import sudark2.Sudark.eightBot.File.ConfigManager;
import sudark2.Sudark.eightBot.GameLogic.LevelManager;
import sudark2.Sudark.eightBot.GameLogic.LoginSecurity;
import sudark2.Sudark.eightBot.GameLogic.ServerStatusReporter;
import sudark2.Sudark.eightBot.Websocket.OneBotClient;

public final class BotEventHandler {

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final AllowList allowList;
    private final OneBotClient client;
    private final LevelManager levelManager;
    private final LoginSecurity loginSecurity;

    public BotEventHandler(JavaPlugin plugin, ConfigManager config, AllowList allowList,
                           OneBotClient client, LevelManager levelManager,
                           LoginSecurity loginSecurity) {
        this.plugin = plugin;
        this.config = config;
        this.allowList = allowList;
        this.client = client;
        this.levelManager = levelManager;
        this.loginSecurity = loginSecurity;
    }

    public void handleGroupMessage(String qq, String groupName, String message) {
        if (handleCommand(qq, message)) return;
        String content = extractPayload(message, config.groupToGame());
        if (content == null) return;
        String safeName = sanitize(groupName);
        String safeContent = sanitize(content);
        plugin.getServer().getScheduler().runTask(plugin,
                () -> Bukkit.broadcastMessage("§7[QQ群] §e" + safeName + "§f: " + safeContent));
    }

    public void handlePrivateMessage(String qq, String message) {
        if (matches(message, config.commands().privateBan())) {
            client.sendPrivate(qq, loginSecurity.banPendingLogin(qq));
        }
    }

    public void handleDeparture(String qq) {
        if (!config.bindingEnabled()) return;
        AllowList.Result result = allowList.removeByQq(qq);
        if (result.success()) client.sendGroup(result.message());
        else plugin.getLogger().warning("退群解绑失败: " + result.message());
    }

    private boolean handleCommand(String qq, String message) {
        ConfigManager.Commands commands = config.commands();
        if (config.bindingEnabled()) {
            if (isArgumentCommand(message, commands.bind())) {
                String name = argument(message, commands.bind());
                client.sendGroup(name == null
                        ? "绑定格式错误：请在命令后填写游戏 ID"
                        : allowList.requestBinding(qq, name).message());
                return true;
            }
            if (matches(message, commands.bindConfirm())) {
                client.sendGroup(allowList.confirmBinding(qq).message());
                return true;
            }
        }
        if (matches(message, commands.serverStatus())) {
            plugin.getServer().getScheduler().runTask(plugin,
                    () -> client.sendGroup(ServerStatusReporter.create()));
            return true;
        }
        if (matches(message, commands.serverPicture())) {
            client.sendGroup("此功能当前不可用");
            return true;
        }
        if (matches(message, commands.balance())) {
            client.sendGroup(levelManager.loadLevel(qq));
            return true;
        }
        if (handleAdminCommand(qq, message, commands)) return true;
        return false;
    }

    private boolean handleAdminCommand(String qq, String message, ConfigManager.Commands commands) {
        String consoleCommand = prefixedContent(message, commands.console());
        boolean mute = matches(message, commands.muteAll());
        boolean unmute = matches(message, commands.unmuteAll());
        if (consoleCommand == null && !mute && !unmute) return false;
        if (!config.admins().contains(qq)) {
            client.sendGroup("你没有权限使用该管理命令");
            return true;
        }
        if (consoleCommand != null) {
            if (consoleCommand.isBlank()) {
                client.sendGroup("控制台命令不能为空");
                return true;
            }
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                boolean success = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), consoleCommand);
                client.sendGroup(success ? "控制台命令已执行" : "控制台命令执行失败");
            });
            return true;
        }
        boolean enabled = mute;
        boolean sent = client.setGroupMute(enabled);
        client.sendGroup(sent ? (enabled ? "已开启全体禁言" : "已解除全体禁言") : "操作发送失败");
        return true;
    }

    public static String extractPayload(String message, ConfigManager.Forwarding forwarding) {
        if (!forwarding.enabled() || message == null) return null;
        String content = message;
        if (forwarding.requirePrefix()) {
            if (!content.startsWith(forwarding.prefix())) return null;
            content = content.substring(forwarding.prefix().length());
        } else if (!forwarding.prefix().isEmpty() && content.startsWith(forwarding.prefix())) {
            content = content.substring(forwarding.prefix().length());
        }
        content = content.trim();
        return content.isEmpty() ? null : content;
    }

    private String argument(String message, String command) {
        String value = message.substring(command.length()).trim();
        return value.isEmpty() ? null : value;
    }

    private boolean isArgumentCommand(String message, String command) {
        if (command == null || message == null || !message.startsWith(command)) return false;
        return command.endsWith(" ") || message.length() == command.length()
                || Character.isWhitespace(message.charAt(command.length()));
    }

    private String prefixedContent(String message, String command) {
        if (command == null || message == null || !message.startsWith(command)) return null;
        return message.substring(command.length()).trim();
    }

    private boolean matches(String message, String command) {
        return command != null && command.equals(message);
    }

    private String sanitize(String value) {
        if (value == null) return "未知";
        return value.replaceAll("§.", "").replace('\r', ' ').trim();
    }
}
