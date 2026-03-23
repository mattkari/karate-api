# SSL/TLS Configuration Guide for Corporate Proxy Environments

This guide explains how to configure SSL certificates when running tests behind a corporate proxy that performs SSL inspection.

## Quick Start Options

### Option 1: Insecure Mode (Quickest - Local Only)

⚠️ **WARNING**: Only use for local debugging. Never commit this setting!

```javascript
// In config/dev.js or config/local-overrides.js
sslInsecure: true
```

### Option 2: JVM System Properties (Recommended for CI/CD)

Pass keystore/truststore via JVM arguments:

```bash
mvn test -Dkarate.env=dev \
  -Djavax.net.ssl.trustStore=/path/to/truststore.jks \
  -Djavax.net.ssl.trustStorePassword=changeit \
  -Djavax.net.ssl.keyStore=/path/to/keystore.jks \
  -Djavax.net.ssl.keyStorePassword=changeit
```

### Option 3: Configuration File (Recommended for Local Dev)

Set paths in your environment config:

```javascript
// In config/local-overrides.js (create this file)
{
    baseUrl: 'https://your-api.example.com',

    trustStorePath: 'C:/Users/YourName/certs/corporate-truststore.jks',
    trustStorePassword: 'YourPassword',
    keyStorePath: 'C:/Users/YourName/certs/client-keystore.jks',
    keyStorePassword: 'YourPassword',

    sslEnabled: true,
    sslInsecure: false
}
```

Then run: `mvn test -Dkarate.env=local`

---

## Getting Your Corporate Certificates

### Step 1: Export Certificates from Your Browser

#### Chrome/Edge
1. Navigate to any internal HTTPS site
2. Click the lock icon → Connection is secure → Certificate is valid
3. Go to "Details" tab → "Export"
4. Choose "Base64-encoded ASCII, single certificate"
5. Save as `corporate-root.cer`

#### Firefox
1. Navigate to internal HTTPS site
2. Click lock icon → Connection secure → More Information
3. View Certificate → Details → Export
4. Save as PEM or DER format

### Step 2: Create a Truststore

If you don't have a corporate truststore, create one:

```bash
# Create a new truststore
keytool -import -alias corporate-root \
  -file corporate-root.cer \
  -keystore corporate-truststore.jks \
  -storepass YourPassword

# List certificates to verify
keytool -list -keystore corporate-truststore.jks -storepass YourPassword
```

### Step 3: Import into Java's Default Truststore (Alternative)

```bash
# Find Java home
echo $JAVA_HOME  # Linux/Mac
# or
echo %JAVA_HOME%  # Windows

# Import into Java's cacerts (default password: changeit)
sudo keytool -import -alias corporate-root \
  -file corporate-root.cer \
  -keystore $JAVA_HOME/lib/security/cacerts \
  -storepass changeit
```

---

## Configuration Examples

### Corporate Proxy with Custom Truststore

```javascript
// config/dev.js
{
    baseUrl: 'https://api.corporate.com',

    trustStorePath: '/home/user/certs/corporate-truststore.jks',
    trustStorePassword: 'CorpTrust123!',
    keyStorePath: null,  // Not needed if no client cert
    keyStorePassword: null,

    sslEnabled: true,
    sslInsecure: false
}
```

### Windows Paths

```javascript
// config/local-overrides.js
{
    baseUrl: 'https://localhost:8443',

    trustStorePath: 'C:\\Users\\YourName\\certs\\truststore.jks',
    trustStorePassword: 'password123',

    sslEnabled: true,
    sslInsecure: false
}
```

### Mutual TLS (Client Certificate Required)

```javascript
// config/sit.js
{
    baseUrl: 'https://api.sit.corporate.com',

    trustStorePath: '/path/to/truststore.jks',
    trustStorePassword: 'trustpass',
    keyStorePath: '/path/to/client-keystore.jks',
    keyStorePassword: 'keypass',

    sslEnabled: true,
    sslInsecure: false
}
```

---

## Maven Configuration

### Using Maven Surefire Plugin

Add to `pom.xml` for automatic SSL configuration:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-surefire-plugin</artifactId>
    <configuration>
        <systemPropertyVariables>
            <javax.net.ssl.trustStore>${trustStore.path}</javax.net.ssl.trustStore>
            <javax.net.ssl.trustStorePassword>${trustStore.password}</javax.net.ssl.trustStorePassword>
            <javax.net.ssl.keyStore>${keyStore.path}</javax.net.ssl.keyStore>
            <javax.net.ssl.keyStorePassword>${keyStore.password}</javax.net.ssl.keyStorePassword>
        </systemPropertyVariables>
    </configuration>
</plugin>
```

Then run with:
```bash
mvn test -DtrustStore.path=/path/to/truststore.jks \
         -DtrustStore.password=changeit
```

---

## Docker Configuration

### Volume Mount Certificates

```bash
docker run --rm \
  -v /path/to/certs:/app/certs:ro \
  -e ENV=dev \
  -e TRUSTSTORE_PATH=/app/certs/truststore.jks \
  -e TRUSTSTORE_PASSWORD=changeit \
  karate-tests
```

### Build-time Copy (For Trusted Images)

```dockerfile
# In Dockerfile
COPY certs/corporate-truststore.jks /app/certs/
ENV TRUSTSTORE_PATH=/app/certs/corporate-truststore.jks
ENV TRUSTSTORE_PASSWORD=changeit
```

---

## Troubleshooting

### Error: PKIX path building failed

```
javax.net.ssl.SSLHandshakeException: sun.security.validator.ValidatorException:
PKIX path building failed: unable to find valid certification path to requested target
```

**Solution**: Your truststore doesn't contain the corporate root certificate. Import it.

### Error: Certificate verify failed

```
SSLHandshakeException: Certificate verify failed
```

**Solution**: The server certificate doesn't match your truststore. Verify you have the correct certificates.

### Debug SSL Issues

Enable SSL debugging:

```bash
mvn test -Djavax.net.debug=ssl,handshake
```

This will show detailed SSL handshake information.

---

## GitLab CI/CD Configuration

### Using CI/CD Variables

1. Set variables in GitLab:
   - `TRUSTSTORE_CONTENT` (base64 encoded truststore)
   - `TRUSTSTORE_PASSWORD`

2. In `.gitlab-ci.yml`:

```yaml
test:dev:
  stage: test
  before_script:
    - echo $TRUSTSTORE_CONTENT | base64 -d > /tmp/truststore.jks
  script:
    - mvn test -Dkarate.env=dev
      -Djavax.net.ssl.trustStore=/tmp/truststore.jks
      -Djavax.net.ssl.trustStorePassword=$TRUSTSTORE_PASSWORD
```

---

## Security Best Practices

1. **Never commit passwords or certificates** to version control
2. **Use environment variables** for CI/CD
3. **Use separate certificates** for dev/test/prod
4. **Rotate certificates** regularly
5. **Use .gitignore** to exclude certificate files

---

## Quick Reference

| Method | Use Case | Complexity |
|--------|----------|------------|
| `sslInsecure: true` | Quick local testing | Low |
| JVM `-D` properties | CI/CD pipelines | Medium |
| Config file paths | Local development | Low |
| Environment variables | Docker/Kubernetes | Medium |
