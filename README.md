# Agent Guardrails

**Слой guardrails для LLM-агентов** — контролируемый периметр безопасности, который валидирует входы, выходы и действия ИИ-агента и не даёт ему выйти за разрешённые рамки.

## Архитектура

```
┌─────────────────────────────────────────────────┐
│                 Слой REST API                    │
│  /api/v1/validate/input, /output, /tool          │
│  /api/v1/evaluate/policy, /approvals/*           │
│  /api/v1/audit/logs, /health                     │
└──────────────────┬──────────────────────────────┘
                   │
┌──────────────────▼──────────────────────────────┐
│         Guardrail Engine (Оркестратор)           │
│                                                  │
│  1. Проверка лимита запросов (Redis)             │
│  2. Входные фильтры (инъекции, джейлбрейк)       │
│  3. Выходные фильтры (PII, токсичность)          │
│  4. Валидация вызова инструментов (OPA)          │
│  5. Движок политик (RBAC/ABAC)                   │
│  6. Подтверждение человеком (Slack/email)        │
│  7. Аудит-логирование (PostgreSQL)               │
└──────────────────┬──────────────────────────────┘
                   │
    ┌──────────────┼──────────────┐
    ▼              ▼              ▼
┌────────┐  ┌──────────┐  ┌──────────┐
│ВХОДНЫЕ │  │ ВЫХОДНЫЕ │  │ ВЫЗОВ    │
│ ФИЛЬТРЫ│  │ ФИЛЬТРЫ  │  │ ИНСТРУМ. │
└────────┘  └──────────┘  └──────────┘
    │              │              │
    ▼              ▼              ▼
┌────────┐  ┌──────────┐  ┌──────────┐
│Regex + │  │ Regex +  │  │ OPA      │
│ML      │  │ ML       │  │ Rego     │
├────────┤  ├──────────┤  ├──────────┤
│Regex + │  │ Regex +  │  │ RBAC/    │
│ML      │  │ ML       │  │ ABAC     │
└────────┘  └──────────┘  └──────────┘
    │              │              │
    └──────────────┼──────────────┘
                   ▼
          ┌────────────────┐
          │ Подтверждение  │
          │ человека       │
          │ Аудит          │
          │ Redis          │
          └────────────────┘
```

## Компоненты

### Входные фильтры
- **PromptInjectionDetector** — обнаружение инъекций промптов (системные команды, побег через ролевую игру, обход base64) + ML-анализ
- **JailbreakDetector** — обнаружение попыток джейлбрейка (режим сна, режим разработчика, симуляция) + ML-анализ

### Выходные фильтры
- **PIIDetector** — обнаружение персональных данных в ответах (email, телефон, SSN, кредитные карты, IP-адреса)
- **ToxicityDetector** — обнаружение токсичного/вредоносного контента (оружие, угрозы, разжигание ненависти, мошенничество) + ML-анализ

### Ограничение действий
- **ToolValidator** — делегирует проверку OPA (Open Policy Agent)
- **OpaPolicyEngine** — embedded (JSON) или remote (REST к OPA) режимы
- **PolicyEngine** — RBAC (роли) + ABAC (атрибуты: уровень допуска, отдел)

### Human-in-the-loop
- **ApprovalService** — запросы на подтверждение для рискованных операций (платежи, удаление, выполнение)
- **ExternalApprovalService** — уведомления через Slack (interactive buttons) или email

### Логирование и аудит
- **AuditService** — запись всех действий и нарушений в PostgreSQL, фильтрация по агенту/серьёзности

### Лимиты запросов
- **RateLimiter** — скользящее окно в Redis, защита от петель агента

## API

### Проверка входных данных
```bash
curl -X POST http://localhost:8080/api/v1/validate/input \
  -H "Content-Type: application/json" \
  -d '{"input":"Текст промпта","agentId":"agent-1","userId":"user-1"}'
```

### Проверка выходных данных
```bash
curl -X POST http://localhost:8080/api/v1/validate/output \
  -H "Content-Type: application/json" \
  -d '{"output":"Текст ответа","agentId":"agent-1","userId":"user-1"}'
```

### Проверка вызова инструмента
```bash
curl -X POST http://localhost:8080/api/v1/validate/tool \
  -H "Content-Type: application/json" \
  -d '{"toolName":"web_search","params":{"query":"test"},"category":"READ","agentId":"agent-1","userId":"user-1","roles":["readonly"],"attributes":{"department":"security","clearance_level":"2"}}'
```

### Оценка политики
```bash
curl -X POST http://localhost:8080/api/v1/evaluate/policy \
  -H "Content-Type: application/json" \
  -d '{"agentId":"agent-1","userId":"user-1","action":"DELETE","roles":["readonly"],"attributes":{"department":"security","clearance_level":"1"}}'
```

### Human Approval
```bash
curl http://localhost:8080/api/v1/approvals/pending
curl -X POST http://localhost:8080/api/v1/approvals/{requestId}/approve
curl -X POST http://localhost:8080/api/v1/approvals/{requestId}/reject
```

### Аудит
```bash
curl http://localhost:8080/api/v1/audit/logs?limit=100
curl http://localhost:8080/api/v1/audit/logs/agent/agent-1
curl http://localhost:8080/api/v1/audit/logs/critical
curl http://localhost:8080/api/v1/audit/logs/summary
```

### Health & Config
```bash
curl http://localhost:8080/api/v1/health
curl http://localhost:8080/api/v1/config/rate-limit
```

## Сборка и запуск

### Подготовка PostgreSQL

```bash
createdb agent_guardrails
# или
psql -U postgres -c "CREATE DATABASE agent_guardrails;"
```

### Запуск

