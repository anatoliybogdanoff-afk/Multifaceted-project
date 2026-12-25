-- Run manually in the local personal_space database; not a Flyway migration.
-- These accounts are for public-page testing and cannot log in.
BEGIN;

INSERT INTO users (username, email, password_hash) VALUES
    ('demo', 'demo@example.invalid', '!disabled-demo-account'),
    ('draft-demo', 'draft-demo@example.invalid', '!disabled-demo-account');

INSERT INTO profiles (user_id)
SELECT id FROM users WHERE username IN ('demo', 'draft-demo');

INSERT INTO profile_versions (profile_id, version_type, display_name, description)
SELECT p.id, 'DRAFT', 'Черновик', 'Эта версия доступна только владельцу.'
FROM profiles p JOIN users u ON u.id = p.user_id
WHERE u.username IN ('demo', 'draft-demo');

INSERT INTO profile_versions
    (profile_id, version_type, display_name, description, theme, accent_color)
SELECT p.id, 'PUBLISHED', 'Анастасия',
       'Привет! Это тестовое персональное пространство.', 'MINIMAL', '#6366F1'
FROM profiles p JOIN users u ON u.id = p.user_id
WHERE u.username = 'demo';

INSERT INTO tabs (version_id, title, position, hidden)
SELECT v.id, t.title, t.position, t.hidden
FROM profile_versions v
JOIN profiles p ON p.id = v.profile_id
JOIN users u ON u.id = p.user_id
CROSS JOIN (VALUES ('Обо мне', 0, FALSE), ('Проекты', 1, FALSE),
                  ('Скрытый раздел', 2, TRUE)) AS t(title, position, hidden)
WHERE u.username = 'demo' AND v.version_type = 'PUBLISHED';

INSERT INTO content_blocks (tab_id, block_type, position, title, body, link_url)
SELECT t.id, 'TEXT', 0, 'Обо мне',
       'Изучаю Java, базы данных и веб-разработку.', NULL
FROM tabs t JOIN profile_versions v ON v.id = t.version_id
JOIN profiles p ON p.id = v.profile_id JOIN users u ON u.id = p.user_id
WHERE u.username = 'demo' AND v.version_type = 'PUBLISHED' AND t.position = 0;

INSERT INTO content_blocks (tab_id, block_type, position, title, body, link_url)
SELECT t.id, 'CARD', 0, 'Personal Space',
       'Учебный проект: Java, Spring Boot и PostgreSQL.', 'https://spring.io/'
FROM tabs t JOIN profile_versions v ON v.id = t.version_id
JOIN profiles p ON p.id = v.profile_id JOIN users u ON u.id = p.user_id
WHERE u.username = 'demo' AND v.version_type = 'PUBLISHED' AND t.position = 1;

COMMIT;
