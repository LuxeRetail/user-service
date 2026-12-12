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

## API Endpoints (`/api/users/**`)

- **Local Auth Helper (`local` profile only)**:
  - `POST /api/users/auth/dev-token` — issue a local HS256 Bearer JWT (`subject`, `email`, `roles`)
- **Self-Service**:
  - `GET /api/users/me` — current principal, linked profile, active role assignments, and permissions
  - `POST /api/users/me/customer` — onboard current user as a customer and link `auth_principals`
- **Customers & Addresses**:
  - `POST /api/users/customers`, `GET /api/users/customers` (`ADMIN`), `GET /api/users/customers/{customerId}`, `PATCH /api/users/customers/{customerId}`
  - `POST /api/users/customers/{customerId}/addresses`, `GET /api/users/customers/{customerId}/addresses`, `GET /api/users/customers/{customerId}/addresses/{addressId}`, `PUT /api/users/customers/{customerId}/addresses/{addressId}`, `DELETE /api/users/customers/{customerId}/addresses/{addressId}`
- **Employees (`ADMIN`)**:
  - `POST /api/users/employees`, `GET /api/users/employees`, `GET /api/users/employees/{employeeId}`, `PATCH /api/users/employees/{employeeId}`
- **RBAC & Principals (`ADMIN`)**:
  - `POST /api/users/roles`, `GET /api/users/roles`, `GET /api/users/roles/{roleCode}`, `POST /api/users/roles/{roleCode}/permissions`, `DELETE /api/users/roles/{roleCode}/permissions/{permissionCode}`
  - `POST /api/users/principals`, `GET /api/users/principals?principalKey=...`, `GET /api/users/principals/by-profile/{profileId}`, `PATCH /api/users/principals/status`
  - `POST /api/users/principals/roles`, `GET /api/users/principals/roles?principalKey=...`, `DELETE /api/users/principals/roles?principalKey=...&scopeRoleKey=...`
  - `GET /api/users/principals/audit?principalKey=...`

## Running Locally

1. Start DynamoDB Local (e.g. from `infrastructure-service`: `docker compose up -d user-db`).
   User's standalone local profile connects to `http://localhost:8002` by default.
2. Run the service (`local` profile is active by default, auto-creating all 8 tables and seeding `CUSTOMER`, `ADMIN`, and `STAFF` roles):
   ```bash
   mvn spring-boot:run
   ```
3. Open Swagger UI at `http://localhost:8081/swagger-ui.html`.
4. Call `POST /api/users/auth/dev-token` to get a test Bearer token, then click **Authorize** in Swagger UI.

## Switching to AWS Cognito (`prod` profile)

Set:
- `SPRING_PROFILES_ACTIVE=prod`
- `AWS_REGION=<region>`
- `COGNITO_ISSUER_URI=https://cognito-idp.<region>.amazonaws.com/<user-pool-id>`

Note: When updating `infrastructure-service/compose.yaml` and `api-gateway`, pass `DYNAMODB_ENDPOINT=http://user-db:8000` to `user-service` and route `/api/users,/api/users/**` to `user-service:8081`.
