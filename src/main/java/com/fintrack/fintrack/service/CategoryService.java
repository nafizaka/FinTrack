package com.fintrack.fintrack.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fintrack.fintrack.dto.CategoryForm;
import com.fintrack.fintrack.model.Category;
import com.fintrack.fintrack.model.User;
import com.fintrack.fintrack.repository.BudgetRepository;
import com.fintrack.fintrack.repository.CategoryRepository;
import com.fintrack.fintrack.repository.TransactionRepository;
import com.fintrack.fintrack.repository.UserRepository;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;

    public CategoryService(
            CategoryRepository categoryRepository,
            UserRepository userRepository,
            TransactionRepository transactionRepository,
            BudgetRepository budgetRepository) {

        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.budgetRepository = budgetRepository;
    }

    public List<Category> getAllCategories(Long userId) {
        return categoryRepository
                .findByUser_UserIdOrderByCategoryNameAsc(userId);
    }

    public Category getCategory(Long categoryId, Long userId) {
        return categoryRepository
                .findByCategoryIdAndUser_UserId(categoryId, userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Kategori tidak ditemukan."
                ));
    }

    @Transactional
    public void createCategory(CategoryForm form, Long userId) {

        String name = form.getCategoryName().trim();

        boolean exists = categoryRepository
                .existsByUser_UserIdAndCategoryNameIgnoreCaseAndType(
                        userId,
                        name,
                        form.getType()
                );

        if (exists) {
            throw new IllegalArgumentException(
                    "Kategori dengan nama dan jenis tersebut sudah ada."
            );
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Pengguna tidak ditemukan."
                ));

        Category category = new Category();
        category.setUser(user);
        category.setCategoryName(name);
        category.setType(form.getType());

        categoryRepository.save(category);
    }

    @Transactional
    public void updateCategory(
            Long categoryId,
            CategoryForm form,
            Long userId) {

        Category category = getCategory(categoryId, userId);

        String name = form.getCategoryName().trim();

        boolean exists = categoryRepository
                .existsByUser_UserIdAndCategoryNameIgnoreCaseAndTypeAndCategoryIdNot(
                        userId,
                        name,
                        form.getType(),
                        categoryId
                );

        if (exists) {
            throw new IllegalArgumentException(
                    "Kategori dengan nama dan jenis tersebut sudah ada."
            );
        }

        // Periksa apakah jenis kategori akan diubah
        boolean typeChanged = category.getType() != form.getType();

        if (typeChanged) {

            boolean hasTransactions
                    = transactionRepository.existsByCategory_CategoryId(
                            categoryId
                    );

            boolean hasBudgets
                    = budgetRepository.existsByCategory_CategoryId(
                            categoryId
                    );

            if (hasTransactions || hasBudgets) {
                throw new IllegalArgumentException(
                        "Jenis kategori tidak dapat diubah karena kategori "
                        + "sudah digunakan oleh transaksi atau anggaran. "
                        + "Silakan buat kategori baru."
                );
            }
        }

        category.setCategoryName(name);
        category.setType(form.getType());

        categoryRepository.save(category);
    }

    @Transactional
    public void deleteCategory(Long categoryId, Long userId) {

        Category category = getCategory(categoryId, userId);

        boolean hasTransactions
                = transactionRepository.existsByCategory_CategoryId(
                        categoryId
                );

        boolean hasBudgets
                = budgetRepository.existsByCategory_CategoryId(
                        categoryId
                );

        if (hasTransactions || hasBudgets) {
            throw new IllegalArgumentException(
                    "Kategori tidak dapat dihapus karena masih digunakan "
                    + "oleh transaksi atau anggaran."
            );
        }

        categoryRepository.delete(category);
    }
}
