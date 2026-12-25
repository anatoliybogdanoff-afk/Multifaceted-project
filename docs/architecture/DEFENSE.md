# Personal Space — шпаргалка для защиты

## Суть проекта

Personal Space — веб-приложение для создания и публикации персональных
страниц-портфолио. Каждый аккаунт имеет один профиль. Черновик доступен
владельцу, опубликованный снимок — посетителям по уникальному логину.

## Архитектура

```mermaid
flowchart LR
    B[Браузер] --> SEC[Spring Security]
    SEC --> C[Controller]
    C --> S[Service]
    S --> R[Repository]
    R --> J[JPA / Hibernate]
    J --> DB[(PostgreSQL)]
    C --> V[Thymeleaf]
    V --> B
```

- Controller: HTTP-запрос, параметры, модель и имя HTML-шаблона.
- Service: правила проекта — собственный черновик, проверка блокировки,
  копирование при публикации, регистрация, восстановление пароля.
- Repository: интерфейс Spring Data JPA, генерирует операции над сущностями.
- Domain: Java-классы, описывающие сущности и отображение на таблицы.
- DTO: данные, подготовленные для отображения, без выдачи пароля или
  внутреннего содержимого чужого черновика.
- Thymeleaf: сервер создаёт HTML из шаблона и данных Model.

## Сущности и связи (ER-диаграмма)

```mermaid
erDiagram
    USERS ||--|| PROFILES : owns
    PROFILES ||--|{ PROFILE_VERSIONS : has
    PROFILE_VERSIONS ||--o{ TABS : contains
    TABS ||--o{ CONTENT_BLOCKS : contains
    USERS ||--o{ PASSWORD_RESET_TOKENS : requests
    USERS {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar password_hash
        timestamptz created_at
    }
    PROFILES {
        bigint id PK
        bigint user_id FK, UK
        varchar edit_session_id
        timestamptz edit_locked_until
    }
    PROFILE_VERSIONS {
        bigint id PK
        bigint profile_id FK
        varchar version_type
        varchar display_name
        text description
        text avatar_data
        text cover_data
        varchar theme
        varchar accent_color
    }
    TABS {
        bigint id PK
        bigint version_id FK
        varchar title
        int position
        boolean hidden
    }
    CONTENT_BLOCKS {
        bigint id PK
        bigint tab_id FK
        varchar block_type
        int position
        varchar title
        text body
        text image_data
        text link_url
    }
    PASSWORD_RESET_TOKENS {
        bigint id PK
        bigint user_id FK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz used_at
    }
```

PK — уникальный идентификатор строки; FK — ссылка на строку другой таблицы;
UK — ограничение уникальности. UNIQUE(profiles.user_id) не позволяет
создать второй профиль для аккаунта. UNIQUE(profile_id,version_type)
разрешает не больше одного DRAFT и не больше одного PUBLISHED; наличие черновика
гарантирует сервис регистрации. В ER-диаграмме связь Profile — ProfileVersion
обозначена как один ко многим, но бизнес-правило ограничивает мощность до двух.
ON DELETE CASCADE удаляет зависимые записи при удалении родительской.

## Объяснить по коду

**Регистрация:** AuthController → RegistrationService → UserRepository,
ProfileRepository, ProfileVersionRepository. Одна транзакция создаёт
аккаунт, профиль и пустой черновик. BCrypt не шифрует пароль обратимо,
а создаёт хеш с солью. UNIQUE защищает и от гонки при регистрации.

**Вход:** SecurityConfig настраивает форму входа и UserDetailsService.
Spring Security загружает пользователя, сравнивает пароль с BCrypt-хешем
и сохраняет аутентификацию в HTTP-сеансе. Браузер отправляет cookie JSESSIONID.

**Редактор:** EditorController получает Principal. Это текущий
аутентифицированный пользователь, а не введённый в форму id. EditorService
проверяет принадлежность вкладки/блока его черновику.

