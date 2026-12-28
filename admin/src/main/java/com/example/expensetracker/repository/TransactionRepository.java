package com.example.expensetracker.repository;

import com.example.expensetracker.enums.TransactionType;
import com.example.expensetracker.model.Transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository {

    List<Transaction> findAll();

    Optional<Transaction> findById(Long id);

    Transaction save(Transaction transaction);

    void deleteById(Long id);

    boolean existsById(Long id);

    List<Transaction> findByAccountId(Long accountId);

    List<Transaction> findByCategoryId(Long categoryId);

    List<Transaction> findByTransactionType(TransactionType transactionType);

    List<Transaction> findByTransactionDateBetween(LocalDate startDate, LocalDate endDate);

    List<Transaction> findByAccountIdAndTransactionDateBetween(Long accountId, LocalDate startDate, LocalDate endDate);

    List<Transaction> findByCategoryIdAndTransactionDateBetween(Long categoryId, LocalDate startDate, LocalDate endDate);

    List<Transaction> findByTransferReferenceId(String transferReferenceId);

    List<Transaction> findTop10ByOrderByTransactionDateDescIdDesc();

    BigDecimal sumAmountByCategoryIdAndDateRange(Long categoryId, LocalDate startDate, LocalDate endDate);

    BigDecimal sumExpenseAmountByCategoryIdAndDateRange(Long categoryId, LocalDate startDate, LocalDate endDate);

    List<Object[]> getMonthlySpendingByCategory(TransactionType transactionType, LocalDate startDate, LocalDate endDate);
}
