package utils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Test Data Utility for generating banking domain test data.
 * Used by Karate feature files for generating unique, realistic test data.
 *
 * Usage in Karate:
 * Java.type('utils.TestDataUtil').generateSSN()
 * Java.type('utils.TestDataUtil').generateFutureDate(30)
 */
public class TestDataUtil {

    private static final Random random = new Random();

    /**
     * Generates a unique SSN for testing using SSA-reserved 900-999 area numbers.
     * These numbers are explicitly reserved and will never be assigned to real people.
     */
    public static String generateSSN() {
        return String.format("%03d-%02d-%04d",
            random.nextInt(100) + 900,
            random.nextInt(90) + 10,
            random.nextInt(10000));
    }

    /**
     * Generates a date in the future from today.
     *
     * @param days Number of days in the future
     * @return Date in ISO format (YYYY-MM-DD)
     */
    public static String generateFutureDate(int days) {
        return LocalDate.now().plusDays(days).format(DateTimeFormatter.ISO_LOCAL_DATE);
    }

    /**
     * Generates a date in the past from today.
     *
     * @param days Number of days in the past
     * @return Date in ISO format (YYYY-MM-DD)
     */
    public static String generatePastDate(int days) {
        return LocalDate.now().minusDays(days).format(DateTimeFormatter.ISO_LOCAL_DATE);
    }

    /**
     * Generates a date of birth for a person of a specific age.
     *
     * @param age Age of the person
     * @return Date of birth in ISO format
     */
    public static String generateBirthDate(int age) {
        return LocalDate.now().minusYears(age).format(DateTimeFormatter.ISO_LOCAL_DATE);
    }

    /**
     * Generates a random loan amount within a range.
     *
     * @param min Minimum amount
     * @param max Maximum amount
     * @return Random loan amount
     */
    public static int generateLoanAmount(int min, int max) {
        return random.nextInt(max - min + 1) + min;
    }

    /**
     * Generates a phone number in US format.
     */
    public static String generatePhoneNumber() {
        return String.format("(%03d) %03d-%04d",
            random.nextInt(800) + 200,
            random.nextInt(800) + 200,
            random.nextInt(10000));
    }

    /**
     * Generates a random email address.
     *
     * @param prefix Prefix for the email
     * @return Generated email address
     */
    public static String generateEmail(String prefix) {
        return prefix + "." + System.currentTimeMillis() + "@test.com";
    }

    /**
     * Generates a random zip code.
     */
    public static String generateZipCode() {
        return String.format("%05d", random.nextInt(100000));
    }

    /**
     * Calculates Loan-to-Value ratio.
     *
     * @param loanAmount  Loan amount
     * @param propertyValue Property value
     * @return LTV as percentage
     */
    public static double calculateLTV(double loanAmount, double propertyValue) {
        return (loanAmount / propertyValue) * 100;
    }

    /**
     * Calculates Debt-to-Income ratio.
     *
     * @param monthlyDebt Monthly debt payments
     * @param monthlyIncome Monthly income
     * @return DTI as percentage
     */
    public static double calculateDTI(double monthlyDebt, double monthlyIncome) {
        return (monthlyDebt / monthlyIncome) * 100;
    }

    /**
     * Generates a unique application ID.
     */
    public static String generateApplicationId() {
        return "APP_" + System.currentTimeMillis() + "_" + random.nextInt(1000);
    }

    /**
     * Generates a random credit score in a range.
     * Valid range: 300-850
     */
    public static int generateCreditScore(int min, int max) {
        int score = random.nextInt(Math.min(max, 850) - Math.max(min, 300) + 1) + Math.max(min, 300);
        return Math.max(300, Math.min(850, score));
    }

    /**
     * Gets a credit score category.
     *
     * @param score Credit score
     * @return Category (Excellent, Good, Fair, Poor)
     */
    public static String getCreditScoreCategory(int score) {
        if (score >= 740) return "Excellent";
        if (score >= 670) return "Good";
        if (score >= 580) return "Fair";
        return "Poor";
    }

    /**
     * Generates a correlation ID.
     */
    public static String generateCorrelationId() {
        return "CORR_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }
}
