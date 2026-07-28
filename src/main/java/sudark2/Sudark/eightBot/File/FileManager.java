package sudark2.Sudark.eightBot.File;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class FileManager {

    private FileManager() { }

    public static List<List<String>> readCsv(Path file) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        if (Files.notExists(file)) {
            Files.createFile(file);
        }

        List<List<String>> rows = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (line.isBlank()) {
                continue;
            }
            String[] columns = line.split(",", -1);
            List<String> row = new ArrayList<>(columns.length);
            for (String column : columns) {
                row.add(column.trim());
            }
            rows.add(row);
        }
        return rows;
    }

    public static void writeCsvAtomic(Path file, List<List<String>> rows) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path directory = parent == null ? Path.of(".") : parent;
        Path temporary = Files.createTempFile(directory, "allowlist-", ".tmp");
        try {
            List<String> lines = rows.stream().map(row -> String.join(",", row)).toList();
            Files.write(temporary, lines, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
