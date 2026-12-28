package com.example.expensetracker.repository.impl;

import com.example.expensetracker.enums.TransactionType;
import com.example.expensetracker.model.Transaction;
import com.example.expensetracker.repository.TransactionRepository;
import com.google.api.services.sheets.v4.Sheets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Repository
public class GoogleSheetsTransactionRepository extends AbstractGoogleSheetsRepository<Transaction> implements TransactionRepository {

    private static final String SHEET_NAME = "Transactions";
    private static final int COLUMN_COUNT = 11;

    public GoogleSheetsTransactionRepository(Sheets sheetsService, String spreadsheetId) {
        super(sheetsService, spreadsheetId, SHEET_NAME);
    }

    @Override
    protected Transaction mapRowToEntity(List<Object> row) {
        Transaction t = new Transaction();
        t.setId(Long.parseLong(safeGet(row, 0)));
        t.setAccountId(Long.parseLong(safeGet(row, 1)));
        t.setCategoryId(Long.parseLong(safeGet(row, 2)));
        t.setAmount(new BigDecimal(safeGet(row, 3)));
        t.setTransactionType(TransactionType.valueOf(safeGet(row, 4)));
        t.setTransactionDate(parseDate(safeGet(row, 5)));
        t.setDescription(safeGet(row, 6));
        t.setNotes(safeGet(row, 7));
        t.setTransferReferenceId(safeGet(row, 8).isEmpty() ? null : safeGet(row, 8));
        t.setCreatedAt(parseDateTime(safeGet(row, 9)));
        t.setUpdatedAt(parseDateTime(safeGet(row, 10)));
        return t;
    }

    @Override
    protected List<Object> mapEntityToRow(Transaction t) {
        List<Object> row = new ArrayList<>();
        row.add(t.getId().toString());
        row.add(t.getAccountId().toString());
        row.add(t.getCategoryId().toString());
        row.add(t.getAmount().toPlainString());
        row.add(t.getTransactionType().name());
        row.add(t.getTransactionDate() != null ? t.getTransactionDate().format(DATE_FMT) : "");
        row.add(t.getDescription() != null ? t.getDescription() : "");
        row.add(t.getNotes() != null ? t.getNotes() : "");
        row.add(t.getTransferReferenceId() != null ? t.getTransferReferenceId() : "");
        row.add(t.getCreatedAt() != null ? t.getCreatedAt().format(DT_FMT) : "");
        row.add(t.getUpdatedAt() != null ? t.getUpdatedAt().format(DT_FMT) : "");
        return row;
    }

    @Override
    protected int getColumnCount() {
        return COLUMN_COUNT;
    }

    @Override
    public List<Transaction> findAll() {
        try {
            return getAllRows().stream()
                    .filter(row -> !row.isEmpty() && !safeGet(row, 0).isEmpty())
                    .map(this::mapRowToEntity)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("Error fetching all transactions", e);
            throw new RuntimeException("Failed to fetch transactions from Google Sheets", e);
        }
    }

    @Override
    public Optional<Transaction> findById(Long id) {
        return findAll().stream().filter(t -> t.getId().equals(id)).findFirst();
    }

    @Override
    public Transaction save(Transaction transaction) {
        try {
            LocalDateTime now = LocalDateTime.now();
            if (transaction.getId() == null) {
                transaction.setId(generateId());
                transaction.setCreatedAt(now);
                transaction.setUpdatedAt(now);
                appendRow(mapEntityToRow(transaction));
            } else {
                transaction.setUpdatedAt(now);
                Optional<Integer> rowIdx = findRowIndexById(transaction.getId());
                if (rowIdx.isPresent()) {
                    updateRow(rowIdx.get(), mapEntityToRow(transaction));
                } else {
                    transaction.setCreatedAt(now);
                    appendRow(mapEntityToRow(transaction));
                }
            }
            return transaction;
        } catch (Exception e) {
            log.error("Error saving transaction", e);
            throw new RuntimeException("Failed to save transaction to Google Sheets", e);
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
            log.error("Error deleting transaction {}", id, e);
            throw new RuntimeException("Failed to delete transaction from Google Sheets", e);
        }
    }

