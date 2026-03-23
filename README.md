# Loan API Automation Framework

Production-ready **Karate DSL** test automation framework for banking loan microservices. Validates API responses, Kafka event publication, and database persistence in an end-to-end flow.

## Architecture

```
karate-api/
├── src/test/
│   ├── java/
│   │   ├── runners/           # JUnit 5 test runners
│   │   │   ├── AllTests.java  # Parallel runner (Failsafe - integration tests)
│   │   │   ├── PricingTest.java
│   │   │   └── OriginationTest.java
│   │   ├── kafka/             # Kafka consumer utilities
│   │   │   └── KafkaConsumerUtil.java
│   │   ├── db/                # JDBC database utilities
│   │   │   └── DatabaseUtil.java
│   │   └── utils/             # Test data helpers
│   │       └── TestDataUtil.java
│   └── resources/
│       ├── features/
│       │   ├── pricing/       # Loan pricing API tests
│       │   ├── origination/   # Loan origination E2E tests
│       │   └── common/        # Reusable features (auth, etc.)
│       ├── config/            # Environment configurations
│       │   ├── dev.js         # Development environment
│       │   ├── sit.js         # System Integration Testing
│       │   └── local.js       # Local override template
│       └── karate-config.js   # Main Karate configuration
├── pom.xml
├── Dockerfile
├── .gitlab-ci.yml
├── SSL-SETUP-GUIDE.md
└── README.md
```

## Tech Stack

| Technology | Purpose |
|---|---|
| **Java 17** | Runtime environment |
| **Maven 3.8+** | Build & dependency management |
| **Karate DSL 1.5** | API testing framework (karate-junit5) |
| **JUnit 5** | Test execution engine |
| **Apache Kafka Client** | Event validation (no Spring Kafka) |
| **PostgreSQL JDBC** | Database validation (no JPA) |
| **Jackson** | JSON parsing in Kafka utilities |

## Prerequisites

