# Архитектура проекта

Приложение разрабатывается на Spring Boot со слоевой архитекруторой 

## Слои
- Controller - для принятия http запросов и возвращения html страницы
- Service - содержит бизнес-логику приложения
- Repository - обеспечивает работу с PostgreSQL
- Domain - содержит сущности предметной области
- DTO - содержит объекты для передачи данных
- View - html шаблоны Thymeleaf

## Основные используемые технологии
- Java
- Spring Boot
- Spring Data JPA
- Thymeleaf
- PostgreSQL
- Flyway
- Maven