package sudark2.Sudark.eightBot.BotLogic;

import sudark2.Sudark.eightBot.File.FileManager;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

final class BindingFileLoader {

    private BindingFileLoader() { }

    static Map<String, BindingEntry> load(Path file, Logger logger) throws IOException {
        LinkedHashMap<String, BindingEntry> entries = new LinkedHashMap<>();
        Map<String, BindingEntry> players = new LinkedHashMap<>();
        List<List<String>> rows = FileManager.readCsv(file);
        for (int index = 0; index < rows.size(); index++) {
            List<String> row = rows.get(index);
            if (row.size() < 4) {
                warn(logger, index, "列数少于四列");
                continue;
            }
            BindingEntry entry = normalize(BindingEntry.fromColumns(row), index, logger);
            if (!entry.playerName().matches("[A-Za-z0-9_]{3,16}") || !validQq(entry.qq())) {
                warn(logger, index, "玩家名或 QQ 格式无效");
                continue;
            }
            String playerKey = entry.playerName().toLowerCase(Locale.ROOT);
            if (entries.containsKey(entry.qq()) || players.containsKey(playerKey)) {
                warn(logger, index, "QQ 或玩家名重复，已保留较早记录");
                continue;
            }
            entries.put(entry.qq(), entry);
            players.put(playerKey, entry);
        }
        return entries;
    }

    static boolean validQq(String qq) {
        if (qq == null || !qq.matches("[0-9]+")) return false;
        try {
            return Long.parseLong(qq) > 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private static BindingEntry normalize(BindingEntry entry, int index, Logger logger) {
        String uuid = entry.uuid();
        if (!"null".equals(uuid)) {
            try {
                UUID.fromString(uuid);
            } catch (IllegalArgumentException exception) {
                warn(logger, index, "UUID 无效，已重置");
                uuid = "null";
            }
        }
        String level = normalizeLevel(entry.level(), index, logger);
        String experience = normalizeExperience(entry.totalExperience(), index, logger);
        return new BindingEntry(uuid, entry.playerName(), entry.qq(), level, experience);
    }

    private static String normalizeLevel(String level, int index, Logger logger) {
        if ("null".equals(level)) return level;
        try {
            float value = Float.parseFloat(level);
            if (Float.isFinite(value) && value >= 0) return level;
        } catch (NumberFormatException ignored) {
        }
        warn(logger, index, "等级无效，已重置");
        return "null";
    }

    private static String normalizeExperience(String experience, int index, Logger logger) {
        if (experience == null) return null;
        try {
            if (Integer.parseInt(experience) >= 0) return experience;
        } catch (NumberFormatException ignored) {
        }
        warn(logger, index, "经验值无效，已重置");
        return null;
    }

    private static void warn(Logger logger, int index, String reason) {
        logger.warning("allowlist.csv 第 " + (index + 1) + " 行无效: " + reason);
    }
}
