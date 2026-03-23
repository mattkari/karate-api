@origination @e2e
Feature: Loan Origination End-to-End

  Complete end-to-end validation of loan origination flow:
  1. Submit loan application via API
  2. Validate Kafka event publication
  3. Verify database persistence

  Background:
    * url baseUrl
    * def auth = call read('common/auth.feature') { clientId: 'test-client', clientSecret: 'secret123' }
    * def KafkaConsumer = Java.type('kafka.KafkaConsumerUtil')
    * def DatabaseUtil = Java.type('db.DatabaseUtil')

  Scenario: Complete loan origination flow with all validations
    # Generate unique test data
    * def applicantId = 'app_' + karate.uuid()
    * def loanApplicationId = 'loan_' + karate.uuid()
    * def correlationId = 'corr_' + karate.uuid()

    # Step 1: Submit loan application via API
    Given path 'origination', 'v1', 'applications'
    And header Authorization = auth.authHeader
    And header X-Correlation-ID = correlationId
    And request
      """
      {
        applicationId: '#(loanApplicationId)',
        applicantId: '#(applicantId)',
        loanAmount: 275000,
        loanTerm: 360,
        loanType: 'CONVENTIONAL',
        propertyType: 'SINGLE_FAMILY',
        propertyAddress: {
          street: '123 Test Street',
          city: 'Testville',
          state: 'TS',
          zipCode: '12345',
          county: 'Test County'
        },
        applicant: {
          firstName: 'John',
          lastName: 'Doe',
          ssn: '999-99-9999',
          dateOfBirth: '1990-01-15',
          email: 'john.doe@test.com',
          phone: '555-123-4567'
        },
        employment: {
          employmentStatus: 'EMPLOYED',
          employerName: 'Test Corporation',
          annualIncome: 95000,
          employmentYears: 5
        },
        creditInfo: {
          creditScore: 745,
          monthlyDebtPayments: 1500
        },
        purpose: 'PURCHASE',
        estimatedValue: 350000
      }
      """
    When method post
    Then status 202
    And match response ==
      """
      {
        applicationId: '#(loanApplicationId)',
        correlationId: '#(correlationId)',
        status: 'SUBMITTED',
        submittedAt: '#string',
        estimatedProcessingTime: '#number'
      }
      """

    # Step 2: Validate Kafka event was published
    * def kafkaEvent = KafkaConsumer.consumeEvent(kafkaBootstrap, 'loan.origination.events', correlationId, 30000)
    * assert kafkaEvent != null
    * match kafkaEvent.eventType == 'APPLICATION_SUBMITTED'
    * match kafkaEvent.applicationId == loanApplicationId
    * match kafkaEvent.correlationId == correlationId
    * match kafkaEvent.applicantId == applicantId
    * match kafkaEvent.loanAmount == 275000
    * match kafkaEvent.status == 'SUBMITTED'
    * match kafkaEvent.timestamp == '#string'

    # Step 3: Verify database persistence with retry
    * def dbResults = DatabaseUtil.queryWithRetry(dbUrl, dbUser, dbPassword, "SELECT * FROM loan_applications WHERE application_id = ?", [loanApplicationId], retryMaxAttempts, retryIntervalMs)
    * assert dbResults.size() == 1
    * match dbResults[0] ==
      """
      {
        application_id: '#(loanApplicationId)',
        correlation_id: '#(correlationId)',
        applicant_id: '#(applicantId)',
        status: 'SUBMITTED',
        loan_amount: 275000.00,
        loan_term: 360,
        loan_type: 'CONVENTIONAL',
        property_type: 'SINGLE_FAMILY',
        created_at: '#ignore',
        updated_at: '#ignore'
      }
      """

    # Step 4: Verify additional database tables
    * def applicantResults = DatabaseUtil.queryWithRetry(dbUrl, dbUser, dbPassword, "SELECT * FROM applicants WHERE applicant_id = ?", [applicantId], retryMaxAttempts, retryIntervalMs)
    * assert applicantResults.size() == 1
    * match applicantResults[0].first_name == 'John'
    * match applicantResults[0].last_name == 'Doe'
    * match applicantResults[0].email == 'john.doe@test.com'

    # Step 5: Cleanup test data
    * DatabaseUtil.execute(dbUrl, dbUser, dbPassword, "DELETE FROM applicants WHERE applicant_id = ?", [applicantId])
    * DatabaseUtil.execute(dbUrl, dbUser, dbPassword, "DELETE FROM loan_applications WHERE application_id = ?", [loanApplicationId])

  Scenario: Loan origination with underwriting approval flow
    * def applicantId = 'app_' + karate.uuid()
    * def loanApplicationId = 'loan_' + karate.uuid()
    * def correlationId = 'corr_' + karate.uuid()

    # Submit application
    Given path 'origination', 'v1', 'applications'
    And header Authorization = auth.authHeader
    And header X-Correlation-ID = correlationId
    And request
      """
      {
        applicationId: '#(loanApplicationId)',
        applicantId: '#(applicantId)',
        loanAmount: 400000,
        loanTerm: 360,
        loanType: 'CONVENTIONAL',
        propertyType: 'SINGLE_FAMILY',
        propertyAddress: {
          street: '456 Approval Lane',
          city: 'Approved City',
          state: 'AC',
          zipCode: '54321',
          county: 'Approval County'
        },
        applicant: {
          firstName: 'Jane',
          lastName: 'Smith',
          ssn: '888-88-8888',
          dateOfBirth: '1985-05-20',
          email: 'jane.smith@test.com',
          phone: '555-987-6543'
        },
        employment: {
          employmentStatus: 'EMPLOYED',
          employerName: 'Approved Industries',
          annualIncome: 150000,
          employmentYears: 8
        },
        creditInfo: {
          creditScore: 780,
          monthlyDebtPayments: 800
        },
        purpose: 'PURCHASE',
        estimatedValue: 500000
      }
      """
    When method post
    Then status 202

    # Verify initial submission event
    * def submitEvent = KafkaConsumer.consumeEvent(kafkaBootstrap, 'loan.origination.events', correlationId, 30000)
    * match submitEvent.eventType == 'APPLICATION_SUBMITTED'

    # Wait for underwriting complete event (longer timeout)
    * def underwriteEvent = KafkaConsumer.consumeEvent(kafkaBootstrap, 'loan.underwriting.events', correlationId, 60000)
    * match underwriteEvent.eventType == 'UNDERWRITING_COMPLETE'
    * match underwriteEvent.decision == 'APPROVED'

    # Verify final status in database
    * def finalStatus = DatabaseUtil.querySingle(dbUrl, dbUser, dbPassword,
      'SELECT status, decision, approved_amount FROM loan_applications WHERE application_id = ?',
      [loanApplicationId]
    )
    * match finalStatus.status == 'APPROVED'
    * match finalStatus.decision == 'APPROVED'
    * match finalStatus.approved_amount >= 400000

    # Cleanup test data
    * DatabaseUtil.execute(dbUrl, dbUser, dbPassword, "DELETE FROM applicants WHERE applicant_id = ?", [applicantId])
    * DatabaseUtil.execute(dbUrl, dbUser, dbPassword, "DELETE FROM loan_applications WHERE application_id = ?", [loanApplicationId])

  Scenario: Loan origination denial for high DTI
    * def applicantId = 'app_' + karate.uuid()
    * def loanApplicationId = 'loan_' + karate.uuid()
    * def correlationId = 'corr_' + karate.uuid()

    # Submit application with high DTI
    Given path 'origination', 'v1', 'applications'
    And header Authorization = auth.authHeader
    And header X-Correlation-ID = correlationId
    And request
      """
      {
        applicationId: '#(loanApplicationId)',
        applicantId: '#(applicantId)',
        loanAmount: 500000,
        loanTerm: 360,
        loanType: 'CONVENTIONAL',
        propertyType: 'SINGLE_FAMILY',
        propertyAddress: {
          street: '789 High DTI Road',
          city: 'Denial City',
          state: 'DC',
          zipCode: '11111',
          county: 'High DTI County'
        },
        applicant: {
          firstName: 'Risk',
          lastName: 'Applicant',
          ssn: '777-77-7777',
          dateOfBirth: '1995-03-10',
          email: 'risk@test.com',
          phone: '555-555-5555'
        },
        employment: {
          employmentStatus: 'EMPLOYED',
          employerName: 'High Debt Corp',
          annualIncome: 60000,
          employmentYears: 2
        },
        creditInfo: {
          creditScore: 680,
          monthlyDebtPayments: 3500
        },
        purpose: 'PURCHASE',
        estimatedValue: 550000
      }
      """
    When method post
    Then status 202

    # Verify denial event
    * def denyEvent = KafkaConsumer.consumeEvent(kafkaBootstrap, 'loan.underwriting.events', correlationId, 60000)
    * match denyEvent.eventType == 'UNDERWRITING_COMPLETE'
    * match denyEvent.decision == 'DENIED'
    * match denyEvent.denyReason == 'DEBT_TO_INCOME_RATIO_TOO_HIGH'

    # Verify denial in database
    * def denyStatus = DatabaseUtil.querySingle(dbUrl, dbUser, dbPassword,
      'SELECT status, decision, deny_reason FROM loan_applications WHERE application_id = ?',
      [loanApplicationId]
    )
    * match denyStatus.status == 'DENIED'
    * match denyStatus.decision == 'DENIED'
    * match denyStatus.deny_reason == 'DEBT_TO_INCOME_RATIO_TOO_HIGH'

    # Cleanup test data
    * DatabaseUtil.execute(dbUrl, dbUser, dbPassword, "DELETE FROM applicants WHERE applicant_id = ?", [applicantId])
    * DatabaseUtil.execute(dbUrl, dbUser, dbPassword, "DELETE FROM loan_applications WHERE application_id = ?", [loanApplicationId])
