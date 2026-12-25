-- Update ONLY the built-in disabled demo account; safe to run again.
-- Run in personal_space (DBeaver: execute SQL script, Alt+X by default).
BEGIN;

UPDATE public.profile_versions AS v
SET display_name = 'Анастасия',
    description = 'Люблю утят. это демо профиль Personal Space.',
    avatar_data = '/images/demo-duck-avatar.png',
    cover_data = '/images/demo-duck-cover.png',
    theme = 'MINIMAL',
    accent_color = '#6967B4'
FROM public.profiles AS p
JOIN public.users AS u ON u.id = p.user_id
WHERE v.profile_id = p.id
  AND v.version_type = 'PUBLISHED'
  AND u.username = 'demo'
  AND u.email = 'demo@example.invalid'
  AND u.password_hash = '!disabled-demo-account';

-- Keep the existing hidden tab at position 2; add two more visible sections.
WITH new_tabs (position, title) AS (
    VALUES (3, 'Галерея'), (4, 'Ссылки')
)
INSERT INTO public.tabs (version_id, title, position, hidden)
SELECT v.id, n.title, n.position, FALSE
FROM public.profile_versions v
JOIN public.profiles p ON p.id = v.profile_id
JOIN public.users u ON u.id = p.user_id
CROSS JOIN new_tabs n
WHERE v.version_type = 'PUBLISHED'
  AND u.username = 'demo'
  AND u.email = 'demo@example.invalid'
  AND u.password_hash = '!disabled-demo-account'
  AND NOT EXISTS (SELECT 1 FROM public.tabs t WHERE t.version_id = v.id AND t.position = n.position);

UPDATE public.content_blocks AS b
SET title = 'Обо мне',
    body = 'Люблю утят'
FROM public.tabs AS t
JOIN public.profile_versions AS v ON v.id = t.version_id
JOIN public.profiles AS p ON p.id = v.profile_id
JOIN public.users AS u ON u.id = p.user_id
WHERE b.tab_id = t.id
  AND t.position = 0 AND b.position = 0
  AND b.block_type = 'TEXT'
  AND v.version_type = 'PUBLISHED'
  AND u.username = 'demo'
  AND u.email = 'demo@example.invalid'
  AND u.password_hash = '!disabled-demo-account';

-- Enrich the original project card with a picture and project description.
UPDATE public.content_blocks AS b
SET title = 'Фотоальбом: утки и утята',
    body = 'Подборка фотографий',
    image_data = '/images/demo-project.png',
    link_url = 'https://commons.wikimedia.org/wiki/File:Mama_duck_with_ducklings_Public_Domain.jpg'
FROM public.tabs t
JOIN public.profile_versions v ON v.id = t.version_id
JOIN public.profiles p ON p.id = v.profile_id
JOIN public.users u ON u.id = p.user_id
WHERE b.tab_id = t.id
  AND t.position = 1 AND b.position = 0 AND b.block_type = 'CARD'
  AND v.version_type = 'PUBLISHED'
  AND u.username = 'demo'
  AND u.email = 'demo@example.invalid'
  AND u.password_hash = '!disabled-demo-account';

-- Every supported content type is represented. Each position is added only once.
WITH new_blocks (tab_position, position, block_type, title, body, image_data, link_url) AS (
    VALUES
      (0, 1, 'TEXT', 'Что мне интересно', 'Веб-разработка, дизайн, технологии', NULL, NULL),
      (1, 1, 'TEXT', 'Как устроен проект', 'Данные хранятся в PostgreSQL, Java обрабатывает запросы, а Thymeleaf формирует страницы. Публикация отделена от черновика.', NULL, NULL),
      (3, 0, 'TEXT', 'Фотографии утят', 'Снимки из Wikimedia Commons.', NULL, NULL),
      (3, 1, 'IMAGE', 'Кряква с утятами', 'Courtney Celley / USFWS, 2018. Wikimedia Commons, общественное достояние.', '/images/demo-duck-cover.png', NULL),
      (3, 2, 'IMAGE', 'Утята в природном парке', 'Pseudopanax, 2011. Paradise Valley Springs, Новая Зеландия. Wikimedia Commons, общественное достояние.', '/images/demo-duck-night.png', NULL),
      (4, 0, 'TEXT', 'Моя подборка ресурсов', 'Ссылки на то, что помогает мне учиться и создавать новые проекты.', NULL, NULL),
      (4, 1, 'LINK', 'Spring Boot', 'Документация и инструменты для Java-разработки.', NULL, 'https://spring.io/projects/spring-boot'),
      (4, 2, 'LINK', 'PostgreSQL', 'Реляционная база данных, которую использует Personal Space.', NULL, 'https://www.postgresql.org/'),
      (4, 3, 'LINK', 'MDN Web Docs', 'Справочник по HTML, CSS и JavaScript.', NULL, 'https://developer.mozilla.org/')
)
INSERT INTO public.content_blocks (tab_id, block_type, position, title, body, image_data, link_url)
SELECT t.id, n.block_type, n.position, n.title, n.body, n.image_data, n.link_url
FROM public.tabs t
JOIN public.profile_versions v ON v.id = t.version_id
JOIN public.profiles p ON p.id = v.profile_id
JOIN public.users u ON u.id = p.user_id
JOIN new_blocks n ON n.tab_position = t.position
WHERE v.version_type = 'PUBLISHED'
  AND u.username = 'demo'
  AND u.email = 'demo@example.invalid'
  AND u.password_hash = '!disabled-demo-account'
  AND NOT EXISTS (SELECT 1 FROM public.content_blocks b WHERE b.tab_id = t.id AND b.position = n.position);

-- Refresh captions for installations that already ran the previous visual update.
UPDATE public.content_blocks AS b
SET title = CASE b.position WHEN 0 THEN 'Фотографии утят' WHEN 1 THEN 'Кряква с утятами' WHEN 2 THEN 'Утята в природном парке' END,
    body = CASE b.position WHEN 0 THEN 'Снимки из Wikimedia Commons.' WHEN 1 THEN 'Courtney Celley / USFWS, 2018. Wikimedia Commons, общественное достояние.' WHEN 2 THEN 'Pseudopanax, 2011. Paradise Valley Springs, Новая Зеландия. Wikimedia Commons, общественное достояние.' END
FROM public.tabs t
JOIN public.profile_versions v ON v.id = t.version_id
JOIN public.profiles p ON p.id = v.profile_id
JOIN public.users u ON u.id = p.user_id
WHERE b.tab_id = t.id
  AND t.position = 3 AND b.position IN (0, 1, 2)
  AND v.version_type = 'PUBLISHED'
  AND u.username = 'demo'
  AND u.email = 'demo@example.invalid'
  AND u.password_hash = '!disabled-demo-account';

COMMIT;

-- Verification (does not reveal password hashes).
SELECT u.username, v.display_name, v.avatar_data, v.cover_data
FROM public.profile_versions v
JOIN public.profiles p ON p.id = v.profile_id
JOIN public.users u ON u.id = p.user_id
WHERE u.username = 'demo' AND v.version_type = 'PUBLISHED';

SELECT t.position, t.title, t.hidden, count(b.id) AS block_count
FROM public.tabs t
JOIN public.profile_versions v ON v.id = t.version_id
JOIN public.profiles p ON p.id = v.profile_id
JOIN public.users u ON u.id = p.user_id
LEFT JOIN public.content_blocks b ON b.tab_id = t.id
WHERE u.username = 'demo' AND v.version_type = 'PUBLISHED'
GROUP BY t.id, t.position, t.title, t.hidden
ORDER BY t.position;
