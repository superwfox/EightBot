package sudark2.Sudark.eightBot;

import org.bukkit.plugin.java.JavaPlugin;
import sudark2.Sudark.eightBot.BotLogic.AllowList;
import sudark2.Sudark.eightBot.BotLogic.BotEventHandler;
import sudark2.Sudark.eightBot.File.ConfigManager;
import sudark2.Sudark.eightBot.GameLogic.EventListener;
import sudark2.Sudark.eightBot.GameLogic.LevelManager;
import sudark2.Sudark.eightBot.GameLogic.LoginSecurity;
import sudark2.Sudark.eightBot.Websocket.OneBotClient;

public final class EightBot extends JavaPlugin {

    private OneBotClient client;

    @Override
    public void onEnable() {
        ConfigManager config = new ConfigManager(this);
        AllowList allowList = new AllowList(getDataFolder().toPath().resolve("allowlist.csv"), getLogger());
        if (!allowList.load()) {
            getLogger().severe("绑定文件加载失败；绑定限制开启时将拒绝所有玩家登录");
        }

        if (config.websocketReady()) {
            client = new OneBotClient(config.websocketUri(), config.groupId(), getLogger());
        } else {
            getLogger().warning("QQ 群号或 WebSocket 地址无效，机器人连接已停用");
        }

        LevelManager levelManager = new LevelManager(allowList);
        LoginSecurity loginSecurity = new LoginSecurity(this, allowList, client);
        if (client != null) {
            BotEventHandler handler = new BotEventHandler(this, config, allowList, client,
                    levelManager, loginSecurity);
            client.setEventHandler(handler);
            client.start();
        }

        getServer().getPluginManager().registerEvents(
                new EventListener(this, config, allowList, client, loginSecurity), this);
    }

    @Override
    public void onDisable() {
        if (client != null) {
            client.shutdown();
            client = null;
        }
    }
}
