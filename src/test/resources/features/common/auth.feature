@ignore
Feature: Authentication Utility

  Background:
    * url baseUrl

  Scenario: Generate OAuth Token - Client Credentials Flow
    Given path 'auth', 'oauth', 'token'
    And request
      | grantType    | client_credentials  |
      | clientId     | #(clientId)         |
      | clientSecret | #(clientSecret)     |
      | scope        | loan.api.read loan.api.write |
    When method post
    Then status 200
    And match response == { accessToken: '#string', tokenType: 'Bearer', expiresIn: '#number' }
    * def authHeader = 'Bearer ' + response.accessToken
    * karate.set('authToken', response.accessToken)
    * karate.set('authHeader', authHeader)

  Scenario: Generate OAuth Token - Password Flow
    Given path 'auth', 'oauth', 'token'
    And request
      | grantType    | password        |
      | username     | #(username)     |
      | password     | #(password)     |
      | clientId     | #(clientId)     |
    When method post
    Then status 200
    And match response == { accessToken: '#string', tokenType: 'Bearer', expiresIn: '#number' }
    * def authHeader = 'Bearer ' + response.accessToken
    * karate.set('authToken', response.accessToken)
    * karate.set('authHeader', authHeader)

  Scenario: Get JWT Token for Internal Services
    Given path 'auth', 'jwt', 'token'
    And header X-Service-Id = serviceId
    And header X-Service-Secret = serviceSecret
    When method post
    Then status 200
    And match response == { token: '#string', expiry: '#number' }
    * def authHeader = 'Bearer ' + response.token
    * karate.set('authToken', response.token)
    * karate.set('authHeader', authHeader)
