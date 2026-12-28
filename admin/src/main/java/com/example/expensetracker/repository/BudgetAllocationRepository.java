package com.example.expensetracker.repository;

import com.example.expensetracker.model.BudgetAllocation;

import java.util.List;
import java.util.Optional;

public interface BudgetAllocationRepository {

    List<BudgetAllocation> findAll();

    Optional<BudgetAllocation> findById(Long id);

    BudgetAllocation save(BudgetAllocation budgetAllocation);

    void deleteById(Long id);

    boolean existsById(Long id);

    Optional<BudgetAllocation> findByCategoryId(Long categoryId);

    boolean existsByCategoryId(Long categoryId);

    void deleteByCategoryId(Long categoryId);
}
