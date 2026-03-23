// System Integration Testing Environment Configuration
{
    // API Base URLs
    baseUrl: 'https://api.sit.banking.com',

    // Loan Pricing Service
    pricingServiceUrl: 'https://pricing-service.sit.banking.com',

    // Loan Origination Service
    originationServiceUrl: 'https://origination-service.sit.banking.com',

    // Kafka Configuration
    kafkaBootstrap: 'kafka-sit.banking.com:9092,kafka-sit2.banking.com:9092',
    kafkaTopicPricing: 'loan.pricing.events',
    kafkaTopicOrigination: 'loan.origination.events',

    // Database Configuration (use environment variables or CI/CD secrets in production)
    dbUrl: 'jdbc:postgresql://db-sit.banking.com:5432/loans_sit',
    dbUser: java.lang.System.getenv('DB_USER') || 'test_automation_user',
    dbPassword: java.lang.System.getenv('DB_PASSWORD') || '',

    // Retry Configuration (SIT - longer timeouts for slower env)
    retryMaxAttempts: 10,
    retryIntervalMs: 3000,
    kafkaPollTimeoutMs: 60000,

    // Timeouts (ms)
    connectTimeout: 45000,
    readTimeout: 45000,

    // SSL/TLS Configuration for Corporate Proxy
    // Option 1: Specify keystore/truststore paths (recommended for corporate environments)
    trustStorePath: null,  // e.g., '/path/to/corporate-truststore.jks' or 'C:/Users/username/certs/truststore.jks'
    trustStorePassword: null,  // e.g., 'changeit'
    keyStorePath: null,  // e.g., '/path/to/client-keystore.jks'
    keyStorePassword: null,  // e.g., 'changeit'

    // Option 2: Use insecure mode (bypasses SSL validation - NOT recommended for production)
    sslInsecure: false,

    // Option 3: Default SSL enabled (uses Java default truststore)
    sslEnabled: true
}