    @Override
    public boolean existsById(Long id) {
        return findById(id).isPresent();
    }

    @Override
    public List<Transaction> findByAccountId(Long accountId) {
        return findAll().stream().filter(t -> t.getAccountId().equals(accountId)).collect(Collectors.toList());
    }

    @Override
    public List<Transaction> findByCategoryId(Long categoryId) {
        return findAll().stream().filter(t -> t.getCategoryId().equals(categoryId)).collect(Collectors.toList());
    }

    @Override
    public List<Transaction> findByTransactionType(TransactionType transactionType) {
        return findAll().stream().filter(t -> t.getTransactionType() == transactionType).collect(Collectors.toList());
    }

    @Override
    public List<Transaction> findByTransactionDateBetween(LocalDate startDate, LocalDate endDate) {
        return findAll().stream()
                .filter(t -> t.getTransactionDate() != null
                        && !t.getTransactionDate().isBefore(startDate)
                        && !t.getTransactionDate().isAfter(endDate))
                .collect(Collectors.toList());
    }

    @Override
    public List<Transaction> findByAccountIdAndTransactionDateBetween(Long accountId, LocalDate startDate, LocalDate endDate) {
        return findByTransactionDateBetween(startDate, endDate).stream()
                .filter(t -> t.getAccountId().equals(accountId))
                .collect(Collectors.toList());
    }

    @Override
    public List<Transaction> findByCategoryIdAndTransactionDateBetween(Long categoryId, LocalDate startDate, LocalDate endDate) {
        return findByTransactionDateBetween(startDate, endDate).stream()
                .filter(t -> t.getCategoryId().equals(categoryId))
                .collect(Collectors.toList());
    }

    @Override
    public List<Transaction> findByTransferReferenceId(String transferReferenceId) {
        return findAll().stream()
                .filter(t -> transferReferenceId.equals(t.getTransferReferenceId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Transaction> findTop10ByOrderByTransactionDateDescIdDesc() {
        return findAll().stream()
                .sorted(Comparator.comparing(Transaction::getTransactionDate, Comparator.reverseOrder())
                        .thenComparing(Transaction::getId, Comparator.reverseOrder()))
                .limit(10)
                .collect(Collectors.toList());
    }

    @Override
    public BigDecimal sumAmountByCategoryIdAndDateRange(Long categoryId, LocalDate startDate, LocalDate endDate) {
        return findByCategoryIdAndTransactionDateBetween(categoryId, startDate, endDate).stream()
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public BigDecimal sumExpenseAmountByCategoryIdAndDateRange(Long categoryId, LocalDate startDate, LocalDate endDate) {
        List<Transaction> txns = findByCategoryIdAndTransactionDateBetween(categoryId, startDate, endDate);

        // Track which transfer reference IDs we've already counted (only count one side)
        Set<String> countedTransferRefs = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;

        // Sort by ID to ensure we pick the MIN id for transfers (matching the original SQL)
        txns.sort(Comparator.comparing(Transaction::getId));

        for (Transaction t : txns) {
            if (t.getTransactionType() == TransactionType.EXPENSE) {
                total = total.add(t.getAmount());
            } else if (t.getTransactionType() == TransactionType.TRANSFER) {
                String ref = t.getTransferReferenceId();
                if (ref != null && !countedTransferRefs.contains(ref)) {
                    total = total.add(t.getAmount());
                    countedTransferRefs.add(ref);
                }
            }
        }
        return total;
    }

    @Override
    public List<Object[]> getMonthlySpendingByCategory(TransactionType transactionType, LocalDate startDate, LocalDate endDate) {
        Map<Long, BigDecimal> categoryTotals = findByTransactionDateBetween(startDate, endDate).stream()
                .filter(t -> t.getTransactionType() == transactionType)
                .collect(Collectors.groupingBy(
                        Transaction::getCategoryId,
                        Collectors.reducing(BigDecimal.ZERO, Transaction::getAmount, BigDecimal::add)
                ));

        return categoryTotals.entrySet().stream()
                .map(entry -> new Object[]{entry.getKey(), entry.getValue()})
                .collect(Collectors.toList());
    }
}
