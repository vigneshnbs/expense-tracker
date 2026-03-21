package com.example.expensetracker.repository;

import com.example.expensetracker.enums.AccountType;
import com.example.expensetracker.model.Account;

import java.util.List;
import java.util.Optional;

public interface AccountRepository {

    List<Account> findAll();

    Optional<Account> findById(Long id);

    Account save(Account account);

    void deleteById(Long id);

    boolean existsById(Long id);

    List<Account> findByIsActiveTrue();

    List<Account> findByAccountType(AccountType accountType);

    List<Account> findByAccountTypeAndIsActiveTrue(AccountType accountType);
}
