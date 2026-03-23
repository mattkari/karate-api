// Karate Configuration Framework
// This file is loaded before every test and provides environment-specific configuration

function fn() {
    var env = karate.env || 'dev'; // Default to 'dev' if not specified
    karate.log('Running tests in environment:', env);

    // Load environment-specific configuration
    var config = {};
    try {
        config = read('config/' + env + '.js');
    } catch (e) {
        karate.log('Warning: Could not load config for env:', env, '- using defaults');
        config = {};
    }

    // Merge with default configuration
    var defaults = {
        // Base URL for API calls - MUST be used in feature files
        baseUrl: config.baseUrl || 'https://api.dev.banking.com',

        // Kafka Configuration
        kafkaBootstrap: config.kafkaBootstrap || 'localhost:9092',
        kafkaPollTimeoutMs: config.kafkaPollTimeoutMs || 30000,
        kafkaPollIntervalMs: config.kafkaPollIntervalMs || 1000,

        // Database Configuration
        dbUrl: config.dbUrl || 'jdbc:postgresql://localhost:5432/loans_dev',
        dbUser: config.dbUser || 'test_user',
        dbPassword: config.dbPassword || 'test_pass',
        dbDriver: config.dbDriver || 'org.postgresql.Driver',

        // SSL/TLS Configuration for Corporate Proxy
        // These can be set via environment config or JVM system properties
        trustStorePath: config.trustStorePath || java.lang.System.getProperty('javax.net.ssl.trustStore') || null,
        trustStorePassword: config.trustStorePassword || java.lang.System.getProperty('javax.net.ssl.trustStorePassword') || null,
        keyStorePath: config.keyStorePath || java.lang.System.getProperty('javax.net.ssl.keyStore') || null,
        keyStorePassword: config.keyStorePassword || java.lang.System.getProperty('javax.net.ssl.keyStorePassword') || null,

        // SSL Configuration (relaxed for test environments)
        sslEnabled: config.sslEnabled !== false,
        sslInsecure: config.sslInsecure || false,  // Set to true to bypass SSL validation entirely

        // Retry Configuration
        retryMaxAttempts: config.retryMaxAttempts || 5,
        retryIntervalMs: config.retryIntervalMs || 2000,

        // HTTP Configuration
        connectTimeout: config.connectTimeout || 30000,
        readTimeout: config.readTimeout || 30000,

        // Test Data Defaults
        defaultLoanAmount: config.defaultLoanAmount || 50000,
        defaultLoanTerm: config.defaultLoanTerm || 360
    };

    // Merge environment config over defaults
    for (var key in config) {
        defaults[key] = config[key];
    }

    // Configure Karate HTTP
    karate.configure('connectTimeout', defaults.connectTimeout);
    karate.configure('readTimeout', defaults.readTimeout);

    // Configure SSL/TLS for corporate proxy environments
    if (defaults.sslInsecure) {
        // WARNING: This bypasses all SSL validation - use only for testing
        karate.log('WARNING: SSL validation is DISABLED (insecure mode)');
        karate.configure('ssl', true);
    } else if (defaults.trustStorePath) {
        // Configure custom truststore for corporate SSL certificates
        karate.log('Configuring SSL with truststore:', defaults.trustStorePath);

        // Set Java system properties for SSL
        var System = java.lang.System;
        if (defaults.trustStorePath) {
            System.setProperty('javax.net.ssl.trustStore', defaults.trustStorePath);
        }
        if (defaults.trustStorePassword) {
            System.setProperty('javax.net.ssl.trustStorePassword', defaults.trustStorePassword);
        }
        if (defaults.keyStorePath) {
            System.setProperty('javax.net.ssl.keyStore', defaults.keyStorePath);
        }
        if (defaults.keyStorePassword) {
            System.setProperty('javax.net.ssl.keyStorePassword', defaults.keyStorePassword);
        }

        // Enable SSL in Karate
        karate.configure('ssl', true);
    } else if (env !== 'prod' && defaults.sslEnabled) {
        // Default: Enable relaxed SSL for non-prod environments
        karate.log('Using relaxed SSL configuration for non-prod environment');
        karate.configure('ssl', true);
    }

    // Log SSL configuration status (without exposing passwords)
    karate.log('SSL Configuration:');
    karate.log('  - Enabled:', defaults.sslEnabled);
    karate.log('  - Insecure Mode:', defaults.sslInsecure);
    karate.log('  - TrustStore:', defaults.trustStorePath || 'Not configured');
    karate.log('  - KeyStore:', defaults.keyStorePath || 'Not configured');

    karate.log('Configuration loaded successfully');
    return defaults;
}
