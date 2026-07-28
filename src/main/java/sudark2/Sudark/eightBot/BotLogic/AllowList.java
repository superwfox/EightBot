package sudark2.Sudark.eightBot.BotLogic;

import sudark2.Sudark.eightBot.File.FileManager;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public final class AllowList {

    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

    private final Path file;
    private final Logger logger;
    private final Map<String, String> pendingNames = new LinkedHashMap<>();
    private volatile Map<String, BindingEntry> byQq = Map.of();
    private volatile Map<String, BindingEntry> byPlayer = Map.of();
    private volatile boolean loaded;

    public AllowList(Path file, Logger logger) {
        this.file = file;
        this.logger = logger;
    }

    public synchronized boolean load() {
        try {
            publish(BindingFileLoader.load(file, logger));
            loaded = true;
            return true;
        } catch (IOException exception) {
            loaded = false;
            logger.severe("无法读取绑定文件 " + file + ": " + exception.getMessage());
            return false;
        }
    }

    public boolean isLoaded() { return loaded; }

    public boolean isPlayerBound(String playerName) {
        return loaded && byPlayer.containsKey(playerKey(playerName));
    }

    public Optional<BindingEntry> findByPlayer(String playerName) {
        return Optional.ofNullable(byPlayer.get(playerKey(playerName)));
    }

    public Optional<BindingEntry> findByQq(String qq) {
        return Optional.ofNullable(byQq.get(qq));
    }

    public synchronized Result requestBinding(String qq, String playerName) {
        String name = playerName == null ? "" : playerName.trim();
        if (!BindingFileLoader.validQq(qq) || !validPlayer(name)) {
            return Result.failure("绑定失败：QQ 或游戏 ID 格式无效");
        }
        BindingEntry owner = byPlayer.get(playerKey(name));
        if (owner != null && !owner.qq().equals(qq)) {
            return Result.failure("绑定失败：该游戏 ID 已被其他 QQ 绑定");
        }
        BindingEntry current = byQq.get(qq);
        if (current != null && current.playerName().equalsIgnoreCase(name)) {
            return Result.success("当前 QQ 已绑定 [" + current.playerName() + "]");
        }
        if (current != null) {
            pendingNames.put(qq, name);
            return Result.success("当前 QQ 已绑定 [" + current.playerName()
                    + "]\n如需换绑到 [" + name + "]，请发送确认命令");
        }

        LinkedHashMap<String, BindingEntry> candidate = snapshot();
        candidate.put(qq, new BindingEntry("null", name, qq, "null", null));
        return persist(candidate)
                ? Result.success("绑定成功 [" + name + "]")
                : Result.failure("绑定失败：无法保存绑定文件");
    }

    public synchronized Result confirmBinding(String qq) {
        String name = pendingNames.get(qq);
        if (name == null) {
            return Result.failure("当前没有等待确认的换绑操作");
        }
        BindingEntry owner = byPlayer.get(playerKey(name));
        if (owner != null && !owner.qq().equals(qq)) {
            pendingNames.remove(qq);
            return Result.failure("换绑失败：该游戏 ID 已被其他 QQ 绑定");
        }
        BindingEntry current = byQq.get(qq);
        if (current == null) {
            pendingNames.remove(qq);
            return Result.failure("换绑失败：原绑定不存在");
        }
        LinkedHashMap<String, BindingEntry> candidate = snapshot();
        candidate.put(qq, new BindingEntry("null", name, qq, "null", null));
        if (!persist(candidate)) {
            return Result.failure("换绑失败：无法保存绑定文件");
        }
        pendingNames.remove(qq);
        return Result.success("已将 [" + current.playerName() + "] 换绑为 [" + name + "]");
    }

    public synchronized Result removeByQq(String qq) {
        BindingEntry removed = byQq.get(qq);
        if (removed == null) return Result.failure("未找到对应绑定");
        LinkedHashMap<String, BindingEntry> candidate = snapshot();
        candidate.remove(qq);
        if (!persist(candidate)) return Result.failure("解绑失败：无法保存绑定文件");
        pendingNames.remove(qq);
        return Result.success("已解除 " + removed.playerName() + "[" + qq + "] 的绑定");
    }

    public synchronized boolean updateUuid(String playerName, UUID uuid) {
        BindingEntry entry = byPlayer.get(playerKey(playerName));
        if (entry == null || entry.uuid().equals(uuid.toString())) return entry != null;
        LinkedHashMap<String, BindingEntry> candidate = snapshot();
        candidate.put(entry.qq(), entry.withUuid(uuid.toString()));
        return persist(candidate);
    }

    public synchronized boolean updateProgress(String playerName, float level, int totalExperience) {
        BindingEntry entry = byPlayer.get(playerKey(playerName));
        if (entry == null) return false;
        LinkedHashMap<String, BindingEntry> candidate = snapshot();
        candidate.put(entry.qq(), entry.withProgress(level, totalExperience));
        return persist(candidate);
    }

    private boolean persist(LinkedHashMap<String, BindingEntry> candidate) {
        List<List<String>> rows = new ArrayList<>();
        candidate.values().forEach(entry -> rows.add(entry.toColumns()));
        try {
            FileManager.writeCsvAtomic(file, rows);
            publish(candidate);
            loaded = true;
            return true;
        } catch (IOException exception) {
            logger.severe("无法写入绑定文件 " + file + ": " + exception.getMessage());
            return false;
        }
    }

    private void publish(Map<String, BindingEntry> entries) {
        LinkedHashMap<String, BindingEntry> qqCopy = new LinkedHashMap<>(entries);
        LinkedHashMap<String, BindingEntry> playerCopy = new LinkedHashMap<>();
        qqCopy.values().forEach(entry -> playerCopy.put(playerKey(entry.playerName()), entry));
        byQq = Map.copyOf(qqCopy);
        byPlayer = Map.copyOf(playerCopy);
    }

    private LinkedHashMap<String, BindingEntry> snapshot() {
        return new LinkedHashMap<>(byQq);
    }

    private boolean validPlayer(String name) {
        return PLAYER_NAME.matcher(name).matches();
    }

    private String playerKey(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT);
    }

    public record Result(boolean success, String message) {
        public static Result success(String message) { return new Result(true, message); }
        public static Result failure(String message) { return new Result(false, message); }
    }
}
