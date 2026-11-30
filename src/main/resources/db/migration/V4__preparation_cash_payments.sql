CREATE TABLE preparation_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    ticket_item_id BIGINT NOT NULL,
    actor_user_id BIGINT NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    previous_status VARCHAR(20) NULL,
    new_status VARCHAR(20) NOT NULL,
    note VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY(id),KEY ix_preparation_events_item(ticket_item_id,created_at),
    CONSTRAINT fk_preparation_event_item FOREIGN KEY(ticket_item_id) REFERENCES preparation_ticket_items(id),
    CONSTRAINT fk_preparation_event_actor FOREIGN KEY(actor_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE cash_registers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(120) NOT NULL,
    sales_point_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY(id),UNIQUE KEY uk_cash_register_code(code),
    CONSTRAINT fk_cash_register_pdv FOREIGN KEY(sales_point_id) REFERENCES sales_points(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE cash_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    cash_register_id BIGINT NOT NULL,
    cashier_id BIGINT NOT NULL,
    opened_at DATETIME(6) NOT NULL,
    closed_at DATETIME(6) NULL,
    status VARCHAR(10) NOT NULL,
    opening_note VARCHAR(255) NULL,
    open_idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    active_register_id BIGINT GENERATED ALWAYS AS(CASE WHEN status='OPEN' THEN cash_register_id ELSE NULL END) STORED,
    PRIMARY KEY(id),UNIQUE KEY uk_active_cash_register(active_register_id),UNIQUE KEY uk_cash_session_idem(open_idempotency_key),
    CONSTRAINT ck_cash_session_status CHECK(status IN('OPEN','CLOSED')),
    CONSTRAINT fk_cash_session_register FOREIGN KEY(cash_register_id) REFERENCES cash_registers(id),
    CONSTRAINT fk_cash_session_cashier FOREIGN KEY(cashier_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE exchange_rates (
    id BIGINT NOT NULL AUTO_INCREMENT,
    from_currency CHAR(3) NOT NULL,
    to_currency CHAR(3) NOT NULL,
    rate DECIMAL(20,8) NOT NULL,
    valid_from DATETIME(6) NOT NULL,
    valid_to DATETIME(6) NULL,
    created_by BIGINT NOT NULL,
    PRIMARY KEY(id),KEY ix_exchange_rate(from_currency,to_currency,valid_from,valid_to),
    CONSTRAINT ck_exchange_rate CHECK(from_currency<>to_currency AND rate>0),
    CONSTRAINT fk_exchange_rate_user FOREIGN KEY(created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payment_batches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    bill_id BIGINT NOT NULL,
    cash_session_id BIGINT NOT NULL,
    received_by BIGINT NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY(id),UNIQUE KEY uk_payment_batch_idem(idempotency_key),
    CONSTRAINT fk_payment_batch_bill FOREIGN KEY(bill_id) REFERENCES bills(id),
    CONSTRAINT fk_payment_batch_session FOREIGN KEY(cash_session_id) REFERENCES cash_sessions(id),
    CONSTRAINT fk_payment_batch_user FOREIGN KEY(received_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE bill_payments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    payment_batch_id BIGINT NOT NULL,
    bill_id BIGINT NOT NULL,
    cash_session_id BIGINT NOT NULL,
    received_by BIGINT NOT NULL,
    amount DECIMAL(18,2) NOT NULL,
    currency_code CHAR(3) NOT NULL,
    exchange_rate_id BIGINT NULL,
    amount_bill_currency DECIMAL(18,2) NOT NULL,
    method VARCHAR(30) NOT NULL,
    status VARCHAR(15) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY(id),
    CONSTRAINT ck_bill_payment_amount CHECK(amount>0 AND amount_bill_currency>0),
    CONSTRAINT ck_bill_payment_status CHECK(status IN('CONFIRMED','REVERSED')),
    CONSTRAINT fk_payment_batch FOREIGN KEY(payment_batch_id) REFERENCES payment_batches(id),
    CONSTRAINT fk_payment_bill FOREIGN KEY(bill_id) REFERENCES bills(id),
    CONSTRAINT fk_payment_session FOREIGN KEY(cash_session_id) REFERENCES cash_sessions(id),
    CONSTRAINT fk_payment_user FOREIGN KEY(received_by) REFERENCES users(id),
    CONSTRAINT fk_payment_rate FOREIGN KEY(exchange_rate_id) REFERENCES exchange_rates(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE cash_movements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    cash_session_id BIGINT NOT NULL,
    type VARCHAR(5) NOT NULL,
    reason VARCHAR(40) NOT NULL,
    amount DECIMAL(18,2) NOT NULL,
    currency_code CHAR(3) NOT NULL,
    performed_by BIGINT NOT NULL,
    related_person_id BIGINT NULL,
    source_type VARCHAR(40) NOT NULL,
    source_id BIGINT NOT NULL,
    note VARCHAR(500) NULL,
    idempotency_key VARCHAR(100) NULL,
    request_hash CHAR(64) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY(id),UNIQUE KEY uk_cash_movement_source(source_type,source_id),UNIQUE KEY uk_cash_movement_idem(idempotency_key),
    CONSTRAINT ck_cash_movement_type CHECK(type IN('IN','OUT')),
    CONSTRAINT ck_cash_movement_amount CHECK(amount>0),
    CONSTRAINT fk_cash_movement_session FOREIGN KEY(cash_session_id) REFERENCES cash_sessions(id),
    CONSTRAINT fk_cash_movement_user FOREIGN KEY(performed_by) REFERENCES users(id),
    CONSTRAINT fk_cash_movement_person FOREIGN KEY(related_person_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE cash_balances (
    cash_register_id BIGINT NOT NULL,
    currency_code CHAR(3) NOT NULL,
    balance DECIMAL(18,2) NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY(cash_register_id,currency_code),
    CONSTRAINT ck_cash_balance CHECK(balance>=0),
    CONSTRAINT fk_cash_balance_register FOREIGN KEY(cash_register_id) REFERENCES cash_registers(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE cash_closures (
    id BIGINT NOT NULL AUTO_INCREMENT,
    cash_session_id BIGINT NOT NULL,
    currency_code CHAR(3) NOT NULL,
    expected_amount DECIMAL(18,2) NOT NULL,
    counted_amount DECIMAL(18,2) NOT NULL,
    variance DECIMAL(18,2) NOT NULL,
    closed_by BIGINT NOT NULL,
    closed_at DATETIME(6) NOT NULL,
    PRIMARY KEY(id),UNIQUE KEY uk_cash_closure_currency(cash_session_id,currency_code),
    CONSTRAINT fk_cash_closure_session FOREIGN KEY(cash_session_id) REFERENCES cash_sessions(id),
    CONSTRAINT fk_cash_closure_user FOREIGN KEY(closed_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
