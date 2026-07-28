package sudark2.Sudark.eightBot.BotLogic;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record BindingEntry(String uuid, String playerName, String qq,
                           String level, String totalExperience) {

    public static BindingEntry fromColumns(List<String> columns) {
        String experience = columns.size() > 4 && !columns.get(4).isBlank()
                ? columns.get(4) : null;
        return new BindingEntry(value(columns.get(0)), columns.get(1).trim(),
                columns.get(2).trim(), value(columns.get(3)), experience);
    }

    private static String value(String value) {
        return value == null || value.isBlank() ? "null" : value.trim();
    }

    public List<String> toColumns() {
        List<String> columns = new ArrayList<>(5);
        columns.add(value(uuid));
        columns.add(playerName);
        columns.add(qq);
        columns.add(value(level));
        if (totalExperience != null) {
            columns.add(totalExperience);
        }
        return columns;
    }

    public BindingEntry withUuid(String newUuid) {
        return new BindingEntry(newUuid, playerName, qq, level, totalExperience);
    }

    public BindingEntry withProgress(float newLevel, int newTotalExperience) {
        return new BindingEntry(uuid, playerName, qq,
                String.format(Locale.ROOT, "%.3f", newLevel),
                Integer.toString(newTotalExperience));
    }
}
