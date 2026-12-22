CREATE TABLE categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(500),
    active BOOLEAN NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE products (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500) NOT NULL,
    category_id BIGINT NOT NULL,
    sku VARCHAR(255) NOT NULL UNIQUE,
    active BOOLEAN NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_category FOREIGN KEY (category_id) REFERENCES categories(id),
    CONSTRAINT uq_category_product UNIQUE (category_id, name)
);

CREATE TABLE product_inventory (
    product_id BIGINT PRIMARY KEY,
    available_quantity INT NOT NULL CHECK (available_quantity >= 0),
    reserved_quantity INT NOT NULL CHECK (reserved_quantity >= 0),
    last_updated TIMESTAMP(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_inventory_product FOREIGN KEY (product_id) REFERENCES products(id)
);

CREATE TABLE product_prices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    currency VARCHAR(3) NOT NULL,
    amount DECIMAL(19,4) NOT NULL CHECK (amount > 0),
    valid_from TIMESTAMP(6) NOT NULL,
    valid_to TIMESTAMP(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    -- NULLs allow multiple historical rows but only one open interval.
    open_slot INT GENERATED ALWAYS AS (CASE WHEN valid_to IS NULL THEN 1 ELSE NULL END),
    CONSTRAINT fk_price_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT uq_open_price UNIQUE (product_id, currency, open_slot),
    CHECK (valid_to IS NULL OR valid_to >= valid_from)
);
CREATE INDEX ix_prices_active ON product_prices(product_id, valid_to, valid_from);
CREATE INDEX ix_inventory_available ON product_inventory(available_quantity);
CREATE INDEX ix_products_active ON products(active, id);
