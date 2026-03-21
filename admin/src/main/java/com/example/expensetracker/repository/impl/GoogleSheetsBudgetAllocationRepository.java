package com.example.expensetracker.repository.impl;

import com.example.expensetracker.model.BudgetAllocation;
import com.example.expensetracker.repository.BudgetAllocationRepository;
import com.google.api.services.sheets.v4.Sheets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Repository
public class GoogleSheetsBudgetAllocationRepository extends AbstractGoogleSheetsRepository<BudgetAllocation> implements BudgetAllocationRepository {

    private static final String SHEET_NAME = "Budget_Allocations";
    private static final int COLUMN_COUNT = 5;

    public GoogleSheetsBudgetAllocationRepository(Sheets sheetsService, String spreadsheetId) {
        super(sheetsService, spreadsheetId, SHEET_NAME);
    }

    @Override
    protected BudgetAllocation mapRowToEntity(List<Object> row) {
        BudgetAllocation ba = new BudgetAllocation();
        ba.setId(Long.parseLong(safeGet(row, 0)));
        ba.setCategoryId(Long.parseLong(safeGet(row, 1)));
        ba.setAllocatedAmount(new BigDecimal(safeGet(row, 2)));
        ba.setCreatedAt(parseDateTime(safeGet(row, 3)));
        ba.setUpdatedAt(parseDateTime(safeGet(row, 4)));
        return ba;
    }

    @Override
    protected List<Object> mapEntityToRow(BudgetAllocation ba) {
        List<Object> row = new ArrayList<>();
        row.add(ba.getId().toString());
        row.add(ba.getCategoryId().toString());
        row.add(ba.getAllocatedAmount().toPlainString());
        row.add(ba.getCreatedAt() != null ? ba.getCreatedAt().format(DT_FMT) : "");
        row.add(ba.getUpdatedAt() != null ? ba.getUpdatedAt().format(DT_FMT) : "");
        return row;
    }

    @Override
    protected int getColumnCount() {
        return COLUMN_COUNT;
    }

    @Override
    public List<BudgetAllocation> findAll() {
        try {
            return getAllRows().stream()
                    .filter(row -> !row.isEmpty() && !safeGet(row, 0).isEmpty())
                    .map(this::mapRowToEntity)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("Error fetching all budget allocations", e);
            throw new RuntimeException("Failed to fetch budget allocations from Google Sheets", e);
        }
    }

    @Override
    public Optional<BudgetAllocation> findById(Long id) {
        return findAll().stream().filter(ba -> ba.getId().equals(id)).findFirst();
    }

    @Override
    public BudgetAllocation save(BudgetAllocation budgetAllocation) {
        try {
            LocalDateTime now = LocalDateTime.now();
            if (budgetAllocation.getId() == null) {
                budgetAllocation.setId(generateId());
                budgetAllocation.setCreatedAt(now);
                budgetAllocation.setUpdatedAt(now);
                appendRow(mapEntityToRow(budgetAllocation));
            } else {
                budgetAllocation.setUpdatedAt(now);
                Optional<Integer> rowIdx = findRowIndexById(budgetAllocation.getId());
                if (rowIdx.isPresent()) {
                    updateRow(rowIdx.get(), mapEntityToRow(budgetAllocation));
                } else {
                    budgetAllocation.setCreatedAt(now);
                    appendRow(mapEntityToRow(budgetAllocation));
                }
            }
            return budgetAllocation;
        } catch (Exception e) {
            log.error("Error saving budget allocation", e);
            throw new RuntimeException("Failed to save budget allocation to Google Sheets", e);
        }
    }

    @Override
    public void deleteById(Long id) {
        try {
            Optional<Integer> rowIdx = findRowIndexById(id);
            rowIdx.ifPresent(idx -> {
                try {
                    deleteRow(idx);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        } catch (Exception e) {
            log.error("Error deleting budget allocation {}", id, e);
            throw new RuntimeException("Failed to delete budget allocation from Google Sheets", e);
        }
    }

    @Override
    public boolean existsById(Long id) {
        return findById(id).isPresent();
    }

    @Override
    public Optional<BudgetAllocation> findByCategoryId(Long categoryId) {
        return findAll().stream().filter(ba -> ba.getCategoryId().equals(categoryId)).findFirst();
    }

    @Override
    public boolean existsByCategoryId(Long categoryId) {
        return findByCategoryId(categoryId).isPresent();
    }

    @Override
    public void deleteByCategoryId(Long categoryId) {
        try {
            List<List<Object>> rows = getAllRows();
            for (int i = 0; i < rows.size(); i++) {
                List<Object> row = rows.get(i);
                if (!row.isEmpty() && !safeGet(row, 0).isEmpty()) {
                    String catId = safeGet(row, 1);
                    if (!catId.isEmpty() && Long.parseLong(catId) == categoryId) {
                        deleteRow(i);
                        return;
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error deleting budget allocation by category {}", categoryId, e);
            throw new RuntimeException("Failed to delete budget allocation from Google Sheets", e);
        }
    }
}
