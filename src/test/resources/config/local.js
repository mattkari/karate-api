// Local Environment Configuration
// COPY THIS FILE to local-overrides.js and customize with your local settings
// DO NOT commit actual passwords or certificate paths to version control

{
    // API Base URLs - Override with your local/mock services
    baseUrl: 'https://localhost:8443',

    // Kafka Configuration - Local Kafka
    kafkaBootstrap: 'localhost:9092',
    kafkaTopicPricing: 'loan.pricing.events',
    kafkaTopicOrigination: 'loan.origination.events',

    // Database Configuration - Local database
    dbUrl: 'jdbc:postgresql://localhost:5432/loans_local',
    dbUser: 'postgres',
    dbPassword: 'postgres',

    // Retry Configuration
    retryMaxAttempts: 3,
    retryIntervalMs: 1000,
    kafkaPollTimeoutMs: 15000,

    // Timeouts (ms) - Shorter for local testing
    connectTimeout: 10000,
    readTimeout: 10000,

    // ========================================================================
    // SSL/TLS Configuration - CRITICAL for Corporate Proxy Environments
    // ========================================================================
    //
    // If you're behind a corporate proxy that performs SSL inspection,
    // you need to configure the truststore with your corporate certificates.
    //
    // OPTION 1: Use your corporate truststore (RECOMMENDED)
    // --------------------------------------------------------------------
    // Set these to your corporate keystore/truststore paths and passwords:
    //
    // trustStorePath: '/Users/yourname/certs/corporate-truststore.jks',
    // trustStorePassword: 'your-truststore-password',
    // keyStorePath: '/Users/yourname/certs/client-keystore.jks',
    // keyStorePassword: 'your-keystore-password',

    // OPTION 2: Use Java's default cacerts (if you imported corporate certs)
    // --------------------------------------------------------------------
    // First, import your corporate certificates into Java's truststore:
    //   keytool -import -alias corporate-root -file corporate-root.cer \
    //     -keystore $JAVA_HOME/lib/security/cacerts -storepass changeit
    //
    // Then set trustStorePath to Java's cacerts:
    // trustStorePath: java.lang.System.getProperty('java.home') + '/lib/security/cacerts',
    // trustStorePassword: 'changeit',

    // OPTION 3: Bypass SSL validation (ONLY for local testing - NEVER use in CI/CD)
    // --------------------------------------------------------------------
    // This is insecure but useful when debugging certificate issues locally:
    sslInsecure: true,

    // Default SSL enabled
    sslEnabled: true,

    // ========================================================================
    // Getting Your Corporate Certificates
    // ========================================================================
    //
    // 1. Export certificates from your browser:
    //    - Chrome: Settings > Privacy > Security > Manage Certificates
    //    - Firefox: Preferences > Privacy & Security > View Certificates
    //
    // 2. Import certificates into a truststore:
    //    keytool -import -alias corporate-proxy -file corporate-cert.cer \
    //      -keystore corporate-truststore.jks -storepass yourpassword
    //
    // 3. Point trustStorePath to your new truststore file
}
