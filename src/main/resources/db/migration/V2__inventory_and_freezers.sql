CREATE TABLE units (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(20) NOT NULL,
    label VARCHAR(60) NOT NULL,
    dimension VARCHAR(20) NOT NULL,
    PRIMARY KEY (id), UNIQUE KEY uk_units_code (code),
    CONSTRAINT ck_unit_dimension CHECK (dimension IN ('PIECE','MASS','VOLUME','PACK'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE product_categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id), UNIQUE KEY uk_product_categories_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sku VARCHAR(60) NOT NULL,
    category_id BIGINT NOT NULL,
    name VARCHAR(180) NOT NULL,
    base_unit_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    min_alert_qty DECIMAL(18,6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id), UNIQUE KEY uk_products_sku (sku),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES product_categories(id),
    CONSTRAINT fk_products_base_unit FOREIGN KEY (base_unit_id) REFERENCES units(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE product_unit_conversions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    unit_id BIGINT NOT NULL,
    factor_to_base DECIMAL(18,6) NOT NULL,
    PRIMARY KEY (id), UNIQUE KEY uk_product_unit (product_id, unit_id),
    CONSTRAINT ck_conversion_positive CHECK (factor_to_base > 0),
    CONSTRAINT fk_conversion_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_conversion_unit FOREIGN KEY (unit_id) REFERENCES units(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_entries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    label_code VARCHAR(50) NOT NULL,
    warehouse_id BIGINT NOT NULL,
    entered_by BIGINT NOT NULL,
    entry_at DATETIME(6) NOT NULL,
    status VARCHAR(20) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    note VARCHAR(500) NULL,
    PRIMARY KEY (id), UNIQUE KEY uk_stock_entry_code (label_code), UNIQUE KEY uk_stock_entry_idem (idempotency_key),
    CONSTRAINT fk_entry_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses(id),
    CONSTRAINT fk_entry_user FOREIGN KEY (entered_by) REFERENCES users(id),
    CONSTRAINT ck_entry_status CHECK (status IN ('DRAFT','VALIDATED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_entry_lines (
    id BIGINT NOT NULL AUTO_INCREMENT,
    entry_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity DECIMAL(18,6) NOT NULL,
    unit_id BIGINT NOT NULL,
    factor_snapshot DECIMAL(18,6) NOT NULL,
    quantity_base DECIMAL(18,6) NOT NULL,
    unit_cost DECIMAL(18,4) NULL,
    PRIMARY KEY (id), CONSTRAINT ck_entry_qty CHECK (quantity > 0),
    CONSTRAINT fk_entry_line_entry FOREIGN KEY (entry_id) REFERENCES stock_entries(id),
    CONSTRAINT fk_entry_line_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_entry_line_unit FOREIGN KEY (unit_id) REFERENCES units(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_exits (
    id BIGINT NOT NULL AUTO_INCREMENT,
    exit_code VARCHAR(50) NOT NULL,
    warehouse_id BIGINT NOT NULL,
    created_by BIGINT NOT NULL,
    validated_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    exit_at DATETIME(6) NULL,
    reason VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    note VARCHAR(500) NULL,
    PRIMARY KEY (id), UNIQUE KEY uk_stock_exit_code (exit_code), UNIQUE KEY uk_stock_exit_idem (idempotency_key),
    CONSTRAINT fk_exit_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses(id),
    CONSTRAINT fk_exit_creator FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_exit_validator FOREIGN KEY (validated_by) REFERENCES users(id),
    CONSTRAINT ck_exit_status CHECK (status IN ('PENDING','VALIDATED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_exit_lines (
    id BIGINT NOT NULL AUTO_INCREMENT,
    exit_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity DECIMAL(18,6) NOT NULL,
    unit_id BIGINT NOT NULL,
    factor_snapshot DECIMAL(18,6) NOT NULL,
    quantity_base DECIMAL(18,6) NOT NULL,
    PRIMARY KEY (id), CONSTRAINT ck_exit_qty CHECK (quantity > 0),
    CONSTRAINT fk_exit_line_exit FOREIGN KEY (exit_id) REFERENCES stock_exits(id),
    CONSTRAINT fk_exit_line_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_exit_line_unit FOREIGN KEY (unit_id) REFERENCES units(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_balances (
    warehouse_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    on_hand_base DECIMAL(18,6) NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (warehouse_id, product_id),
    CONSTRAINT ck_depot_stock_non_negative CHECK (on_hand_base >= 0),
    CONSTRAINT fk_balance_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses(id),
    CONSTRAINT fk_balance_product FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_movements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    warehouse_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity_delta_base DECIMAL(18,6) NOT NULL,
    movement_type VARCHAR(30) NOT NULL,
    source_type VARCHAR(40) NOT NULL,
    source_line_id BIGINT NOT NULL,
    actor_user_id BIGINT NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id), UNIQUE KEY uk_stock_movement_source (source_type, source_line_id, movement_type),
    CONSTRAINT fk_movement_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses(id),
    CONSTRAINT fk_movement_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_movement_actor FOREIGN KEY (actor_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_corrections (
    id BIGINT NOT NULL AUTO_INCREMENT,
    correction_code VARCHAR(50) NOT NULL,
    warehouse_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity_delta_base DECIMAL(18,6) NOT NULL,
    reason VARCHAR(255) NOT NULL,
    performed_by BIGINT NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_stock_correction_code (correction_code),
    UNIQUE KEY uk_stock_correction_idem (idempotency_key),
    CONSTRAINT ck_correction_non_zero CHECK (quantity_delta_base <> 0),
    CONSTRAINT fk_correction_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses(id),
    CONSTRAINT fk_correction_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_correction_user FOREIGN KEY (performed_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE freezers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sales_point_id BIGINT NOT NULL,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(120) NOT NULL,
    allocation_priority INT NOT NULL DEFAULT 100,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id), UNIQUE KEY uk_freezer_code (code),
    CONSTRAINT fk_freezer_sales_point FOREIGN KEY (sales_point_id) REFERENCES sales_points(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE freezer_replenishments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    replenishment_code VARCHAR(50) NOT NULL,
    stock_exit_id BIGINT NOT NULL,
    freezer_id BIGINT NOT NULL,
    confirmed_by BIGINT NOT NULL,
    confirmed_at DATETIME(6) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    PRIMARY KEY (id), UNIQUE KEY uk_replenishment_code (replenishment_code),
    UNIQUE KEY uk_replenishment_exit (stock_exit_id), UNIQUE KEY uk_replenishment_idem (idempotency_key),
    CONSTRAINT fk_replenishment_exit FOREIGN KEY (stock_exit_id) REFERENCES stock_exits(id),
    CONSTRAINT fk_replenishment_freezer FOREIGN KEY (freezer_id) REFERENCES freezers(id),
    CONSTRAINT fk_replenishment_user FOREIGN KEY (confirmed_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE freezer_replenishment_lines (
    id BIGINT NOT NULL AUTO_INCREMENT,
    replenishment_id BIGINT NOT NULL,
    stock_exit_line_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    bottle_quantity DECIMAL(18,6) NOT NULL,
    PRIMARY KEY (id), UNIQUE KEY uk_replenishment_exit_line (stock_exit_line_id),
    CONSTRAINT ck_bottle_qty_positive CHECK (bottle_quantity > 0 AND bottle_quantity = FLOOR(bottle_quantity)),
    CONSTRAINT fk_replenishment_line_header FOREIGN KEY (replenishment_id) REFERENCES freezer_replenishments(id),
    CONSTRAINT fk_replenishment_line_exit FOREIGN KEY (stock_exit_line_id) REFERENCES stock_exit_lines(id),
    CONSTRAINT fk_replenishment_line_product FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE freezer_stock_balances (
    freezer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    on_hand_bottles DECIMAL(18,6) NOT NULL DEFAULT 0,
    reserved_bottles DECIMAL(18,6) NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (freezer_id, product_id),
    CONSTRAINT ck_freezer_stock CHECK (on_hand_bottles >= 0 AND reserved_bottles >= 0
        AND reserved_bottles <= on_hand_bottles
        AND on_hand_bottles = FLOOR(on_hand_bottles)
        AND reserved_bottles = FLOOR(reserved_bottles)),
    CONSTRAINT fk_freezer_balance_freezer FOREIGN KEY (freezer_id) REFERENCES freezers(id),
    CONSTRAINT fk_freezer_balance_product FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE freezer_stock_movements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    freezer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    on_hand_delta_bottles DECIMAL(18,6) NOT NULL DEFAULT 0,
    reserved_delta_bottles DECIMAL(18,6) NOT NULL DEFAULT 0,
    movement_type VARCHAR(30) NOT NULL,
    source_type VARCHAR(40) NOT NULL,
    source_id BIGINT NOT NULL,
    actor_user_id BIGINT NOT NULL,
    reason VARCHAR(255) NULL,
    occurred_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id), UNIQUE KEY uk_freezer_movement_source (source_type, source_id, movement_type),
    CONSTRAINT fk_freezer_movement_freezer FOREIGN KEY (freezer_id) REFERENCES freezers(id),
    CONSTRAINT fk_freezer_movement_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_freezer_movement_actor FOREIGN KEY (actor_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE drink_stock_reservations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_item_id BIGINT NOT NULL,
    sales_point_id BIGINT NOT NULL,
    freezer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity_bottles DECIMAL(18,6) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    released_at DATETIME(6) NULL,
    consumed_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_drink_reservation_allocation (order_item_id,freezer_id),
    KEY ix_drink_reservation_order_item (order_item_id),
    CONSTRAINT ck_drink_reservation_qty CHECK (quantity_bottles > 0 AND quantity_bottles = FLOOR(quantity_bottles)),
    CONSTRAINT ck_drink_reservation_status CHECK (status IN ('RESERVED','RELEASED','CONSUMED')),
    CONSTRAINT fk_drink_reservation_sales_point FOREIGN KEY (sales_point_id) REFERENCES sales_points(id),
    CONSTRAINT fk_drink_reservation_freezer FOREIGN KEY (freezer_id) REFERENCES freezers(id),
    CONSTRAINT fk_drink_reservation_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_drink_reservation_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO units(code,label,dimension) VALUES
('BOTTLE','Bouteille','PIECE'),('CASE','Casier','PACK'),('PIECE','Piece','PIECE'),
('KG','Kilogramme','MASS'),('L','Litre','VOLUME'),('BAG','Sac','PACK');
INSERT INTO product_categories(code,name) VALUES
('DRINK','Boissons'),('FOOD','Nourritures'),('INGREDIENT','Ingredients');
