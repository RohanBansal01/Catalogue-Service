package com.solveda.catalogueservice.exception;

import com.solveda.catalogueservice.payload.ErrorStructure;
import com.solveda.catalogueservice.payload.ResponseStructure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.sql.SQLIntegrityConstraintViolationException;

/**
 * Global exception handler for the Catalogue Service API.
 *
 * <p>
 * This class intercepts exceptions thrown by controllers or service layers and
 * converts them into standardized {@link ResponseStructure} responses.
 * It ensures consistent error reporting, structured payloads, and
 * appropriate HTTP status codes for REST endpoints.
 * </p>
 *
 * <p>Key features:</p>
 * <ul>
 *     <li>Handles custom domain exceptions like ProductNotFound, InvalidProduct, etc.</li>
 *     <li>Wraps database exceptions and validation errors.</li>
 *     <li>Provides a catch-all handler for unexpected exceptions.</li>
 *     <li>Uses {@link ErrorStructure} to standardize error details.</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Builds a standardized error response with HTTP status, message, code, and source.
     *
     * @param status  HTTP status to return
     * @param message Human-readable error message
     * @param code    Unique error code
     * @param source  Logical source or layer of the error
     * @return {@link ResponseEntity} containing a structured {@link ResponseStructure}
     */
    private ResponseEntity<ResponseStructure<?>> buildErrorResponse(
            HttpStatus status, String message, String code, String source) {

        ErrorStructure error = ErrorStructure.builder()
                .errorCode(code)
                .errorMessage(message)
                .errorSource(source)
                .build();

        ResponseStructure<?> response = ResponseStructure.builder()
                .status("error")
                .data(null)
                .error(error)
                .build();

        return ResponseEntity.status(status).body(response);
    }

    // =========================
    // Product Exceptions
    // =========================

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ResponseStructure<?>> handleProductNotFound(ProductNotFoundException ex) {
        return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(),
                "PRODUCT_NOT_FOUND", "ProductService");
    }

    @ExceptionHandler(InvalidProductException.class)
    public ResponseEntity<ResponseStructure<?>> handleInvalidProduct(InvalidProductException ex) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, ex.getMessage(),
                "INVALID_PRODUCT_DATA", "ProductValidation");
    }

    // =========================
    // Inventory Exceptions
    // =========================

    @ExceptionHandler(InvalidInventoryOperationException.class)
    public ResponseEntity<ResponseStructure<?>> handleInvalidInventory(InvalidInventoryOperationException ex) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, ex.getMessage(),
                "INVALID_INVENTORY_OPERATION", "InventoryService");
    }

    // =========================
    // Price Exceptions
    // =========================

    @ExceptionHandler(InvalidPriceException.class)
    public ResponseEntity<ResponseStructure<?>> handleInvalidPrice(InvalidPriceException ex) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, ex.getMessage(),
                "INVALID_PRICE_DATA", "PriceService");
    }

    // =========================
    // Category Exceptions
    // =========================

    @ExceptionHandler(CategoryNotFoundException.class)
    public ResponseEntity<ResponseStructure<?>> handleCategoryNotFound(CategoryNotFoundException ex) {
        return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(),
                "CATEGORY_NOT_FOUND", "CategoryService");
    }

    @ExceptionHandler(InvalidCategoryException.class)
    public ResponseEntity<ResponseStructure<?>> handleInvalidCategory(InvalidCategoryException ex) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, ex.getMessage(),
                "INVALID_CATEGORY_DATA", "CategoryValidation");
    }

    @ExceptionHandler(CategoryAlreadyExistsException.class)
    public ResponseEntity<ResponseStructure<?>> handleCategoryAlreadyExists(CategoryAlreadyExistsException ex) {
        return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(),
                "CATEGORY_ALREADY_EXISTS", "CategoryService");
    }

    // =========================
    // Database Exceptions
    // =========================

    @ExceptionHandler(DatabaseOperationException.class)
    public ResponseEntity<ResponseStructure<?>> handleDatabaseError(DatabaseOperationException ex) {
        return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Database operation failed",
                "DATABASE_ERROR", "DatabaseLayer");
    }

    @ExceptionHandler(SQLIntegrityConstraintViolationException.class)
    public ResponseEntity<ResponseStructure<?>> handleSQLConstraint(SQLIntegrityConstraintViolationException ex) {
        return buildErrorResponse(HttpStatus.CONFLICT,
                "Database constraint violation",
                "DB_CONSTRAINT_ERROR", "DatabaseLayer");
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ResponseStructure<?>> handleDataAccess(DataAccessException ex) {
        return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                "Database access error",
                "DB_ACCESS_ERROR", "DatabaseLayer");
    }

    // =========================
    // Validation Exceptions
    // =========================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ResponseStructure<?>> handleValidation(MethodArgumentNotValidException ex) {
        var field = ex.getBindingResult().getFieldError();
        String message = field == null ? "Invalid data" : field.getField() + " " + field.getDefaultMessage();
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Validation failed: " + message,
                "VALIDATION_ERROR", "Validation");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ResponseStructure<?>> handleIllegalArgument(IllegalArgumentException ex) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Invalid request",
                "BAD_REQUEST", "RequestValidation");
    }

    // =========================
    // Catch-All
    // =========================

    @ExceptionHandler({org.springframework.dao.DataIntegrityViolationException.class,
            org.springframework.dao.ConcurrencyFailureException.class,
            org.springframework.dao.DuplicateKeyException.class})
    public ResponseEntity<ResponseStructure<?>> conflict(Exception ex) {
        return buildErrorResponse(HttpStatus.CONFLICT, "Conflicting data or concurrent update",
                "CONFLICT", "Persistence");
    }

    @ExceptionHandler({org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            org.springframework.data.mapping.PropertyReferenceException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class,
            org.springframework.web.method.annotation.HandlerMethodValidationException.class})
    public ResponseEntity<ResponseStructure<?>> badRequest(Exception ex) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Invalid request parameter",
                "BAD_REQUEST", "RequestValidation");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ResponseStructure<?>> handleGeneric(Exception ex) {
        if (ex instanceof org.springframework.web.ErrorResponse error) {
            var status = HttpStatus.resolve(error.getStatusCode().value());
            if (status != null && status.is4xxClientError()) {
                return buildErrorResponse(status, status.getReasonPhrase(), "REQUEST_ERROR", "HTTP");
            }
        }
        logger.error("Unexpected error occurred: ", ex);
        return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error",
                "INTERNAL_ERROR", "GlobalExceptionHandler");
    }
    /**
     * Test Case: POST_Create_Product_Invalid_CategoryId_Type_400
     *
     * <p>
     * This test validates the behavior of the Create Product API when an invalid
     * data type is provided for {@code categoryId}.
     * </p>
     *
     * <p>
     * The {@code categoryId} field is expected to be of type {@link java.lang.Long}.
     * Supplying a non-numeric value (e.g., a String such as {@code "abc"}) causes
     * a JSON deserialization failure before the request reaches the controller
     * or validation layer.
     * </p>
     *
     * <p>
     * As a result, Spring throws a {@code HttpMessageNotReadableException}, which
     * is intercepted by the {@code GlobalExceptionHandler}. Since the error occurs
     * at the framework level during request parsing, business validation logic
     * is not executed.
     * </p>
     *
     * <p>
     * This test ensures that such malformed requests are properly handled and
     * a consistent error response is returned.
     * </p>
     */

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ResponseStructure<?>> handleInvalidJsonPayload(
            HttpMessageNotReadableException ex) {

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                "Invalid request payload or field type mismatch",
                "INVALID_REQUEST",
                "RequestDeserialization"
        );
    }


    /**
     * Handles {@link PriceNotFoundException} thrown by controller methods.
     * <p>
     * Returns a standardized error response with HTTP status 404 (Not Found)
     * and a custom error code for client-side processing.
     * </p>
     *
     * @param ex the {@link PriceNotFoundException} that was thrown
     * @return a {@link ResponseEntity} containing a {@link ResponseStructure} with error details:
     *         <ul>
     *             <li>HTTP status: 404 NOT_FOUND</li>
     *             <li>Error message from the exception</li>
     *             <li>Custom error code: "PRICE_NOT_FOUND"</li>
     *             <li>Originating service: "PriceService"</li>
     *         </ul>
     */
    @ExceptionHandler(PriceNotFoundException.class)
    public ResponseEntity<ResponseStructure<?>> handlePriceNotFound(PriceNotFoundException ex) {
        return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(),
                "PRICE_NOT_FOUND", "PriceService");
    }


}
