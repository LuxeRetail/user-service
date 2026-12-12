# LuxeRetail User Service

Spring Boot microservice owning customer profiles, addresses, employees, external identity principal links (Amazon Cognito / OIDC), and RBAC.

## DynamoDB Tables (8)

| Table | Key Schema | GSI |
| :--- | :--- | :--- |
| `customers` | `PK: customer_id` | `gsi_contact_email` (`contact_email`) |
| `customer_addresses` | `PK: customer_id`, `SK: address_id` | — |
| `employees` | `PK: employee_id` | — |
| `auth_principals` | `PK: principal_key` (`{issuer}#{subject}`) | `gsi_profile_id` (`profile_id`) |
| `roles` | `PK: role_code` | — |
| `role_permissions` | `PK: role_code`, `SK: permission_code` | — |
| `role_assignments` | `PK: principal_key`, `SK: scope_role_key` | — |
| `authorization_audit` | `PK: principal_key`, `SK: timestamp_event_key` | — |

## Running in AWS Production Mode (`prod` profile)

### 1. Create the 8 DynamoDB Tables in AWS (On-Demand / PAY_PER_REQUEST)
```powershell
aws cloudformation deploy `
  --region ap-southeast-2 `
  --stack-name luxeretail-user-dynamodb `
  --template-file aws/dynamodb-tables.yaml
```
*(Pass `--parameter-overrides EnablePitr=true` to enable Point-in-Time Recovery.)*

### 2. Run `user-service` with Real AWS Cognito + AWS DynamoDB
Defaults are already set for region `ap-southeast-2`, User Pool `ap-southeast-2_c4gviZ8st`, and App Client `msfgcttasq0bfook4ii9d95sg` (override via `AWS_REGION`, `COGNITO_ISSUER_URI`, `COGNITO_CLIENT_ID`):
```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=prod"
```
*(Or test real AWS Cognito against DynamoDB Local with `-Dspring-boot.run.profiles=local,cognito`.)*

### 3. Get a Real Cognito JWT via AWS CLI
```powershell
aws cognito-idp initiate-auth `
  --region ap-southeast-2 `
  --auth-flow USER_PASSWORD_AUTH `
  --client-id msfgcttasq0bfook4ii9d95sg `
  --auth-parameters USERNAME=<email>,PASSWORD=<password>
```
Paste the returned `AccessToken` (or `IdToken`) into **Authorize** in Swagger UI (`http://localhost:8081/swagger-ui.html`).

## Running Fully Offline (`local` profile)

1. Start DynamoDB Local (`docker compose up -d dynamodb` in `infrastructure-service`).
2. Run `mvn spring-boot:run`.
3. Call `POST /api/users/auth/dev-token` to get a local test Bearer token.
