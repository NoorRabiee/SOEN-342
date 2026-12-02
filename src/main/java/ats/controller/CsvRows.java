package ats.controller;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;

/**
 * Reads a CSV file row by row and gives each row's values by column name.
 * Rows that fail are skipped and reported in the BatchResult, like the
 * availability import.
 */
class CsvRows {

    interface RowHandler {
        void handle(CsvRows row);
    }

    private final Map<String, Integer> columns;
    private String[] fields;

    private CsvRows(Map<String, Integer> columns) {
        this.columns = columns;
    }

    static BatchResult read(Path file, String[] requiredColumns, RowHandler handler) throws IOException {
        BatchResult result = new BatchResult();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                throw new IOException("CSV file is empty");
            }
            CsvRows row = new CsvRows(AvailabilityCsvImporter.indexColumns(AvailabilityCsvImporter.parseLine(headerLine)));
            for (String name : requiredColumns) {
                if (!row.columns.containsKey(name)) {
                    throw new IOException("CSV header is missing column: " + name);
                }
            }
            String line;
            int rowNumber = 1;
            while ((line = reader.readLine()) != null) {
                rowNumber++;
                if (line.trim().isEmpty()) {
                    continue;
                }
                try {
                    row.fields = AvailabilityCsvImporter.parseLine(line);
                    handler.handle(row);
                    result.created();
                } catch (RuntimeException e) {
                    String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    result.skipped("Row " + rowNumber + ": " + msg);
                }
            }
        }
        return result;
    }

    /** The trimmed value, or "" when the column is missing or empty. */
    String get(String column) {
        Integer index = columns.get(column);
        if (index == null || index >= fields.length) {
            return "";
        }
        return fields[index].trim();
    }

    String required(String column) {
        String v = get(column);
        if (v.isEmpty()) {
            throw new IllegalArgumentException("missing value for " + column);
        }
        return v;
    }

    LocalDate dateOrNull(String column) {
        String v = get(column);
        return v.isEmpty() ? null : LocalDate.parse(v);
    }

    /** "Dr. Amélie Tremblay" -> {"Amélie", "Tremblay"}: split at the last space, a leading title is dropped. */
    static String[] splitName(String full) {
        String n = full.trim().replaceFirst("^(?i)(dr|nurse practitioner)\\.?\\s+", "");
        int i = n.lastIndexOf(' ');
        if (i < 0) {
            throw new IllegalArgumentException("expected a first and a last name: " + full);
        }
        return new String[] {n.substring(0, i).trim(), n.substring(i + 1).trim()};
    }
}
