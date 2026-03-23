@pricing @smoke
Feature: Loan Pricing API

  The Loan Pricing Service calculates interest rates and monthly payments
  based on applicant credit profile, loan amount, and term.

  Background:
    * url baseUrl
    * def auth = call read('common/auth.feature') { clientId: 'test-client', clientSecret: 'secret123' }

  Scenario: Calculate pricing for qualified borrower
    Given path 'pricing', 'v1', 'calculate'
    And header Authorization = auth.authHeader
    And request
      | loanAmount    | 150000       |
      | loanTerm      | 360          |
      | loanType      | CONVENTIONAL |
      | propertyType  | SINGLE_FAMILY |
      | occupancyType | PRIMARY       |
      | creditScore   | 750          |
      | ltv           | 80           |
      | dti           | 35           |
      | purpose       | PURCHASE     |
    When method post
    Then status 200
    And match response ==
      """
      {
        pricingId: '#string',
        correlationId: '#string',
        quotedRate: '#number',
        monthlyPayment: '#number',
        apr: '#number',
        totalInterest: '#number',
        status: 'QUOTED',
        validUntil: '#string',
        createdAt: '#string'
      }
      """
    And match response.quotedRate >= 3.0
    And match response.quotedRate <= 12.0
    And match response.monthlyPayment > 0
    And responseTime < 3000
    * def pricingId = response.pricingId
    * def correlationId = response.correlationId

  Scenario: Calculate pricing for high-risk borrower
    Given path 'pricing', 'v1', 'calculate'
    And header Authorization = auth.authHeader
    And request
      | loanAmount    | 250000       |
      | loanTerm      | 360          |
      | loanType      | CONVENTIONAL |
      | propertyType  | SINGLE_FAMILY |
      | occupancyType | PRIMARY       |
      | creditScore   | 620          |
      | ltv           | 95           |
      | dti           | 48           |
      | purpose       | PURCHASE     |
    When method post
    Then status 200
    And match response ==
      """
      {
        pricingId: '#string',
        correlationId: '#string',
        quotedRate: '#number',
        monthlyPayment: '#number',
        apr: '#number',
        totalInterest: '#number',
        status: 'QUOTED',
        validUntil: '#string',
        createdAt: '#string'
      }
      """
    # Higher rate for high-risk borrower
    And match response.quotedRate > 6.0

  Scenario: Reject pricing request with invalid credit score
    Given path 'pricing', 'v1', 'calculate'
    And header Authorization = auth.authHeader
    And request
      | loanAmount    | 100000       |
      | loanTerm      | 360          |
      | loanType      | CONVENTIONAL |
      | propertyType  | SINGLE_FAMILY |
      | occupancyType | PRIMARY       |
      | creditScore   | 500          |
      | ltv           | 80           |
      | dti           | 30           |
      | purpose       | PURCHASE     |
    When method post
    Then status 400
    And match response ==
      """
      {
        errorCode: 'CREDIT_SCORE_TOO_LOW',
        message: '#string',
        timestamp: '#string'
      }
      """

  Scenario Outline: Calculate pricing with different loan terms
    Given path 'pricing', 'v1', 'calculate'
    And header Authorization = auth.authHeader
    And request
      | loanAmount    | 200000       |
      | loanTerm      | <term>       |
      | loanType      | CONVENTIONAL |
      | propertyType  | SINGLE_FAMILY |
      | occupancyType | PRIMARY       |
      | creditScore   | 720          |
      | ltv           | 80           |
      | dti           | 35           |
      | purpose       | REFINANCE    |
    When method post
    Then status 200
    And match response ==
      """
      {
        pricingId: '#string',
        correlationId: '#string',
        quotedRate: '#number',
        monthlyPayment: '#number',
        apr: '#number',
        totalInterest: '#number',
        status: 'QUOTED',
        validUntil: '#string',
        createdAt: '#string'
      }
      """
    And match response.monthlyPayment > 0
    And responseTime < 3000

    Examples:
      | term |
      | 180  |
      | 360  |

  @negative
  Scenario: Return 401 for missing authorization
    Given path 'pricing', 'v1', 'calculate'
    And request
      | loanAmount | 100000 |
      | loanTerm   | 360    |
    When method post
    Then status 401
    And match response ==
      """
      {
        error: 'UNAUTHORIZED',
        message: '#string'
      }
      """

  @negative
  Scenario: Return 400 for invalid request body
    Given path 'pricing', 'v1', 'calculate'
    And header Authorization = auth.authHeader
    And request
      | loanAmount | 'invalid' |
      | loanTerm   | 360       |
    When method post
    Then status 400
    And match response ==
      """
      {
        errorCode: '#string',
        message: '#string',
        timestamp: '#string'
      }
      """