- Java 17 or higher
- Maven 3.8+
- Access to Kafka cluster (for E2E tests)
- Access to PostgreSQL database (for E2E tests)
- Environment variables for credentials (see [Configuration](#environment-variables))

## Getting Started

```bash
# Clone the repository
git clone https://github.com/<your-user>/karate-api.git
cd karate-api

# Set required environment variables
export DB_USER=test_automation_user
export DB_PASSWORD=your_db_password

# Run smoke tests against dev
mvn test -Dkarate.options="--tags @smoke"
```

## Configuration

### Environment Configuration

Configuration files live in `src/test/resources/config/`:

| File | Environment | Notes |
|---|---|---|
| `dev.js` | Development | Default environment |
| `sit.js` | System Integration Testing | Longer timeouts |
| `local.js` | Local development template | Copy to `local-overrides.js` |

Each config sets: API base URLs, Kafka bootstrap servers, database connection details, timeouts, retry settings, and SSL options.

### Environment Variables

Database credentials are read from environment variables (not hardcoded):

| Variable | Description |
|---|---|
| `DB_USER` | Database username |
| `DB_PASSWORD` | Database password |
| `TRUSTSTORE_PATH` | Path to SSL truststore (optional) |
| `TRUSTSTORE_PASSWORD` | Truststore password (optional) |
| `KEYSTORE_PATH` | Path to SSL keystore (optional) |
| `KEYSTORE_PASSWORD` | Keystore password (optional) |

### Running Tests

```bash
# Run all tests (default: dev environment)
mvn test

# Run against SIT environment
mvn test -Dkarate.env=sit

# Run specific test class
mvn test -Dtest=PricingTest

# Run with tags
mvn test -Dkarate.options="--tags @smoke"

# Run E2E tests only
mvn test -Dkarate.options="--tags @e2e"

# Run integration tests in parallel (4 threads, via Failsafe)
mvn verify -Dkarate.env=dev
```

## Test Categories

### Pricing API Tests (`@pricing @smoke`)

Tests for loan pricing calculations:
- ✅ Qualified borrower pricing with response schema validation
- ✅ High-risk borrower pricing (elevated rates)
- ✅ Invalid credit score rejection (400)
- ✅ Multiple loan terms via Scenario Outline (180/360 months)
- ✅ Missing authorization (401)
- ✅ Invalid request body (400)
- ✅ Response time SLA assertions (`< 3000ms`)

### Origination E2E Tests (`@origination @e2e`)

Complete end-to-end validation with cleanup:
1. Submit loan application via REST API
2. Validate Kafka event publication (correlation ID filtering)
3. Verify database persistence with retry + exponential backoff
4. Cleanup test data after each scenario

Scenarios:
- ✅ Full origination flow with all validations
- ✅ Underwriting approval flow
- ✅ Denial for high debt-to-income ratio

## Utilities

### Kafka Consumer Utility

Consumes events with correlation ID filtering and configurable timeout:

```gherkin
* def KafkaConsumer = Java.type('kafka.KafkaConsumerUtil')
* def event = KafkaConsumer.consumeEvent(kafkaBootstrap, 'loan.pricing.events', correlationId, 30000)
```

Features: unique consumer group per call, metadata enrichment, partition-level consumption support.

### Database Utility

Query database with retry mechanism and exponential backoff:

```gherkin
* def DatabaseUtil = Java.type('db.DatabaseUtil')
* def results = DatabaseUtil.queryWithRetry(
    dbUrl, dbUser, dbPassword,
    'SELECT * FROM loan_applications WHERE application_id = ?',
    [applicationId],
    10,   // max attempts
    2000  // base interval ms (doubles each retry, capped at 30s)
)
```

Additional methods: `query()`, `querySingle()`, `execute()`, `exists()`, `count()`.

### Test Data Utility

Generate realistic banking test data:

```gherkin
* def TestDataUtil = Java.type('utils.TestDataUtil')
* def ssn = TestDataUtil.generateSSN()           // SSA-reserved 900-999 range
* def appId = TestDataUtil.generateApplicationId()
* def score = TestDataUtil.generateCreditScore(700, 800)
* def ltv = TestDataUtil.calculateLTV(loanAmount, propertyValue)
```

## Docker Execution

```bash
# Build Docker image
docker build -t karate-tests .

# Run tests in container
docker run --rm \
  -e ENV=sit \
  -e KARATE_OPTIONS="--tags @smoke" \
  -e DB_USER=test_user \
  -e DB_PASSWORD=secret \
  karate-tests

# Mount test reports
docker run --rm \
  -v $(pwd)/reports:/app/target/karate-reports \
  -e ENV=dev \
  karate-tests

# With SSL certificates
docker run --rm \
  -v /path/to/certs:/app/certs:ro \
  -e ENV=sit \
  -e TRUSTSTORE_PATH=/app/certs/truststore.jks \
  -e TRUSTSTORE_PASSWORD=changeit \
  karate-tests
```

> **Note:** SSL properties are only passed to the JVM when the corresponding environment variables are set. The runtime uses a slim `eclipse-temurin:17-jre-alpine` image.

## GitLab CI/CD

The pipeline (`.gitlab-ci.yml`) includes:

| Job | Stage | Trigger | Environment |
|---|---|---|---|
| `build` | build | MRs, main, develop | — |
| `test:dev` | test | MRs, main, develop | dev |
| `test:sit` | test | main, develop | sit |
| `test:smoke` | test | MRs, main | dev |
| `test:e2e` | test | Manual (scheduled/main/develop) | sit |
| `test:parallel` | test | MRs | dev |
| `test:with-ssl` | test | Manual (main/develop) | sit |

## Build Plugins

| Plugin | Purpose |
|---|---|
| **maven-surefire-plugin** | Runs `*Test.java` runners (unit/focused tests) |
| **maven-failsafe-plugin** | Runs `AllTests.java` in parallel (integration/E2E via `mvn verify`) |
| **maven-compiler-plugin** | Java 17 source/target |

## Design Principles

- **Karate-first** — feature files drive all tests
- **No Spring Boot** — lightweight, fast startup
- **No JPA** — JDBC-only for direct database validation
- **Parallel execution** — 4-thread parallel via Failsafe
- **Reusable auth** — shared OAuth/JWT feature file
- **Environment-aware** — config per env, no hardcoded URLs or credentials
- **Test isolation** — unique IDs per scenario, cleanup after E2E tests
- **Exponential backoff** — resilient retry logic for async validations

## Adding New Tests

1. Create feature file under the appropriate directory:
   - `src/test/resources/features/pricing/` for pricing tests
   - `src/test/resources/features/origination/` for origination tests

2. Use `baseUrl` from configuration (no hardcoding):

```gherkin
Feature: My New Feature
  Background:
    * url baseUrl
    * def auth = call read('common/auth.feature') { clientId: 'test-client', clientSecret: 'secret' }

  Scenario: My test
    Given path 'api', 'v1', 'resource'
    And header Authorization = auth.authHeader
    ...
```

3. Run with the proper environment:

```bash
mvn test -Dkarate.env=sit -Dkarate.options="--tags @my-tag"
```

## SSL/TLS Configuration

For corporate proxy environments with SSL inspection, see [SSL-SETUP-GUIDE.md](SSL-SETUP-GUIDE.md).

**Quick options:**

| Method | Use Case |
|---|---|
| `sslInsecure: true` in config | Quick local testing only |
| `-Djavax.net.ssl.trustStore=...` | CI/CD pipelines |
| `trustStorePath` in config file | Local development |
| `TRUSTSTORE_PATH` env var | Docker/Kubernetes |

## Troubleshooting

| Problem | Solution |
|---|---|
| **Kafka events not found** | Increase `kafkaPollTimeoutMs` in config; verify topic name and bootstrap servers |
| **Database records not found** | Increase `retryMaxAttempts`; verify connection details |
| **SSL handshake failures** | See [SSL-SETUP-GUIDE.md](SSL-SETUP-GUIDE.md); try `sslInsecure: true` for local debugging |
| **Tests not discovered** | Ensure runners use `classpath:features/...` paths; verify `public class` modifier |
| **401 Unauthorized** | Check auth feature is called in Background; verify client credentials |

## Reports

Test reports are generated in:
- `target/karate-reports/` — HTML reports with request/response details
- `target/surefire-reports/` — JUnit XML reports (CI integration)

## License

This project is proprietary. See your organization's licensing terms.
