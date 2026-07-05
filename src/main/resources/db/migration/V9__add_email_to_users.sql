ALTER TABLE users ADD COLUMN email VARCHAR(255);

UPDATE users SET email = 'raghavkavimandan23@gmail.com' WHERE username = 'admin';
UPDATE users SET email = 'viewer@api-monitor.dev' WHERE username = 'viewer';
