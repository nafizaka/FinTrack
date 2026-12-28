package com.fintrack.fintrack.controller;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.fintrack.fintrack.model.Transaction;
import com.fintrack.fintrack.model.TransactionType;
import com.fintrack.fintrack.model.User;
import com.fintrack.fintrack.repository.UserRepository;
import com.fintrack.fintrack.service.TransactionService;

@Controller
public class ReportController {

    private final TransactionService transactionService;
    private final UserRepository userRepository;

    public ReportController(
            TransactionService transactionService,
            UserRepository userRepository) {
        this.transactionService = transactionService;
        this.userRepository = userRepository;
    }

    @GetMapping("/reports")
    public String reports(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate,
            Model model) {

        User user = userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(()
                        -> new RuntimeException("Pengguna tidak ditemukan"));

        // Default periode: awal bulan sampai hari ini
        LocalDate today = LocalDate.now();

        if (startDate == null) {
            startDate = today.withDayOfMonth(1);
        }

        if (endDate == null) {
            endDate = today;
        }

        List<Transaction> transactions = List.of();

        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;
        BigDecimal balance = BigDecimal.ZERO;

        boolean invalidDate = startDate.isAfter(endDate);

        if (!invalidDate) {
            transactions = transactionService.getFilteredTransactions(
                    user.getUserId(),
                    null,
                    null,
                    startDate,
                    endDate
            );

            income = transactions.stream()
                    .filter(t -> t.getType() == TransactionType.INCOME)
                    .map(Transaction::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            expense = transactions.stream()
                    .filter(t -> t.getType() == TransactionType.EXPENSE)
                    .map(Transaction::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            balance = income.subtract(expense);
        }

        // Rekap pemasukan berdasarkan kategori
        Map<String, BigDecimal> incomeByCategory = transactions.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .collect(Collectors.groupingBy(
                        t -> t.getCategory().getCategoryName(),
                        TreeMap::new,
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                Transaction::getAmount,
                                BigDecimal::add
                        )
                ));

// Rekap pengeluaran berdasarkan kategori
        Map<String, BigDecimal> expenseByCategory = transactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .collect(Collectors.groupingBy(
                        t -> t.getCategory().getCategoryName(),
                        TreeMap::new,
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                Transaction::getAmount,
                                BigDecimal::add
                        )
                ));

        model.addAttribute("user", user);
        model.addAttribute("transactions", transactions);
        model.addAttribute("income", income);
        model.addAttribute("expense", expense);
        model.addAttribute("balance", balance);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        model.addAttribute("invalidDate", invalidDate);
        model.addAttribute("incomeByCategory", incomeByCategory);
        model.addAttribute("expenseByCategory", expenseByCategory);
        return "reports";
    }

    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> exportPdf(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate) {

        if (startDate.isAfter(endDate)) {
            return ResponseEntity.badRequest()
                    .body("Rentang tanggal tidak valid."
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        User user = userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(()
                        -> new RuntimeException("Pengguna tidak ditemukan"));

        List<Transaction> transactions
                = transactionService.getFilteredTransactions(
                        user.getUserId(),
                        null,
                        null,
                        startDate,
                        endDate
                );

        BigDecimal income = transactions.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal expense = transactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal balance = income.subtract(expense);

        NumberFormat currency
                = NumberFormat.getCurrencyInstance(new Locale("id", "ID"));

        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, output);

            document.open();

            Font titleFont = new Font(
                    Font.HELVETICA, 18, Font.BOLD
            );

            Font headingFont = new Font(
                    Font.HELVETICA, 12, Font.BOLD
            );

            Paragraph title = new Paragraph(
                    "LAPORAN KEUANGAN FINTRACK",
                    titleFont
            );

            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);

            document.add(new Paragraph(" "));

            document.add(new Paragraph(
                    "Nama Pengguna: " + user.getName()
            ));

            document.add(new Paragraph(
                    "Email: " + user.getEmail()
            ));

            document.add(new Paragraph(
                    "Periode: " + startDate + " sampai " + endDate
            ));

            document.add(new Paragraph(" "));
            document.add(new Paragraph(
                    "RINGKASAN KEUANGAN", headingFont
            ));

            document.add(new Paragraph(
                    "Total Pemasukan: " + currency.format(income)
            ));

            document.add(new Paragraph(
                    "Total Pengeluaran: " + currency.format(expense)
            ));

            document.add(new Paragraph(
                    "Saldo Bersih: " + currency.format(balance)
            ));

            document.add(new Paragraph(" "));
            document.add(new Paragraph(
                    "RINCIAN TRANSAKSI", headingFont
            ));

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{2, 4, 3, 2, 3});

            String[] headers = {
                "Tanggal", "Deskripsi", "Kategori", "Jenis", "Nominal"
            };

            for (String header : headers) {
                PdfPCell cell = new PdfPCell(
                        new Phrase(header, headingFont)
                );

                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(cell);
            }

            for (Transaction transaction : transactions) {

                table.addCell(transaction.getTransactionDate().toString());

                String description = transaction.getDescription();

                table.addCell(
                        description == null || description.isBlank()
                        ? "-"
                        : description
                );

                table.addCell(
                        transaction.getCategory().getCategoryName()
                );

                String type = transaction.getType()
                        == TransactionType.INCOME
                                ? "Pemasukan"
                                : "Pengeluaran";

                table.addCell(type);

                table.addCell(
                        currency.format(transaction.getAmount())
                );
            }

            document.add(table);
            document.close();

            byte[] pdfBytes = output.toByteArray();

            return ResponseEntity.ok()
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=laporan-fintrack.pdf"
                    )
                    .contentType(MediaType.APPLICATION_PDF)
                    .contentLength(pdfBytes.length)
                    .body(pdfBytes);

        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

}
