package com.fintrack.fintrack.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.fintrack.fintrack.dto.BudgetForm;
import com.fintrack.fintrack.model.Budget;
import com.fintrack.fintrack.model.Category;
import com.fintrack.fintrack.model.User;
import com.fintrack.fintrack.repository.CategoryRepository;
import com.fintrack.fintrack.repository.UserRepository;
import com.fintrack.fintrack.service.BudgetService;

@ExtendWith(MockitoExtension.class)
class BudgetControllerTest {

    @Mock
    private BudgetService budgetService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private BudgetController budgetController;

    private User user;
    private UserDetails userDetails;

    @BeforeEach
    void setUp() {

        user = mock(User.class);

        when(user.getUserId()).thenReturn(1L);

        userDetails = org.springframework.security.core.userdetails.User
                .withUsername("test@example.com")
                .password("password")
                .roles("USER")
                .build();

        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));
    }

    // Menyiapkan kategori untuk form
    private void mockCategories() {

        when(categoryRepository
                .findByUser_UserIdOrderByCategoryNameAsc(1L))
                .thenReturn(List.of());
    }

    // Membuat form anggaran valid
    private BudgetForm createValidForm() {

        BudgetForm form = new BudgetForm();

        form.setCategoryId(1L);
        form.setAmountLimit(new BigDecimal("1000000"));
        form.setMonth(11);
        form.setYear(2026);

        return form;
    }

    // 1. Menampilkan daftar anggaran
    @Test
    void testShowBudgets() {

        when(budgetService.getBudgets(
                anyLong(),
                anyInt(),
                anyInt()
        )).thenReturn(List.of());

        ExtendedModelMap model = new ExtendedModelMap();

        String view = budgetController.budgets(
                userDetails,
                null,
                null,
                model
        );

        assertEquals("budgets", view);

        assertTrue(model.containsAttribute("budgets"));
        assertTrue(model.containsAttribute("totalExpenses"));
        assertTrue(model.containsAttribute("remainingBudgets"));
        assertTrue(model.containsAttribute("selectedMonth"));
        assertTrue(model.containsAttribute("selectedYear"));
        assertTrue(model.containsAttribute("budgetStatuses"));

        verify(budgetService).getBudgets(
                eq(1L),
                anyInt(),
                anyInt()
        );
    }

    // 2. Menampilkan form tambah anggaran
    @Test
    void testShowNewBudgetForm() {

        mockCategories();

        ExtendedModelMap model = new ExtendedModelMap();

        String view = budgetController.newBudget(
                userDetails,
                model
        );

        assertEquals("budget-form", view);

        assertTrue(model.containsAttribute("form"));
        assertTrue(model.containsAttribute("categories"));

        assertEquals(
                "Tambah Anggaran",
                model.get("pageTitle")
        );

        assertEquals(
                "/budgets/save",
                model.get("formAction")
        );
    }

    // 3. Menyimpan anggaran berhasil
    @Test
    void testSaveBudgetSuccess() {

        BudgetForm form = createValidForm();

        BindingResult result = mock(BindingResult.class);

        when(result.hasErrors()).thenReturn(false);

        RedirectAttributesModelMap redirectAttributes
                = new RedirectAttributesModelMap();

        String view = budgetController.saveBudget(
                form,
                result,
                userDetails,
                new ExtendedModelMap(),
                redirectAttributes
        );

        assertEquals(
                "redirect:/budgets?month=11&year=2026",
                view
        );

        verify(budgetService).createBudget(form, 1L);

        assertEquals(
                "Anggaran berhasil ditambahkan.",
                redirectAttributes.getFlashAttributes()
                        .get("successMessage")
        );
    }

    // 4. Validasi form tambah anggaran gagal
    @Test
    void testSaveBudgetValidationError() {

        BudgetForm form = new BudgetForm();

        BindingResult result = mock(BindingResult.class);

        when(result.hasErrors()).thenReturn(true);

        mockCategories();

        ExtendedModelMap model = new ExtendedModelMap();

        String view = budgetController.saveBudget(
                form,
                result,
                userDetails,
                model,
                new RedirectAttributesModelMap()
        );

        assertEquals("budget-form", view);

        assertEquals(
                "Tambah Anggaran",
                model.get("pageTitle")
        );

        assertEquals(
                "/budgets/save",
                model.get("formAction")
        );

        verify(budgetService, never())
                .createBudget(any(), anyLong());
    }

    // 5. Kesalahan bisnis ketika menyimpan anggaran
    @Test
    void testSaveBudgetBusinessError() {

        BudgetForm form = createValidForm();

        BindingResult result = mock(BindingResult.class);

        when(result.hasErrors()).thenReturn(false);

        doThrow(new IllegalArgumentException(
                "Anggaran untuk kategori dan periode tersebut sudah ada."
        )).when(budgetService).createBudget(form, 1L);

        mockCategories();

        ExtendedModelMap model = new ExtendedModelMap();

        String view = budgetController.saveBudget(
                form,
                result,
                userDetails,
                model,
                new RedirectAttributesModelMap()
        );

        assertEquals("budget-form", view);

        assertEquals(
                "Tambah Anggaran",
                model.get("pageTitle")
        );

        assertEquals(
                "/budgets/save",
                model.get("formAction")
        );

        verify(result).reject(
                "budgetError",
                "Anggaran untuk kategori dan periode tersebut sudah ada."
        );

        verify(budgetService).createBudget(form, 1L);
    }

    // 6. Menampilkan form edit anggaran
    @Test
    void testEditBudget() {

        Budget budget = mock(Budget.class);
        Category category = mock(Category.class);

        when(budgetService.getBudget(1L, 1L))
                .thenReturn(budget);

        when(budget.getCategory())
                .thenReturn(category);

        when(category.getCategoryId())
                .thenReturn(2L);

        when(budget.getAmountLimit())
                .thenReturn(new BigDecimal("1000000"));

        when(budget.getMonth()).thenReturn(11);
        when(budget.getYear()).thenReturn(2026);

        mockCategories();

        ExtendedModelMap model = new ExtendedModelMap();

        String view = budgetController.editBudget(
                1L,
                userDetails,
                model
        );

        assertEquals("budget-form", view);

        assertEquals(1L, model.get("budgetId"));

        assertEquals(
                "Edit Anggaran",
                model.get("pageTitle")
        );

        BudgetForm form = (BudgetForm) model.get("form");

        assertEquals(2L, form.getCategoryId());

        assertEquals(
                new BigDecimal("1000000"),
                form.getAmountLimit()
        );

        assertEquals(11, form.getMonth());
        assertEquals(2026, form.getYear());
    }

    // 7. Memperbarui anggaran berhasil
    @Test
    void testUpdateBudgetSuccess() {

        BudgetForm form = createValidForm();

        form.setAmountLimit(new BigDecimal("1500000"));

        BindingResult result = mock(BindingResult.class);

        when(result.hasErrors()).thenReturn(false);

        RedirectAttributesModelMap redirectAttributes
                = new RedirectAttributesModelMap();

        String view = budgetController.updateBudget(
                1L,
                form,
                result,
                userDetails,
                new ExtendedModelMap(),
                redirectAttributes
        );

        assertEquals(
                "redirect:/budgets?month=11&year=2026",
                view
        );

        verify(budgetService).updateBudget(
                1L,
                form,
                1L
        );

        assertEquals(
                "Anggaran berhasil diperbarui.",
                redirectAttributes.getFlashAttributes()
                        .get("successMessage")
        );
    }

    // 8. Validasi form edit anggaran gagal
    @Test
    void testUpdateBudgetValidationError() {

        BudgetForm form = new BudgetForm();

        BindingResult result = mock(BindingResult.class);

        when(result.hasErrors()).thenReturn(true);

        mockCategories();

        ExtendedModelMap model = new ExtendedModelMap();

        String view = budgetController.updateBudget(
                1L,
                form,
                result,
                userDetails,
                model,
                new RedirectAttributesModelMap()
        );

        assertEquals("budget-form", view);

        assertEquals(1L, model.get("budgetId"));

        assertEquals(
                "Edit Anggaran",
                model.get("pageTitle")
        );

        assertEquals(
                "/budgets/update/1",
                model.get("formAction")
        );

        verify(budgetService, never())
                .updateBudget(anyLong(), any(), anyLong());
    }

    // 9. Kesalahan bisnis ketika memperbarui anggaran
    @Test
    void testUpdateBudgetBusinessError() {

        BudgetForm form = createValidForm();

        BindingResult result = mock(BindingResult.class);

        when(result.hasErrors()).thenReturn(false);

        doThrow(new IllegalArgumentException(
                "Anggaran untuk kategori dan periode tersebut sudah ada."
        )).when(budgetService).updateBudget(1L, form, 1L);

        mockCategories();

        ExtendedModelMap model = new ExtendedModelMap();

        String view = budgetController.updateBudget(
                1L,
                form,
                result,
                userDetails,
                model,
                new RedirectAttributesModelMap()
        );

        assertEquals("budget-form", view);

        assertEquals(1L, model.get("budgetId"));

        assertEquals(
                "Edit Anggaran",
                model.get("pageTitle")
        );

        assertEquals(
                "/budgets/update/1",
                model.get("formAction")
        );

        verify(result).reject(
                "budgetError",
                "Anggaran untuk kategori dan periode tersebut sudah ada."
        );

        verify(budgetService).updateBudget(1L, form, 1L);
    }

    // 10. Menghapus anggaran
    @Test
    void testDeleteBudget() {

        Budget budget = mock(Budget.class);

        when(budgetService.getBudget(1L, 1L))
                .thenReturn(budget);

        when(budget.getMonth()).thenReturn(11);
        when(budget.getYear()).thenReturn(2026);

        RedirectAttributesModelMap redirectAttributes
                = new RedirectAttributesModelMap();

        String view = budgetController.deleteBudget(
                1L,
                userDetails,
                redirectAttributes
        );

        assertEquals(
                "redirect:/budgets?month=11&year=2026",
                view
        );

        verify(budgetService).deleteBudget(1L, 1L);

        assertEquals(
                "Anggaran berhasil dihapus.",
                redirectAttributes.getFlashAttributes()
                        .get("successMessage")
        );
    }
}
