package com.solveda.catalogueservice.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;

import java.util.List;

/**
 * Data Transfer Object (DTO) representing the payload for a bulk import operation.
 * <p>
 * Encapsulates lists of categories and products to be imported in a single request.
 * Provides helper methods for JSON deserialization.
 * </p>
 *
 * <p>Both lists are guaranteed to be non-null after construction. If not provided, they default to empty lists.</p>
 */
public class BulkImportDTO {

    /** List of categories to be imported. */
    @Valid
    @Size(max = 5000)
    private final List<@NotNull CategoryImportDTO> categories;

    /** List of products to be imported. */
    @Valid
    @Size(max = 5000)
    private final List<@NotNull ProductImportDTO> products;

    /**
     * Default constructor.
     * Initializes categories and products to empty lists.
     */
    public BulkImportDTO() {
        this.categories = List.of();
        this.products = List.of();
    }

    /**
     * JSON-creator constructor used by Jackson for deserialization.
     * Ensures lists are non-null.
     *
     * @param categories list of categories to import; defaults to empty list if null
     * @param products list of products to import; defaults to empty list if null
     */
    @JsonCreator
    public BulkImportDTO(
            @JsonProperty("categories") List<CategoryImportDTO> categories,
            @JsonProperty("products") List<ProductImportDTO> products) {
        this.categories = categories != null ? categories : List.of();
        this.products = products != null ? products : List.of();
    }

    /**
     * Returns the list of categories to be imported.
     *
     * @return list of {@link CategoryImportDTO}, never null
     */
    public List<CategoryImportDTO> getCategories() {
        return categories;
    }

    /**
     * Returns the list of products to be imported.
     *
     * @return list of {@link ProductImportDTO}, never null
     */
    public List<ProductImportDTO> getProducts() {
        return products;
    }
}
