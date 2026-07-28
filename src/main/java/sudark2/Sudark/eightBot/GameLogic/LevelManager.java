package sudark2.Sudark.eightBot.GameLogic;

import sudark2.Sudark.eightBot.BotLogic.AllowList;
import sudark2.Sudark.eightBot.BotLogic.BindingEntry;

public final class LevelManager {

    private final AllowList allowList;

    public LevelManager(AllowList allowList) {
        this.allowList = allowList;
    }

    public String loadLevel(String qq) {
        BindingEntry entry = allowList.findByQq(qq).orElse(null);
        if (entry == null || "null".equals(entry.level())) {
            return "你还没有玩过游戏";
        }
        String experience = entry.totalExperience() == null ? "0" : entry.totalExperience();
        return "当前游戏等级\n[ " + entry.level() + " L | " + experience + " 福禄 ]";
    }
}