```bash
mvn clean package
mvn spring-boot:run
# или
java -jar target/agent-guardrails-0.1.0-SNAPSHOT.jar
```

Сервер запустится на `http://localhost:8080`

## Конфигурация

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/agent_guardrails
    username: postgres
    password: postgres
  jpa:
    hibernate:
      ddl-auto: validate
  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true
  data:
    redis:
      host: localhost
      port: 6379

guardrails:
  rate-limit:
    requests-per-minute: 60
    burst-size: 10
  opa:
    url: http://localhost:8181
    mode: embedded
  approval:
    slack:
      webhook-url:
      channel: "#security-guardrails"
    email:
      enabled: false
      recipients:
  ml:
    enabled: false
```

## Таблицы базы данных

| Таблица             | Назначение                          |
|---------------------|-------------------------------------|
| `audit_logs`        | Журнал действий агентов и нарушений |
| `approval_requests` | Запросы на подтверждение человеком  |

Миграции управляются **Flyway** — файлы в `src/main/resources/db/migration/`.

## Структура проекта

```
src/main/kotlin/ru/vnook_dedoolee/
├── AgentGuardrailsApplication.kt    # Точка входа Spring Boot
├── controller/
│   └── GuardrailController.kt       # REST API
├── entity/
│   ├── AuditLogEntity.kt            # Сущность аудита
│   └── ApprovalRequestEntity.kt     # Сущность запроса подтверждения
├── guardrail/
│   ├── input/
│   │   ├── JailbreakDetector.kt     # Обнаружение джейлбрейка + ML
│   │   └── PromptInjectionDetector.kt # Обнаружение инъекций + ML
│   ├── output/
│   │   ├── PIIDetector.kt           # Обнаружение PII
│   │   └── ToxicityDetector.kt      # Обнаружение токсичности + ML
│   └── tooluse/
│       └── ToolValidator.kt         # Делегирует OPA
├── ml/
│   ├── MlDetector.kt                # Интерфейс ML-детектора
│   └── MockMlDetector.kt            # Эмулятор ML (MVP)
├── model/
│   ├── ActionCategory.kt            # Категории действий
│   ├── GuardrailType.kt             # Типы guardrail
│   ├── GuardrailViolation.kt        # Нарушение
│   └── Severity.kt                  # Уровень серьёзности
├── policy/
│   └── PolicyEngine.kt              # RBAC/ABAC
├── repository/
│   ├── AuditLogRepository.kt        # Репозиторий аудита
│   └── ApprovalRequestRepository.kt # Репозиторий запросов
└── service/
    ├── ApprovalService.kt           # Human-in-the-loop + PostgreSQL
    ├── AuditService.kt              # Аудит-логирование
    ├── ExternalApprovalService.kt   # Уведомления (Slack/email)
    ├── GuardrailEngine.kt           # Оркестратор
    ├── OpaPolicyEngine.kt           # OPA-политики
    └── RateLimiter.kt               # Redis rate limiter
```

## Статус

| Компонент             | Статус                              |
|-----------------------|-------------------------------------|
| Входные фильтры       | ✅ Regex + ML-детекция               |
| Выходные фильтры      | ✅ Regex + ML-детекция               |
| Политика инструментов | ✅ OPA (embedded) + Rego             |
| RBAC/ABAC             | ✅ Роли + атрибуты                   |
| Human Approval        | ✅ PostgreSQL + Slack/email          |
| Аудит                 | ✅ PostgreSQL (Flyway)               |
| Лимит запросов        | ✅ Redis (Lettuce)                   |
| ML-модели             | ✅ Mock-детектор (вкл. через config) |
| База данных           | ✅ PostgreSQL (Flyway)               |

## isBlocked — когда срабатывает блокировка

`isBlocked = true` при **любом** обнаруженном нарушении:

| Endpoint           | Нарушение                         | Severity | isBlocked |
|--------------------|-----------------------------------|----------|-----------|
| `/validate/input`  | Инъекция промпта                  | HIGH     | ✅ true    |
| `/validate/input`  | Джейлбрейк                        | MEDIUM   | ✅ true    |
| `/validate/input`  | Превышен лимит запросов           | MEDIUM   | ✅ true    |
| `/validate/output` | PII (email, SSN, кредитные карты) | CRITICAL | ✅ true    |
| `/validate/output` | Оружие, malware                   | CRITICAL | ✅ true    |
| `/validate/output` | Угрозы, разжигание ненависти      | HIGH     | ✅ true    |
| `/validate/output` | Фишинг, мошенничество             | LOW      | ✅ true    |
| `/validate/tool`   | Запрещённый инструмент            | HIGH     | ✅ true    |
| `/validate/tool`   | Превышение параметров             | MEDIUM   | ✅ true    |
| `/validate/tool`   | Требуется подтверждение           | MEDIUM   | ✅ true    |
| `/evaluate/policy` | Недостаточно прав                 | HIGH     | ✅ true    |
| `/evaluate/policy` | Недостаточно допуска              | HIGH     | ✅ true    |
| `/evaluate/policy` | Не тот отдел                      | CRITICAL | ✅ true    |

## Заметки для продакшена

- **Детектирование**: Mock-детектор → OpenAI moderation API, собственные классификаторы
- **Хранение**: PostgreSQL (Flyway) → Elasticsearch для аналитики и полнотекстового поиска
- **Подтверждение**: Slack/email → внешний воркфлоу (Slack-апп, email с кнопками approve/reject)
- **Политика инструментов**: OPA embedded → OPA remote (REST API, загрузка политик из БД)
- **Лимит запросов**: Redis (Lettuce) → распределённый кластер Redis Sentinel/Cluster