**Данные:** Spring Data JPA реализует интерфейсы Repository. Hibernate
превращает действия с сущностями в SQL. @Entity и @Table связывают класс с
таблицей. @ManyToOne, @OneToOne и @JoinColumn отображают внешние ключи.
При изменении управляемой сущности внутри @Transactional Hibernate обнаружит
изменения и запишет UPDATE при flush/commit (dirty checking).

**Публикация:** черновик и опубликованная версия — две независимые
записи с отдельными вкладками и блоками. EditorService.publish копирует
содержимое черновика в PUBLISHED. Читатель не видит промежуточный набор
данных при повторной публикации. Unpublish удаляет PUBLISHED, оставляя DRAFT.
PublicProfileService выбирает только опубликованную версию и видимые вкладки.

**Один редактор:** PESSIMISTIC_WRITE блокирует строку profiles на время
транзакции. Это короткая блокировка БД. Отдельно в этой строке сохранён
идентификатор HTTP-сеанса и время окончания разрешения на редактирование
(lease). Heartbeat раз в 25 секунд продлевает его до 90 секунд.
Первое устройство, получившее lease, редактирует; второе может войти,
но писать не может, пока lease активен и принадлежит другому сеансу.

**Изображения:** контроллер получает MultipartFile. ImageService
проверяет формат и размер, перекодирует PNG/JPEG и хранит Data URI в БД.
Это простое решение для маленького проекта, но объектное хранилище
предпочтительнее при масштабировании. SVG и пользовательский HTML запрещены.

**Безопасность:** Spring Security разделяет публичные и закрытые маршруты.
CSRF-токены защищают POST-запросы от подделки с другого сайта. Thymeleaf
th:text экранирует пользовательский текст. Ссылки проверяются на HTTP/HTTPS.
Владение ресурсом проверяется на сервере, не скрытием кнопки в HTML.

**Flyway:** миграция — версионированный SQL-скрипт изменения структуры БД.
Flyway записывает выполненные версии и контрольные суммы в
flyway_schema_history. Применённую V1 не редактируем; для изменений
создаём V2, V3 и т.д. Hibernate ddl-auto=validate только проверяет схему.

**Конфигурация:** application.properties задаёт datasource, порт сервера,
Flyway, ограничения загрузки и SMTP. Конструкция ${DB_URL:...} означает
«взять переменную окружения, иначе использовать значение по умолчанию».
Секрет DB_PASSWORD не имеет значения по умолчанию; его задаёт оператор.

**Восстановление пароля:** случайный одноразовый токен отправляется через
email, в базе только хеш, срок действия и отметка использования.
Пароль меняется только по действующему токену. SMTP нужен для доставки.

## Что показать преподавателю

- Регистрация + попытка занять существующий логин.
- Ошибка входа, вход, пустой профиль.
- Имя/описание, тема, цвет, аватар и обложка.
- Две вкладки: текст, изображение, ссылка, карточка; порядок и скрытие.
- Предпросмотр, публикация, публичная ссылка в инкогнито.
- Изменить черновик: публичная версия прежняя до повторной публикации.
- Снять с публикации, проверить недоступность; черновик остаётся.
- Два браузера с одним аккаунтом: один активный редактор.
- Перезапуск приложения: данные остались.
- Восстановление пароля через тестовый SMTP Mailpit.
- В DBeaver: таблицы users, profiles, profile_versions, tabs, content_blocks,
  password_reset_tokens, flyway_schema_history.
- Внешняя ссылка и контейнеры — только если облако реально настроено.

## Компромиссы учебного MVP

Нет административной панели и пользовательского HTML — как в ТЗ.
Оформление ограничено фиксированными темами; акцентный цвет меняется.
Данные сохраняются отдельными формами, не через автосохранение.
Тяжёлые изображения хранятся в PostgreSQL, а не отдельно.
Docker Compose — способ воспроизводимого развертывания, а не доказательство
того, что приложение уже опубликовано в интернете.
