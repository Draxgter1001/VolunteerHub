# VolunteerHub: Shift & Resource Coordination Platform

A multi-tenant platform designed to help small nonprofits (food banks, shelters, community kitchens) move away from spreadsheet chaos and WhatsApp groups. VolunteerHub handles shift publishing, concurrent volunteer claiming, capacity management, and resource coordination with enterprise-grade security and data integrity.

## 🎯 The "Why"
Nonprofits often handle sudden surges of volunteers for limited slots. This project was built to solve the real-world race conditions and data isolation challenges that arise when coordinating hundreds of people across different local organizations, proving that high-quality architecture isn't just for massive enterprises.

---

## 🧠 Key Architectural Decisions & Hard Problems Solved

### Concurrency: Why Optimistic over Pessimistic Locking?
When a Saturday shift has one slot left and 20 volunteers tap "Claim" at the exact same millisecond, the system must not overbook. 

I chose **Optimistic Locking (`@Version`)** over Pessimistic Locking for this workflow. 
* **The Reasoning:** Pessimistic locking locks the database row for the duration of the transaction, which creates a bottleneck and drains connection pools during high-traffic surges. Optimistic locking allows all threads to read concurrently, only rejecting the conflicting updates at the moment of the write. 
* **The Implementation:** Spring Data JPA's `@Version` handles the application-level optimistic lock, but as a final backstop, the PostgreSQL database enforces a hard constraint: `CHECK (spots_taken <= capacity)`. 
* **The Proof:** This is verified by a dedicated parallel-thread integration test running against a real PostgreSQL instance via Testcontainers. *(See `ShiftConcurrencyIntegrationTest.java`)*.

### Strict Multi-Tenancy & Authorization
Authentication is just the front door; authorization is the house. VolunteerHub implements strict multi-tenancy.
* A Coordinator at Organization A is mathematically prevented from fetching, modifying, or leaking data belonging to Organization B.
* Enforced via method-level security (`@PreAuthorize`) and strict tenant-scoping in the Repository layer.
* Cross-tenant access attempts are actively tested and asserted to fail in the test suite.

### Time & Timezone Management
Handling time across different regions is notoriously error-prone. 
* All timestamps (shifts, cancellation deadlines, auditing) are stored exclusively as `Instant` in UTC in the database.
* The application layer retains IANA timezone identifiers (e.g., `America/New_York`) per Organization, allowing the React frontend to properly render local times and respect Daylight Saving Time transitions seamlessly.

---

## 🛠 Tech Stack

**Backend**
* **Java 21 & Spring Boot 3.x**
* **Spring Security:** Stateless JWT access tokens + server-side rotating refresh tokens.
* **Database:** PostgreSQL.
* **Migrations:** Flyway (Strictly no `ddl-auto: update` in production).
* **Rate Limiting:** Bucket4j protecting authentication endpoints.

**Frontend**
* **React:** Functional components & hooks.
* **State Management:** TanStack Query (React Query) for server state caching/syncing.
* **Routing:** React Router.
* **Styling:** Tailwind CSS.

**Infrastructure & DevOps**
* **Local Dev:** Docker Compose (App, Postgres, MailHog for isolated email testing).
* **Builds:** Multi-stage Dockerfiles for optimized, small-footprint images.

---

## 🔒 Security Posture

Security is implemented by design, not as an afterthought:
* **Token Rotation & Revocation:** Refresh tokens are stored server-side. Token reuse detection is implemented to instantly revoke a token family if a hijacked token is used.
* **DTO Boundaries:** Strict separation between database entities and API responses using mapping. No entity leakage.
* **Input Validation:** Bean Validation (`@Valid`) at the controller boundary.
* **CORS:** Explicitly configured for allowed origins; no wildcard `*` loopholes.
* **Audit Trails:** JPA Auditing automatically tracks `createdBy` and `updatedAt` for accountability.
* **Secrets Management:** Credentials injected via environment variables (`.env`). A `.env.example` is committed to the repository for developer onboarding.

---

## 🧪 Testing Pyramid

The test suite ensures reliability across all layers:
* **Unit Tests:** Business logic and timezone calculations.
* **Data Slices:** `@DataJpaTest` for repository queries and tenant isolation checks.
* **Integration Tests:** Testcontainers spins up an ephemeral PostgreSQL database to test Flyway migrations and concurrency locks in a production-like environment.
* **Security Tests:** Dedicated tests validating expired tokens, tampered JWT signatures, and role-based access control rejections.

---

## 🚀 Local Development Setup

### Prerequisites
* Docker & Docker Compose
* Java 21+
* Node.js 20+

## Getting Started

1. **Clone and Configure**

```bash
git clone ...
cd project
```

2. **Spin up Infrastructure**

```bash
docker compose up -d
```

3. **Run Backend**

```bash
cd backend
./mvnw spring-boot:run
```

4. **Run Frontend**

```bash
cd frontend
npm install
npm run dev
```
  
