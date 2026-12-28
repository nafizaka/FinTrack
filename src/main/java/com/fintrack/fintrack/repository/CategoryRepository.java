package com.fintrack.fintrack.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.fintrack.fintrack.model.Category;
import com.fintrack.fintrack.model.TransactionType;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByUser_UserIdOrderByCategoryNameAsc(Long userId);

    Optional<Category> findByCategoryIdAndUser_UserId(
            Long categoryId,
            Long userId
    );

    boolean existsByUser_UserIdAndCategoryNameIgnoreCaseAndType(
            Long userId,
            String categoryName,
            TransactionType type
    );

    boolean existsByUser_UserIdAndCategoryNameIgnoreCaseAndTypeAndCategoryIdNot(
            Long userId,
            String categoryName,
            TransactionType type,
            Long categoryId
    );

    boolean existsByCategoryIdAndUser_UserId(
            Long categoryId,
            Long userId
    );
}
