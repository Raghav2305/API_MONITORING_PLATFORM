-- Default users seeded for local development
-- admin  / admin123
-- viewer / viewer123
-- Passwords are BCrypt hashed (cost 10). Change these before any real deployment.

INSERT INTO users (username, password_hash, role) VALUES
    ('admin',  '$2a$10$1b290IDMhN83RXLEI5bHG.pFlLBke.pwCPVVVRLnCunZi2i5tEnzq', 'ADMIN'),
    ('viewer', '$2a$10$WnOK/IIkjTgF9h/UtgvWKO4DGtOAqlib1meRBwldcd.1uhFxgyBLG', 'VIEWER');
