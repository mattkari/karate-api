package runners;

import com.intuit.karate.junit5.Karate;

/**
 * Test runner for Loan Origination End-to-End tests.
 *
 * Execution:
 * mvn test -Dtest=OriginationTest
 * mvn test -Dtest=OriginationTest -Dkarate.env=sit
 * mvn test -Dtest=OriginationTest -Dkarate.options="--tags @e2e"
 */
public class OriginationTest {

    @Karate.Test
    Karate testOrigination() {
        return Karate.run("classpath:features/origination");
    }
}
