package com.example.expensetracker.service;

import com.example.expensetracker.model.Account;
import com.example.expensetracker.model.BudgetAllocation;
import com.example.expensetracker.model.Category;
import com.example.expensetracker.model.Transaction;
import com.example.expensetracker.repository.AccountRepository;
import com.example.expensetracker.repository.BudgetAllocationRepository;
import com.example.expensetracker.repository.CategoryRepository;
import com.example.expensetracker.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One-time migration service to populate Google Sheets with data.
 *
 * Since the MySQL DataSource is disabled, this service cannot read from MySQL directly.
 * To perform a full MySQL -> Google Sheets migration:
 *   1. Temporarily re-enable MySQL in application.properties (uncomment datasource config,
 *      remove the spring.autoconfigure.exclude line)
 *   2. Add a second set of JPA repositories (e.g. in a "jpa" sub-package)
 *   3. Inject both JPA repos (source) and Google Sheets repos (target) into this service
 *   4. Call POST /api/admin/migrate
 *
 * As configured, this service validates that the Google Sheets connection works
 * by reading current row counts from each sheet.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataMigrationService {

    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetAllocationRepository budgetAllocationRepository;

    /**
     * Validate Google Sheets connectivity and return current data counts.
     */
    public Map<String, Object> validateConnection() {
        Map<String, Object> result = new LinkedHashMap<>();
        log.info("=== Google Sheets Connection Validation ===");

        try {
            List<Account> accounts = accountRepository.findAll();
            result.put("accounts_count", accounts.size());
            log.info("Accounts sheet: {} rows", accounts.size());
        } catch (Exception e) {
            result.put("accounts_error", e.getMessage());
            log.error("Failed to read Accounts sheet", e);
        }

        try {
            List<Category> categories = categoryRepository.findAll();
            result.put("categories_count", categories.size());
            log.info("Categories sheet: {} rows", categories.size());
        } catch (Exception e) {
            result.put("categories_error", e.getMessage());
            log.error("Failed to read Categories sheet", e);
        }

        try {
            List<Transaction> transactions = transactionRepository.findAll();
            result.put("transactions_count", transactions.size());
            log.info("Transactions sheet: {} rows", transactions.size());
        } catch (Exception e) {
            result.put("transactions_error", e.getMessage());
            log.error("Failed to read Transactions sheet", e);
        }

        try {
            List<BudgetAllocation> budgets = budgetAllocationRepository.findAll();
            result.put("budget_allocations_count", budgets.size());
            log.info("Budget_Allocations sheet: {} rows", budgets.size());
        } catch (Exception e) {
            result.put("budget_allocations_error", e.getMessage());
            log.error("Failed to read Budget_Allocations sheet", e);
        }

        result.put("status", result.containsKey("accounts_error") || result.containsKey("categories_error")
                || result.containsKey("transactions_error") || result.containsKey("budget_allocations_error")
                ? "PARTIAL_FAILURE" : "OK");

        log.info("=== Validation Complete: {} ===", result.get("status"));
        return result;
    }

    /**
     * Migrate data by writing provided lists to Google Sheets.
     * Call this programmatically or extend with MySQL JPA source repos for a full migration.
     */
    public Map<String, Object> migrateData(
            List<Account> accounts,
            List<Category> categories,
            List<Transaction> transactions,
            List<BudgetAllocation> budgetAllocations
    ) {
        Map<String, Object> result = new LinkedHashMap<>();
        log.info("=== Starting Data Migration to Google Sheets ===");

        // 1. Migrate Accounts
        int accountCount = 0;
        for (Account account : accounts) {
            try {
                accountRepository.save(account);
                accountCount++;
                log.debug("Migrated account: {} (ID: {})", account.getAccountName(), account.getId());
            } catch (Exception e) {
                log.error("Failed to migrate account ID {}: {}", account.getId(), e.getMessage());
            }
        }
        result.put("accounts_migrated", accountCount);
        log.info("Migrated {}/{} accounts", accountCount, accounts.size());

        // 2. Migrate Categories
        int categoryCount = 0;
        for (Category category : categories) {
            try {
                categoryRepository.save(category);
                categoryCount++;
                log.debug("Migrated category: {} (ID: {})", category.getName(), category.getId());
            } catch (Exception e) {
                log.error("Failed to migrate category ID {}: {}", category.getId(), e.getMessage());
            }
        }
        result.put("categories_migrated", categoryCount);
        log.info("Migrated {}/{} categories", categoryCount, categories.size());

        // 3. Migrate Transactions
        int transactionCount = 0;
        for (Transaction transaction : transactions) {
            try {
                transactionRepository.save(transaction);
                transactionCount++;
                log.debug("Migrated transaction ID: {}", transaction.getId());
            } catch (Exception e) {
                log.error("Failed to migrate transaction ID {}: {}", transaction.getId(), e.getMessage());
            }
        }
        result.put("transactions_migrated", transactionCount);
        log.info("Migrated {}/{} transactions", transactionCount, transactions.size());

        // 4. Migrate Budget Allocations
        int budgetCount = 0;
        for (BudgetAllocation budget : budgetAllocations) {
            try {
                budgetAllocationRepository.save(budget);
                budgetCount++;
                log.debug("Migrated budget allocation ID: {}", budget.getId());
            } catch (Exception e) {
                log.error("Failed to migrate budget allocation ID {}: {}", budget.getId(), e.getMessage());
            }
        }
        result.put("budget_allocations_migrated", budgetCount);
        log.info("Migrated {}/{} budget allocations", budgetCount, budgetAllocations.size());

        result.put("status", "COMPLETED");
        log.info("=== Migration Complete ===");
        return result;
    }
}
