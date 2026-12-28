package com.example.expensetracker.repository.impl;

import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.model.ValueRange;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Slf4j
public abstract class AbstractGoogleSheetsRepository<T> {

    private static final String COUNTERS_SHEET = "Counters";

    protected final Sheets sheetsService;
    protected final String spreadsheetId;
    protected final String sheetName;

    protected AbstractGoogleSheetsRepository(Sheets sheetsService, String spreadsheetId, String sheetName) {
        this.sheetsService = sheetsService;
        this.spreadsheetId = spreadsheetId;
        this.sheetName = sheetName;
    }

    protected long generateId() {
        try {
            long currentId = getLastIdFromCounters();
            long newId = currentId + 1;
            updateLastIdInCounters(newId);
            return newId;
        } catch (Exception e) {
            log.error("Failed to generate ID from Counters sheet for {}", sheetName, e);
            throw new RuntimeException("Failed to generate ID for " + sheetName, e);
        }
    }

    private long getLastIdFromCounters() throws IOException {
        String range = COUNTERS_SHEET + "!A2:B";
        ValueRange response = sheetsService.spreadsheets().values()
                .get(spreadsheetId, range)
                .execute();
        List<List<Object>> rows = response.getValues();
        if (rows != null) {
            for (List<Object> row : rows) {
                if (row.size() >= 2 && sheetName.equals(row.get(0).toString())) {
                    return Long.parseLong(row.get(1).toString());
                }
            }
        }
        throw new RuntimeException("No counter row found for sheet: " + sheetName);
    }

    private void updateLastIdInCounters(long newId) throws IOException {
        String range = COUNTERS_SHEET + "!A2:B";
        ValueRange response = sheetsService.spreadsheets().values()
                .get(spreadsheetId, range)
                .execute();
        List<List<Object>> rows = response.getValues();
        if (rows != null) {
            for (int i = 0; i < rows.size(); i++) {
                List<Object> row = rows.get(i);
                if (row.size() >= 2 && sheetName.equals(row.get(0).toString())) {
                    int sheetRow = i + 2; // 1 for header + 1 for 0-based index
                    String updateRange = COUNTERS_SHEET + "!B" + sheetRow;
                    ValueRange body = new ValueRange().setValues(
                            Collections.singletonList(Collections.singletonList((Object) String.valueOf(newId)))
                    );
                    sheetsService.spreadsheets().values()
                            .update(spreadsheetId, updateRange, body)
                            .setValueInputOption("USER_ENTERED")
                            .execute();
                    return;
                }
            }
        }
        throw new RuntimeException("No counter row found for sheet: " + sheetName);
    }

    protected List<List<Object>> getAllRows() throws IOException {
        String range = sheetName + "!A2:Z";
        ValueRange response = sheetsService.spreadsheets().values()
                .get(spreadsheetId, range)
                .execute();
        List<List<Object>> values = response.getValues();
        return values != null ? values : Collections.emptyList();
    }

    protected void appendRow(List<Object> row) throws IOException {
        String range = sheetName + "!A:Z";
        ValueRange body = new ValueRange().setValues(Collections.singletonList(row));
        sheetsService.spreadsheets().values()
                .append(spreadsheetId, range, body)
                .setValueInputOption("USER_ENTERED")
                .setInsertDataOption("INSERT_ROWS")
                .execute();
    }

    protected void updateRow(int rowIndex, List<Object> row) throws IOException {
        // rowIndex is 0-based from data rows; sheet row = rowIndex + 2 (1 for header, 1 for 0-based)
        int sheetRow = rowIndex + 2;
        String range = sheetName + "!A" + sheetRow + ":Z" + sheetRow;
        ValueRange body = new ValueRange().setValues(Collections.singletonList(row));
        sheetsService.spreadsheets().values()
                .update(spreadsheetId, range, body)
                .setValueInputOption("USER_ENTERED")
                .execute();
    }

    protected void deleteRow(int rowIndex) throws IOException {
        // Clear the row contents, then we'll filter out empty rows on read
        int sheetRow = rowIndex + 2;
        String range = sheetName + "!A" + sheetRow + ":Z" + sheetRow;
        ValueRange body = new ValueRange().setValues(Collections.singletonList(
                Collections.nCopies(getColumnCount(), (Object) "")
        ));
        sheetsService.spreadsheets().values()
                .update(spreadsheetId, range, body)
                .setValueInputOption("USER_ENTERED")
                .execute();
    }

    protected Optional<Integer> findRowIndexById(Long id) throws IOException {
        List<List<Object>> rows = getAllRows();
        for (int i = 0; i < rows.size(); i++) {
            List<Object> row = rows.get(i);
            if (!row.isEmpty() && !row.get(0).toString().isEmpty()) {
                try {
                    if (Long.parseLong(row.get(0).toString()) == id) {
                        return Optional.of(i);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return Optional.empty();
    }

    protected String safeGet(List<Object> row, int index) {
        if (index >= row.size() || row.get(index) == null) return "";
        return row.get(index).toString().trim();
    }

    // Flexible parser: handles "2026-01-23T06:01:46", "2026-01-23 6:01:46", "2026-01-23 06:01:46", etc.
    private static final DateTimeFormatter FLEXIBLE_DT_FMT = new DateTimeFormatterBuilder()
            .append(DateTimeFormatter.ISO_LOCAL_DATE)
            .appendLiteral(' ')
            .appendValue(ChronoField.HOUR_OF_DAY)
            .appendLiteral(':')
            .appendValue(ChronoField.MINUTE_OF_HOUR, 2)
            .appendLiteral(':')
            .appendValue(ChronoField.SECOND_OF_MINUTE, 2)
            .toFormatter();

    protected static LocalDateTime parseDateTime(String value) {
        if (value == null || value.isEmpty()) return null;
        try {
            return LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (Exception e) {
            return LocalDateTime.parse(value, FLEXIBLE_DT_FMT);
        }
    }

    protected static LocalDate parseDate(String value) {
        if (value == null || value.isEmpty()) return null;
        return LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE);
    }

    protected static final DateTimeFormatter DT_FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    protected static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    protected abstract T mapRowToEntity(List<Object> row);
    protected abstract List<Object> mapEntityToRow(T entity);
    protected abstract int getColumnCount();
}
