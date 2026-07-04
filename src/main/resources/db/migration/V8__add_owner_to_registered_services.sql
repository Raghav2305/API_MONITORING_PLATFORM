ALTER TABLE registered_services
    ADD COLUMN owner_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
