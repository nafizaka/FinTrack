package com.fintrack.fintrack.controller;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.ui.ExtendedModelMap;

import com.fintrack.fintrack.model.Transaction;
import com.fintrack.fintrack.model.TransactionType;
import com.fintrack.fintrack.model.User;
import com.fintrack.fintrack.repository.CategoryRepository;
import com.fintrack.fintrack.repository.UserRepository;
import com.fintrack.fintrack.service.TransactionService;

@ExtendWith(MockitoExtension.class)
class TransactionControllerTest {

    @Mock
    private TransactionService transactionService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private TransactionController transactionController;

    private User user;
    private UserDetails userDetails;

    @BeforeEach
    void setUp() {

        user = new User();
        user.setUserId(1L);
        user.setName("Test User");
        user.setEmail("test@example.com");

        userDetails = org.springframework.security.core.userdetails.User
                .withUsername("test@example.com")
                .password("password")
                .roles("USER")
                .build();

        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));

        when(categoryRepository
                .findByUser_UserIdOrderByCategoryNameAsc(1L))
                .thenReturn(List.of());
    }

    // 1. Kategori tidak valid harus menghasilkan daftar kosong
    @Test
    void testInvalidCategoryReturnsEmptyTransactions() {

        when(categoryRepository
                .existsByCategoryIdAndUser_UserId(999L, 1L))
                .thenReturn(false);

        ExtendedModelMap model = new ExtendedModelMap();

        String view = transactionController.transactions(
                userDetails,
                null,
                999L,
                null,
                null,
                model
        );

        assertEquals("transactions", view);

        assertEquals(
                "Kategori tidak ditemukan atau bukan milik pengguna.",
                model.get("errorMessage")
        );

        assertEquals(
                List.of(),
                model.get("transactions")
        );

        assertNotNull(model.get("categories"));

        // Filter ID tetap dicatat pada model
        assertEquals(999L, model.get("filterCategoryId"));

        // Service tidak boleh mencari seluruh transaksi
        verifyNoInteractions(transactionService);
    }

    // 2. Kategori valid tetap dapat menampilkan hasil filter
    @Test
    void testValidCategoryReturnsFilteredTransactions() {

        Transaction transaction = new Transaction();

        List<Transaction> expectedTransactions = List.of(transaction);

        when(categoryRepository
                .existsByCategoryIdAndUser_UserId(7L, 1L))
                .thenReturn(true);

        when(transactionService.getFilteredTransactions(
                1L,
                TransactionType.INCOME,
                7L,
                null,
                null
        )).thenReturn(expectedTransactions);

        ExtendedModelMap model = new ExtendedModelMap();

        String view = transactionController.transactions(
                userDetails,
                TransactionType.INCOME,
                7L,
                null,
                null,
                model
        );

        assertEquals("transactions", view);

        assertEquals(
                expectedTransactions,
                model.get("transactions")
        );

        assertEquals(7L, model.get("filterCategoryId"));

        verify(transactionService).getFilteredTransactions(
                1L,
                TransactionType.INCOME,
                7L,
                null,
                null
        );
    }

    // 3. Rentang tanggal tidak valid juga harus menghasilkan daftar kosong
    @Test
    void testInvalidDateRangeReturnsEmptyTransactions() {

        ExtendedModelMap model = new ExtendedModelMap();

        String view = transactionController.transactions(
                userDetails,
                null,
                null,
                java.time.LocalDate.of(2026, 12, 20),
                java.time.LocalDate.of(2026, 12, 10),
                model
        );

        assertEquals("transactions", view);

        assertEquals(
                "Tanggal mulai tidak boleh melebihi tanggal akhir.",
                model.get("errorMessage")
        );

        assertEquals(
                List.of(),
                model.get("transactions")
        );

        verifyNoInteractions(transactionService);
    }
}
