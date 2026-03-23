package runners;

import com.intuit.karate.junit5.Karate;

/**
 * Test runner for Loan Pricing API tests.
 *
 * Execution:
 * mvn test -Dtest=PricingTest
 * mvn test -Dtest=PricingTest -Dkarate.env=sit
 * mvn test -Dtest=PricingTest -Dkarate.options="--tags @smoke"
 */
public class PricingTest {

    @Karate.Test
    Karate testPricing() {
        return Karate.run("classpath:features/pricing");
    }
}
