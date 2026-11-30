CREATE TABLE menu_categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(10) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY(id), UNIQUE KEY uk_menu_category_code(code),
    CONSTRAINT ck_menu_category_type CHECK(type IN ('FOOD','DRINK'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE menu_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    menu_category_id BIGINT NOT NULL,
    name VARCHAR(180) NOT NULL,
    description TEXT NULL,
    image_path VARCHAR(500) NULL,
    availability_override VARCHAR(20) NOT NULL DEFAULT 'AUTO',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY(id), UNIQUE KEY uk_menu_item_code(code),
    CONSTRAINT fk_menu_item_category FOREIGN KEY(menu_category_id) REFERENCES menu_categories(id),
    CONSTRAINT ck_menu_availability CHECK(availability_override IN ('AUTO','UNAVAILABLE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE menu_item_prices (
    id BIGINT NOT NULL AUTO_INCREMENT,
    menu_item_id BIGINT NOT NULL,
    sales_point_id BIGINT NULL,
    currency_code CHAR(3) NOT NULL,
    amount DECIMAL(18,2) NOT NULL,
    valid_from DATETIME(6) NOT NULL,
    valid_to DATETIME(6) NULL,
    created_by BIGINT NOT NULL,
    PRIMARY KEY(id),
    KEY ix_menu_price_lookup(menu_item_id,sales_point_id,currency_code,valid_from,valid_to),
    CONSTRAINT ck_menu_price_positive CHECK(amount>=0),
    CONSTRAINT fk_menu_price_item FOREIGN KEY(menu_item_id) REFERENCES menu_items(id),
    CONSTRAINT fk_menu_price_pdv FOREIGN KEY(sales_point_id) REFERENCES sales_points(id),
    CONSTRAINT fk_menu_price_user FOREIGN KEY(created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE menu_item_options (
    id BIGINT NOT NULL AUTO_INCREMENT,
    menu_item_id BIGINT NOT NULL,
    code VARCHAR(50) NOT NULL,
    label VARCHAR(100) NOT NULL,
    price_delta DECIMAL(18,2) NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY(id), UNIQUE KEY uk_menu_option(menu_item_id,code),
    CONSTRAINT fk_menu_option_item FOREIGN KEY(menu_item_id) REFERENCES menu_items(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE menu_item_stock_links (
    id BIGINT NOT NULL AUTO_INCREMENT,
    menu_item_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    bottles_per_item DECIMAL(18,6) NOT NULL,
    PRIMARY KEY(id), UNIQUE KEY uk_menu_stock_item(menu_item_id),
    CONSTRAINT ck_menu_bottles CHECK(bottles_per_item>0 AND bottles_per_item=FLOOR(bottles_per_item)),
    CONSTRAINT fk_menu_stock_item FOREIGN KEY(menu_item_id) REFERENCES menu_items(id),
    CONSTRAINT fk_menu_stock_product FOREIGN KEY(product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE restaurant_tables (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sales_point_id BIGINT NOT NULL,
    number VARCHAR(30) NOT NULL,
    capacity INT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY(id), UNIQUE KEY uk_restaurant_table(sales_point_id,number),
    CONSTRAINT ck_table_capacity CHECK(capacity IS NULL OR capacity>0),
    CONSTRAINT fk_table_pdv FOREIGN KEY(sales_point_id) REFERENCES sales_points(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE table_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    table_id BIGINT NOT NULL,
    opened_by BIGINT NOT NULL,
    current_server_id BIGINT NOT NULL,
    guest_count INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    opened_at DATETIME(6) NOT NULL,
    closed_at DATETIME(6) NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    active_table_id BIGINT GENERATED ALWAYS AS(CASE WHEN status<>'CLOSED' THEN table_id ELSE NULL END) STORED,
    PRIMARY KEY(id), UNIQUE KEY uk_active_table(active_table_id), UNIQUE KEY uk_session_idem(idempotency_key),
    CONSTRAINT ck_session_guests CHECK(guest_count>0),
    CONSTRAINT ck_session_status CHECK(status IN ('OPEN','BILL_REQUESTED','CLOSED')),
    CONSTRAINT fk_session_table FOREIGN KEY(table_id) REFERENCES restaurant_tables(id),
    CONSTRAINT fk_session_opener FOREIGN KEY(opened_by) REFERENCES users(id),
    CONSTRAINT fk_session_server FOREIGN KEY(current_server_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE table_session_guests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    table_session_id BIGINT NOT NULL,
    guest_label VARCHAR(50) NOT NULL,
    PRIMARY KEY(id), UNIQUE KEY uk_session_guest(table_session_id,guest_label),
    CONSTRAINT fk_guest_session FOREIGN KEY(table_session_id) REFERENCES table_sessions(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE bills (
    id BIGINT NOT NULL AUTO_INCREMENT,
    bill_number VARCHAR(50) NOT NULL,
    table_session_id BIGINT NOT NULL,
    responsible_server_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    currency_code CHAR(3) NOT NULL,
    total_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
    paid_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    closed_at DATETIME(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY(id), UNIQUE KEY uk_bill_number(bill_number), UNIQUE KEY uk_bill_session(table_session_id),
    CONSTRAINT ck_bill_status CHECK(status IN ('OPEN','REQUESTED','PARTIALLY_PAID','PAID','CANCELLED')),
    CONSTRAINT ck_bill_amounts CHECK(total_amount>=0 AND paid_amount>=0 AND paid_amount<=total_amount),
    CONSTRAINT fk_bill_session FOREIGN KEY(table_session_id) REFERENCES table_sessions(id),
    CONSTRAINT fk_bill_server FOREIGN KEY(responsible_server_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_number VARCHAR(50) NOT NULL,
    table_session_id BIGINT NOT NULL,
    created_by_server_id BIGINT NOT NULL,
    current_server_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    note VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    submitted_at DATETIME(6) NULL,
    cancelled_at DATETIME(6) NULL,
    cancel_reason VARCHAR(255) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    create_idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    PRIMARY KEY(id), UNIQUE KEY uk_order_number(order_number), UNIQUE KEY uk_order_create_idem(create_idempotency_key),
    CONSTRAINT ck_order_status CHECK(status IN ('DRAFT','SUBMITTED','CANCELLED')),
    CONSTRAINT fk_order_session FOREIGN KEY(table_session_id) REFERENCES table_sessions(id),
    CONSTRAINT fk_order_creator FOREIGN KEY(created_by_server_id) REFERENCES users(id),
    CONSTRAINT fk_order_current_server FOREIGN KEY(current_server_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    menu_item_id BIGINT NOT NULL,
    guest_id BIGINT NULL,
    quantity DECIMAL(12,3) NOT NULL,
    unit_price_snapshot DECIMAL(18,2) NULL,
    option_delta_snapshot DECIMAL(18,2) NULL,
    line_total DECIMAL(18,2) NULL,
    currency_code CHAR(3) NULL,
    instructions TEXT NULL,
    status VARCHAR(20) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY(id),
    CONSTRAINT ck_order_item_qty CHECK(quantity>0),
    CONSTRAINT ck_order_item_status CHECK(status IN ('DRAFT','WAITING','PREPARING','READY','SERVED','CANCELLED','ISSUE')),
    CONSTRAINT fk_order_item_order FOREIGN KEY(order_id) REFERENCES orders(id),
    CONSTRAINT fk_order_item_menu FOREIGN KEY(menu_item_id) REFERENCES menu_items(id),
    CONSTRAINT fk_order_item_guest FOREIGN KEY(guest_id) REFERENCES table_session_guests(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE order_item_options (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_item_id BIGINT NOT NULL,
    menu_item_option_id BIGINT NULL,
    label_snapshot VARCHAR(100) NOT NULL,
    price_delta_snapshot DECIMAL(18,2) NOT NULL,
    PRIMARY KEY(id), UNIQUE KEY uk_order_item_option(order_item_id,menu_item_option_id),
    CONSTRAINT fk_order_option_item FOREIGN KEY(order_item_id) REFERENCES order_items(id),
    CONSTRAINT fk_order_option_menu FOREIGN KEY(menu_item_option_id) REFERENCES menu_item_options(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE order_server_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    previous_server_id BIGINT NOT NULL,
    new_server_id BIGINT NOT NULL,
    changed_by BIGINT NOT NULL,
    changed_at DATETIME(6) NOT NULL,
    reason VARCHAR(255) NOT NULL,
    PRIMARY KEY(id),
    CONSTRAINT fk_history_order FOREIGN KEY(order_id) REFERENCES orders(id),
    CONSTRAINT fk_history_previous FOREIGN KEY(previous_server_id) REFERENCES users(id),
    CONSTRAINT fk_history_new FOREIGN KEY(new_server_id) REFERENCES users(id),
    CONSTRAINT fk_history_actor FOREIGN KEY(changed_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE preparation_stations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(10) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY(id), UNIQUE KEY uk_station_code(code),
    CONSTRAINT ck_station_type CHECK(type IN ('KITCHEN','BAR'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE preparation_tickets (
    id BIGINT NOT NULL AUTO_INCREMENT,
    ticket_number VARCHAR(50) NOT NULL,
    order_id BIGINT NOT NULL,
    station_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    ready_at DATETIME(6) NULL,
    PRIMARY KEY(id), UNIQUE KEY uk_ticket_number(ticket_number), UNIQUE KEY uk_order_station(order_id,station_id),
    CONSTRAINT fk_ticket_order FOREIGN KEY(order_id) REFERENCES orders(id),
    CONSTRAINT fk_ticket_station FOREIGN KEY(station_id) REFERENCES preparation_stations(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE preparation_ticket_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT NOT NULL,
    order_item_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    started_at DATETIME(6) NULL,
    ready_at DATETIME(6) NULL,
    served_at DATETIME(6) NULL,
    PRIMARY KEY(id), UNIQUE KEY uk_ticket_order_item(ticket_id,order_item_id),
    CONSTRAINT fk_ticket_item_ticket FOREIGN KEY(ticket_id) REFERENCES preparation_tickets(id),
    CONSTRAINT fk_ticket_item_order FOREIGN KEY(order_item_id) REFERENCES order_items(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sync_outbox (
    event_id CHAR(36) NOT NULL,
    aggregate_type VARCHAR(60) NOT NULL,
    aggregate_id VARCHAR(80) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    payload JSON NOT NULL,
    schema_version INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    acked_at DATETIME(6) NULL,
    last_error TEXT NULL,
    PRIMARY KEY(event_id), KEY ix_outbox_pending(status,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE drink_stock_reservations
    ADD CONSTRAINT fk_drink_reservation_order_item FOREIGN KEY(order_item_id) REFERENCES order_items(id);

INSERT INTO preparation_stations(code,name,type) VALUES
('KITCHEN_MAIN','Cuisine','KITCHEN'),('BAR_MAIN','Bar','BAR');
