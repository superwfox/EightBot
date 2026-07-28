package sudark2.Sudark.eightBot.GameLogic;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.Locale;
import java.util.stream.Collectors;

public final class ServerStatusReporter {

    private ServerStatusReporter() { }

    public static String create() {
        String players = Bukkit.getOnlinePlayers().stream()
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .map(Player::getName)
                .collect(Collectors.joining("、"));
        if (players.isEmpty()) players = "无";

        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory() / 1_048_576L;
        long usedMemory = totalMemory - runtime.freeMemory() / 1_048_576L;
        double mspt = Bukkit.getServer().getAverageTickTime();
        double tps = mspt <= 0 ? 20.0 : Math.min(1000.0 / mspt, 20.0);

        return String.format(Locale.ROOT,
                "服务器状态\n在线: %d\n玩家: %s\nTPS: %.2f / 20.00\nMSPT: %.3f\n内存: %d MB / %d MB",
                Bukkit.getOnlinePlayers().size(), players, tps, mspt, usedMemory, totalMemory);
    }
}
