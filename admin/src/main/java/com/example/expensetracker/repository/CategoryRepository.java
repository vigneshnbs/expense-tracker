package com.example.expensetracker.repository;

import com.example.expensetracker.enums.CategoryType;
import com.example.expensetracker.model.Category;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository {

    List<Category> findAll();

    Optional<Category> findById(Long id);

    Category save(Category category);

    void deleteById(Long id);

    boolean existsById(Long id);

    List<Category> findByType(CategoryType type);

    List<Category> findByParentCategoryId(Long parentCategoryId);

    List<Category> findByParentCategoryIdIsNull();

    Optional<Category> findByName(String name);

    boolean existsByName(String name);
}
