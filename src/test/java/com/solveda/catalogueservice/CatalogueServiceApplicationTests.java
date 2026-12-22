package com.solveda.catalogueservice;

import com.solveda.catalogueservice.dto.*;
import com.solveda.catalogueservice.exception.InvalidPriceException;
import com.solveda.catalogueservice.model.Currency;
import com.solveda.catalogueservice.model.Product;
import com.solveda.catalogueservice.model.ProductInventory;
import com.solveda.catalogueservice.repository.*;
import com.solveda.catalogueservice.service.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class CatalogueServiceApplicationTests {
    @Autowired MockMvc api;
    @Autowired BulkImportService imports;
    @Autowired ProductService products;
    @Autowired CategoryService categories;
    @Autowired ProductPriceService prices;
    @Autowired ProductInventoryRepository inventory;
    @Autowired ProductPriceRepository history;
    @Value("Bearer ${catalogue.admin-token}") String admin;
    @Value("Bearer ${catalogue.reader-token}") String reader;

    @Test
    void reserveReleaseAndClearConserveStock() {
        var stock = ProductInventory.create(1L, 10);
        stock.reserve(6);
        stock.release(2);
        assertThat(stock.getReservedQuantity()).isEqualTo(4);
        assertThat(stock.availableStock()).isEqualTo(6);
        assertThatThrownBy(() -> stock.reserve(7)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> stock.release(5)).isInstanceOf(IllegalStateException.class);
        stock.clearReservations();
        stock.clearReservations();
        assertThat(stock.availableStock()).isEqualTo(10);
    }

    @Test
    void nullDescriptionCannotReplaceValidDescription() {
        var product = Product.create("Desk", "Oak", 1L, "D");
        assertThatThrownBy(() -> product.changeDescription(null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(product.getDescription()).isEqualTo("Oak");
    }

    @Test
    void failedPriceRollsBackWholeBatchAndRetryRepairsIt() {
        var category = categories.createCategory("Import", "Batch");
        var first = row("First", "USD");
        var second = row("Second", "INR");
        var request = new BulkImportDTO(List.of(), List.of(first, second, row("Bad", "ZZZ")));
        long before = inventory.count();
        var result = imports.importData(request, 1, 2);
        assertThat(result.getProductsImported()).isEqualTo(2);
        assertThat(result.getErrors()).hasSize(1);
        assertThat(inventory.count()).isEqualTo(before + 2);
        assertThat(products.getProductByNameAndCategory("Bad", category.getId())).isEmpty();
        var retry = new BulkImportDTO(List.of(), List.of(first, second, row("Bad", "EUR")));
        assertThat(imports.importData(retry, 1, 2).getProductsImported()).isOne();
        assertThat(inventory.count()).isEqualTo(before + 3);
    }

    private ProductImportDTO row(String name, String code) {
        return new ProductImportDTO(name, "Description", "Import", 0, new BigDecimal("19.9500"), code);
    }

    @Test
    void failedSecondRowUndoesFirstRowInSameBatch() {
        var category = categories.createCategory("Rollback", "Batch");
        var good = new ProductImportDTO("Good", "Description", "Rollback", 3, BigDecimal.ONE, "USD");
        var bad = new ProductImportDTO("Bad", "Description", "Rollback", 3, BigDecimal.ONE, "ZZZ");
        var result = imports.importData(new BulkImportDTO(List.of(), List.of(good, bad)), 1, 2);
        assertThat(result.getProductsImported()).isZero();
        assertThat(products.getProductsByCategory(category.getId())).isEmpty();
    }

    @Test
    void priceHistoryAndPaginationStayProductScoped() {
        var category = categories.createCategory("Pricing", null);
        var a = products.createProduct("A", "One", category.getId());
        var b = products.createProduct("B", "Two", category.getId());
        var old = prices.createPrice(a.getId(), "INR", BigDecimal.ONE);
        prices.createPrice(b.getId(), "INR", BigDecimal.TEN);
        prices.changePrice(old.getId(), new BigDecimal("2.50"));
        var page = prices.getActivePrices(a.getId(), PageRequest.of(0, 10));
        assertThat(page.content()).hasSize(1);
        assertThat(page.content().getFirst().getProductId()).isEqualTo(a.getId());
        assertThat(history.findByProductId(a.getId())).hasSize(2);
        assertThat(prices.getPrice(old.getId()).orElseThrow().getAmount()).isEqualByComparingTo("1");
        assertThatThrownBy(() -> prices.changePrice(old.getId(), BigDecimal.TEN))
                .isInstanceOf(InvalidPriceException.class);
        assertThat(prices.getActivePrice(a.getId(), Currency.INR).orElseThrow().getAmount())
                .isEqualByComparingTo("2.50");
    }

    @Test
    void credentialsAndRolesAreEnforced() throws Exception {
        api.perform(get("/actuator/health")).andExpect(status().isOk());
        api.perform(get("/products")).andExpect(status().isUnauthorized());
        api.perform(get("/products").header("Authorization", "Bearer wrong")).andExpect(status().isUnauthorized());
        api.perform(get("/products").header("Authorization", reader)).andExpect(status().isOk());
        api.perform(post("/products").header("Authorization", reader)).andExpect(status().isForbidden());
        api.perform(post("/api/categories").header("Authorization", admin)
                .contentType("application/json").content("{\"title\":\"Admin\"}")).andExpect(status().isCreated());
    }

    @Test
    void missingRecordsAndInvalidPaginationHaveClientErrors() throws Exception {
        for (var path : List.of("/inventory/99999", "/prices/99999")) {
            api.perform(get(path).header("Authorization", reader)).andExpect(status().isNotFound());
        }
        api.perform(get("/products?size=101").header("Authorization", reader)).andExpect(status().isBadRequest());
    }

    @Test
    void bothImportPathsRejectIncompletePrices() throws Exception {
        String json = """
                {"products":[{"name":"P","description":"D","categoryTitle":"C","price":3}]}
                """;
        api.perform(post("/bulk/import-json").header("Authorization", admin)
                .contentType("application/json").content(json)).andExpect(status().isBadRequest());
        var file = new MockMultipartFile("file", "data.json", "application/json", json.getBytes());
        api.perform(multipart("/bulk/import-file").file(file).header("Authorization", admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    void staleStockUpdateCannotOverwriteCommittedReservation() {
        var category = categories.createCategory("Locks", null);
        var product = products.createProduct("Locked", "Stock", category.getId());
        inventory.saveAndFlush(ProductInventory.create(product.getId(), 5));
        var first = inventory.findById(product.getId()).orElseThrow();
        var stale = inventory.findById(product.getId()).orElseThrow();
        first.reserve(3);
        inventory.saveAndFlush(first);
        stale.reserve(4);
        assertThatThrownBy(() -> inventory.saveAndFlush(stale))
                .isInstanceOf(org.springframework.dao.OptimisticLockingFailureException.class);
        assertThat(inventory.findById(product.getId()).orElseThrow().availableStock()).isEqualTo(2);
    }

    @Test
    void databaseRejectsTwoOpenPricesInSameCurrency() {
        var category = categories.createCategory("Unique price", null);
        var product = products.createProduct("Keyboard", "USB", category.getId());
        prices.createPrice(product.getId(), "USD", BigDecimal.ONE);
        var duplicate = com.solveda.catalogueservice.model.ProductPrice.create(
                product.getId(), Currency.USD, BigDecimal.TEN);
        assertThatThrownBy(() -> history.saveAndFlush(duplicate))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void orphanProductIsRejected() throws Exception {
        api.perform(post("/products").header("Authorization", admin).contentType("application/json")
                .content("""
                        {"name":"Orphan","description":"No parent","categoryId":999999}
                        """)).andExpect(status().isNotFound());
    }

    @Test
    void excessPrecisionDoesNotRetireCurrentPrice() {
        var category = categories.createCategory("Precision", null);
        var product = products.createProduct("Keyboard", "Wireless", category.getId());
        var original = prices.createPrice(product.getId(), "USD", BigDecimal.ONE);
        assertThatThrownBy(() -> prices.createPrice(product.getId(), "USD", new BigDecimal("1.00001")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(prices.getActivePrice(product.getId(), Currency.USD).orElseThrow().getId())
                .isEqualTo(original.getId());
    }
}
