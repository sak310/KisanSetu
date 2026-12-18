-- =========================================================
-- KisanSetu Database Schema Migration V12
-- Persistent Farmer-to-Admin Messaging & Real Notifications
-- =========================================================

CREATE TABLE IF NOT EXISTS support_tickets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farmer_id BIGINT NOT NULL,
    subject VARCHAR(160) NOT NULL,
    category VARCHAR(40) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    admin_unread BOOLEAN NOT NULL DEFAULT TRUE,
    farmer_unread BOOLEAN NOT NULL DEFAULT FALSE,
    last_message_preview VARCHAR(260),
    last_reply_by VARCHAR(60),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_message_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tickets_farmer FOREIGN KEY (farmer_id) REFERENCES farmers(id) ON DELETE CASCADE
);

CREATE INDEX idx_tickets_farmer_last ON support_tickets(farmer_id, last_message_at);
CREATE INDEX idx_tickets_status_cat ON support_tickets(status, category);

CREATE TABLE IF NOT EXISTS support_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id BIGINT NOT NULL,
    sender_user_id BIGINT NOT NULL,
    sender_role VARCHAR(20) NOT NULL,
    sender_name VARCHAR(120) NOT NULL,
    body TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_msg_ticket FOREIGN KEY (ticket_id) REFERENCES support_tickets(id) ON DELETE CASCADE
);

CREATE INDEX idx_msg_ticket_created ON support_messages(ticket_id, created_at);

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient_user_id BIGINT NOT NULL,
    recipient_role VARCHAR(20) NOT NULL,
    type VARCHAR(40) NOT NULL,
    title_en VARCHAR(200) NOT NULL,
    title_mr VARCHAR(200),
    title_hi VARCHAR(200),
    message_en VARCHAR(500) NOT NULL,
    message_mr VARCHAR(500),
    message_hi VARCHAR(500),
    link_url VARCHAR(255),
    reference_ticket_id BIGINT,
    event_key VARCHAR(120),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMP DEFAULT NULL,
    CONSTRAINT fk_notif_user FOREIGN KEY (recipient_user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_notif_user_read ON notifications(recipient_user_id, is_read, created_at);
