package runners;

import com.intuit.karate.junit5.Karate;

/**
 * Parallel test runner for all API tests.
 * Executes all feature files in parallel for faster test execution.
 *
 * Execution:
 * mvn test -Dtest=AllTests
 * mvn test -Dtest=AllTests -Dkarate.env=sit
 * mvn test -Dtest=AllTests -Dkarate.options="--tags @smoke"
 */
public class AllTests {

    @Karate.Test
    Karate testAll() {
        return Karate.run("classpath:features")
                .parallel(4);
    }
}
