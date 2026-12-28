package com.example.expensetracker.repository.impl;

import com.example.expensetracker.enums.AccountType;
import com.example.expensetracker.model.Account;
import com.example.expensetracker.repository.AccountRepository;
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
public class GoogleSheetsAccountRepository extends AbstractGoogleSheetsRepository<Account> implements AccountRepository {

    private static final String SHEET_NAME = "Accounts";
    private static final int COLUMN_COUNT = 7;

    public GoogleSheetsAccountRepository(Sheets sheetsService, String spreadsheetId) {
        super(sheetsService, spreadsheetId, SHEET_NAME);
    }

    @Override
    protected Account mapRowToEntity(List<Object> row) {
        Account account = new Account();
        account.setId(Long.parseLong(safeGet(row, 0)));
        account.setAccountName(safeGet(row, 1));
        account.setAccountType(AccountType.valueOf(safeGet(row, 2)));
        account.setCurrentBalance(new BigDecimal(safeGet(row, 3)));
        String activeVal = safeGet(row, 4).toLowerCase();
        account.setIsActive("true".equals(activeVal) || "1".equals(activeVal) || "yes".equals(activeVal));
        account.setCreatedAt(parseDateTime(safeGet(row, 5)));
        account.setUpdatedAt(parseDateTime(safeGet(row, 6)));
        return account;
    }

    @Override
    protected List<Object> mapEntityToRow(Account account) {
        List<Object> row = new ArrayList<>();
        row.add(account.getId().toString());
        row.add(account.getAccountName());
        row.add(account.getAccountType().name());
        row.add(account.getCurrentBalance().toPlainString());
        row.add(String.valueOf(account.getIsActive()));
        row.add(account.getCreatedAt() != null ? account.getCreatedAt().format(DT_FMT) : "");
        row.add(account.getUpdatedAt() != null ? account.getUpdatedAt().format(DT_FMT) : "");
        return row;
    }

    @Override
    protected int getColumnCount() {
        return COLUMN_COUNT;
    }

    @Override
    public List<Account> findAll() {
        try {
            return getAllRows().stream()
                    .filter(row -> !row.isEmpty() && !safeGet(row, 0).isEmpty())
                    .map(this::mapRowToEntity)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("Error fetching all accounts", e);
            throw new RuntimeException("Failed to fetch accounts from Google Sheets", e);
        }
    }

    @Override
    public Optional<Account> findById(Long id) {
        return findAll().stream().filter(a -> a.getId().equals(id)).findFirst();
    }

    @Override
    public Account save(Account account) {
        try {
            LocalDateTime now = LocalDateTime.now();
            if (account.getId() == null) {
                // New entity
                account.setId(generateId());
                account.setCreatedAt(now);
                account.setUpdatedAt(now);
                if (account.getCurrentBalance() == null) account.setCurrentBalance(BigDecimal.ZERO);
                if (account.getIsActive() == null) account.setIsActive(true);
                appendRow(mapEntityToRow(account));
            } else {
                // Update existing
                account.setUpdatedAt(now);
                Optional<Integer> rowIdx = findRowIndexById(account.getId());
                if (rowIdx.isPresent()) {
                    updateRow(rowIdx.get(), mapEntityToRow(account));
                } else {
                    // ID set but not found in sheet - treat as insert
                    account.setCreatedAt(now);
                    appendRow(mapEntityToRow(account));
                }
            }
            return account;
        } catch (Exception e) {
            log.error("Error saving account", e);
            throw new RuntimeException("Failed to save account to Google Sheets", e);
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
            log.error("Error deleting account {}", id, e);
            throw new RuntimeException("Failed to delete account from Google Sheets", e);
        }
    }

    @Override
    public boolean existsById(Long id) {
        return findById(id).isPresent();
    }

    @Override
    public List<Account> findByIsActiveTrue() {
        return findAll().stream().filter(a -> Boolean.TRUE.equals(a.getIsActive())).collect(Collectors.toList());
    }

    @Override
    public List<Account> findByAccountType(AccountType accountType) {
        return findAll().stream().filter(a -> a.getAccountType() == accountType).collect(Collectors.toList());
    }

    @Override
    public List<Account> findByAccountTypeAndIsActiveTrue(AccountType accountType) {
        return findAll().stream()
                .filter(a -> a.getAccountType() == accountType && Boolean.TRUE.equals(a.getIsActive()))
                .collect(Collectors.toList());
    }
}
