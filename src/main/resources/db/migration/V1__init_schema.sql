-- SupportDesk initial schema (MySQL 8+)

CREATE TABLE users (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  first_name  VARCHAR(255),
  last_name   VARCHAR(255),
  user_name   VARCHAR(255),
  email       VARCHAR(255) NOT NULL,
  password    VARCHAR(255),
  role        VARCHAR(20),
  active      BIT(1),
  created_at  DATETIME(6),
  updated_at  DATETIME(6),
  CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE categories (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  name        VARCHAR(100) NOT NULL,
  description TEXT,
  active      BIT(1) NOT NULL,
  CONSTRAINT uk_categories_name UNIQUE (name)
) ENGINE=InnoDB;

CREATE TABLE tickets (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  ticket_number  VARCHAR(30),
  title          VARCHAR(200) NOT NULL,
  description    TEXT NOT NULL,
  priority       VARCHAR(20) NOT NULL,
  status         VARCHAR(30) NOT NULL,
  created_by     BIGINT NOT NULL,
  assigned_to    BIGINT NULL,
  category_id    BIGINT NOT NULL,
  created_at     DATETIME(6),
  updated_at     DATETIME(6),
  resolved_at    DATETIME(6),
  closed_at      DATETIME(6),
  rating         INT NULL,
  rating_comment VARCHAR(500) NULL,
  version        BIGINT,
  CONSTRAINT uk_tickets_number UNIQUE (ticket_number),
  CONSTRAINT fk_tickets_created_by  FOREIGN KEY (created_by)  REFERENCES users(id),
  CONSTRAINT fk_tickets_assigned_to FOREIGN KEY (assigned_to) REFERENCES users(id),
  CONSTRAINT fk_tickets_category    FOREIGN KEY (category_id) REFERENCES categories(id)
) ENGINE=InnoDB;

CREATE TABLE comments (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  ticket_id     BIGINT NOT NULL,
  user_id       BIGINT NOT NULL,
  message       TEXT NOT NULL,
  internal_note BIT(1),
  created_at    DATETIME(6),
  CONSTRAINT fk_comments_ticket FOREIGN KEY (ticket_id) REFERENCES tickets(id),
  CONSTRAINT fk_comments_user   FOREIGN KEY (user_id)   REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE attachments (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  ticket_id         BIGINT NOT NULL,
  uploaded_by       BIGINT NOT NULL,
  original_filename VARCHAR(255) NOT NULL,
  storage_path      VARCHAR(500) NOT NULL,
  content_type      VARCHAR(100),
  file_size         BIGINT,
  created_at        DATETIME(6),
  CONSTRAINT fk_attachments_ticket FOREIGN KEY (ticket_id)   REFERENCES tickets(id),
  CONSTRAINT fk_attachments_user   FOREIGN KEY (uploaded_by) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE notifications (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT NOT NULL,
  ticket_id   BIGINT NOT NULL,
  type        VARCHAR(30) NOT NULL,
  message     VARCHAR(500) NOT NULL,
  is_read     BIT(1) NOT NULL,
  created_at  DATETIME(6),
  CONSTRAINT fk_notifications_user   FOREIGN KEY (user_id)   REFERENCES users(id),
  CONSTRAINT fk_notifications_ticket FOREIGN KEY (ticket_id) REFERENCES tickets(id)
) ENGINE=InnoDB;

CREATE TABLE ticket_history (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  ticket_id  BIGINT NOT NULL,
  changed_by BIGINT NOT NULL,
  field_name VARCHAR(50) NOT NULL,
  old_value  VARCHAR(255),
  new_value  VARCHAR(255),
  changed_at DATETIME(6),
  CONSTRAINT fk_history_ticket FOREIGN KEY (ticket_id)  REFERENCES tickets(id),
  CONSTRAINT fk_history_user   FOREIGN KEY (changed_by) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE agent_assignments (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  ticket_id     BIGINT NOT NULL,
  agent_id      BIGINT NOT NULL,
  assigned_by   BIGINT NOT NULL,
  assigned_at   DATETIME(6),
  unassigned_at DATETIME(6),
  CONSTRAINT fk_assign_ticket FOREIGN KEY (ticket_id)   REFERENCES tickets(id),
  CONSTRAINT fk_assign_agent  FOREIGN KEY (agent_id)    REFERENCES users(id),
  CONSTRAINT fk_assign_by     FOREIGN KEY (assigned_by) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE INDEX idx_ticket_status      ON tickets(status);
CREATE INDEX idx_ticket_priority    ON tickets(priority);
CREATE INDEX idx_ticket_assigned_to ON tickets(assigned_to);
CREATE INDEX idx_ticket_created_by  ON tickets(created_by);
CREATE INDEX idx_ticket_created_at  ON tickets(created_at);
CREATE INDEX idx_comments_ticket    ON comments(ticket_id);
CREATE INDEX idx_history_ticket     ON ticket_history(ticket_id);
CREATE INDEX idx_assign_ticket      ON agent_assignments(ticket_id);
CREATE INDEX idx_notif_user_read    ON notifications(user_id, is_read);
