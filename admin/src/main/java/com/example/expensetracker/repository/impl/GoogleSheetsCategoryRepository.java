package com.example.expensetracker.repository.impl;

import com.example.expensetracker.enums.CategoryType;
import com.example.expensetracker.model.Category;
import com.example.expensetracker.repository.CategoryRepository;
import com.google.api.services.sheets.v4.Sheets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Repository
public class GoogleSheetsCategoryRepository extends AbstractGoogleSheetsRepository<Category> implements CategoryRepository {

    private static final String SHEET_NAME = "Categories";
    private static final int COLUMN_COUNT = 6;

    public GoogleSheetsCategoryRepository(Sheets sheetsService, String spreadsheetId) {
        super(sheetsService, spreadsheetId, SHEET_NAME);
    }

    @Override
    protected Category mapRowToEntity(List<Object> row) {
        Category category = new Category();
        category.setId(Long.parseLong(safeGet(row, 0)));
        category.setName(safeGet(row, 1));
        category.setType(CategoryType.valueOf(safeGet(row, 2)));
        String parentId = safeGet(row, 3);
        category.setParentCategoryId(parentId.isEmpty() ? null : Long.parseLong(parentId));
        category.setColorCode(safeGet(row, 4));
        category.setCreatedAt(parseDateTime(safeGet(row, 5)));
        return category;
    }

    @Override
    protected List<Object> mapEntityToRow(Category category) {
        List<Object> row = new ArrayList<>();
        row.add(category.getId().toString());
        row.add(category.getName());
        row.add(category.getType().name());
        row.add(category.getParentCategoryId() != null ? category.getParentCategoryId().toString() : "");
        row.add(category.getColorCode() != null ? category.getColorCode() : "");
        row.add(category.getCreatedAt() != null ? category.getCreatedAt().format(DT_FMT) : "");
        return row;
    }

    @Override
    protected int getColumnCount() {
        return COLUMN_COUNT;
    }

    @Override
    public List<Category> findAll() {
        try {
            return getAllRows().stream()
                    .filter(row -> !row.isEmpty() && !safeGet(row, 0).isEmpty())
                    .map(this::mapRowToEntity)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("Error fetching all categories", e);
            throw new RuntimeException("Failed to fetch categories from Google Sheets", e);
        }
    }

    @Override
    public Optional<Category> findById(Long id) {
        return findAll().stream().filter(c -> c.getId().equals(id)).findFirst();
    }

    @Override
    public Category save(Category category) {
        try {
            LocalDateTime now = LocalDateTime.now();
            if (category.getId() == null) {
                category.setId(generateId());
                category.setCreatedAt(now);
                appendRow(mapEntityToRow(category));
            } else {
                Optional<Integer> rowIdx = findRowIndexById(category.getId());
                if (rowIdx.isPresent()) {
                    updateRow(rowIdx.get(), mapEntityToRow(category));
                } else {
                    category.setCreatedAt(now);
                    appendRow(mapEntityToRow(category));
                }
            }
            return category;
        } catch (Exception e) {
            log.error("Error saving category", e);
            throw new RuntimeException("Failed to save category to Google Sheets", e);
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
            log.error("Error deleting category {}", id, e);
            throw new RuntimeException("Failed to delete category from Google Sheets", e);
        }
    }

    @Override
    public boolean existsById(Long id) {
        return findById(id).isPresent();
    }

    @Override
    public List<Category> findByType(CategoryType type) {
        return findAll().stream().filter(c -> c.getType() == type).collect(Collectors.toList());
    }

    @Override
    public List<Category> findByParentCategoryId(Long parentCategoryId) {
        return findAll().stream()
                .filter(c -> parentCategoryId.equals(c.getParentCategoryId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Category> findByParentCategoryIdIsNull() {
        return findAll().stream()
                .filter(c -> c.getParentCategoryId() == null)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<Category> findByName(String name) {
        return findAll().stream().filter(c -> c.getName().equalsIgnoreCase(name)).findFirst();
    }

    @Override
    public boolean existsByName(String name) {
        return findByName(name).isPresent();
    }
}
