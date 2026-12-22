package com.solveda.catalogueservice.service.impl;

import com.solveda.catalogueservice.dto.*;
import com.solveda.catalogueservice.service.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Slf4j
@RequiredArgsConstructor
public class BulkImportServiceImpl implements BulkImportService {
    private final PlatformTransactionManager transactions;
    private final CategoryService categories;
    private final ProductService products;
    private final ProductInventoryService inventory;
    private final ProductPriceService prices;

    @Override
    public BulkImportResultDTO importData(BulkImportDTO request, int categorySize, int productSize) {
        if (request == null || categorySize < 1 || productSize < 1) {
            throw new IllegalArgumentException("Import data and positive batch sizes are required");
        }
        var errors = new ArrayList<String>();
        int categoryCount = process("Category", request.getCategories(), categorySize, this::category, errors);
        int productCount = process("Product", request.getProducts(), productSize, this::product, errors);
        return new BulkImportResultDTO(categoryCount, productCount, errors);
    }

    private boolean category(CategoryImportDTO row) {
        if (categories.getCategoryByTitle(row.title()).isPresent()) return false;
        categories.createCategory(row.title(), row.description());
        return true;
    }

    private boolean product(ProductImportDTO row) {
        var category = categories.getCategoryByTitle(row.categoryTitle())
                .orElseThrow(() -> new IllegalArgumentException("Missing category"));
        if (products.getProductByNameAndCategory(row.name(), category.getId()).isPresent()) return false;
        var product = products.createProduct(row.name(), row.description(), category.getId());
        if (row.stockQuantity() != null) inventory.createInventory(product.getId(), row.stockQuantity());
        if (!row.isPriceComplete()) throw new IllegalArgumentException("Incomplete price");
        if (row.price() != null) prices.createPrice(product.getId(), row.currency(), row.price());
        return true;
    }

    private <T> int process(String type, List<T> rows, int size, Predicate<T> insert, List<String> errors) {
        var tx = new TransactionTemplate(transactions);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        int committed = 0;
        for (int start = 0; start < rows.size(); ) {
            int end = start + Math.min(size, rows.size() - start);
            var batch = rows.subList(start, end);
            String label = type + " rows " + (start + 1) + "-" + end;
            try {
                int count = tx.execute(status -> {
                    int added = 0;
                    for (T row : batch) {
                        if (insert.test(row)) added++;
                    }
                    return added;
                });
                committed += count;
                if (count < batch.size()) errors.add(label + ": skipped " + (batch.size() - count) + " duplicates");
            } catch (RuntimeException ex) {
                log.warn("{} failed", label, ex);
                errors.add(label + ": batch failed, check data and references");
            }
            start = end;
        }
        return committed;
    }
}
