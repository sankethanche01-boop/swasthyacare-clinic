# SwasthyaCare — Multi-Doctor Clinic Appointment, Billing & Notification System

A complete full-stack **Java (OOPs + Spring Boot 4.2.1 + JDBC)**, **MySQL 8.0**, and warm **HTML5 / CSS3 / Vanilla JavaScript** web application — paired with executable **DBMS Assignments 3, 4, and 5** (SQL & MongoDB) built against the exact same `clinic_management` database.

> **Spring Boot 4 Note:** Spring Boot `4.2.1` modularized and deprecated `spring-boot-starter-web` in favor of **`spring-boot-starter-webmvc`** (used in `pom.xml`). JSON serialization uses Jackson 3 natively for `java.time` (`LocalDate` / `LocalDateTime`).

---

## Prerequisites

- **Java JDK 17+** (`java -version`)
- **Apache Maven 3.9+** (`mvn -version`)
- **MySQL 8.0+** (`mysql --version`, running locally on port `3306`)
- **MongoDB Shell (`mongosh`)** — only needed for Assignment 5 Q5 (`assignment5_nosql_concurrency.js`)

---

## 1. Project Structure

```text
multi doctor clinic system/
├── pom.xml                                       # Spring Boot 4.2.1 + WebMVC + JDBC + MySQL
├── schema_and_seed.sql                           # Master schema (10 core tables + ALTER TABLE + Notification + trigger + proc + seeds)
├── README.md
├── dbms_assignments/
│   ├── assignment3_advanced_sql.sql              # Q1(a)-(f) & Q2(a)-(f)
│   ├── assignment4_transactions_indexing.sql     # Q3(b), Q3(f) guide & Q4(a),(b),(c),(e)
│   ├── session_A.sql                             # Q3(f) Session A (Lost Update + FOR UPDATE fix)
│   ├── session_B.sql                             # Q3(f) Session B
│   ├── assignment5_nosql_concurrency.js          # Q5 MongoDB script (clinic_nosql)
│   └── assignment5_two_session_concurrency.sql   # Q6(a)-(c) Dirty Read, Non-Repeatable Read, Deadlock
└── src/
    ├── main/
    │   ├── java/com/clinic/
    │   │   ├── ClinicManagementApplication.java
    │   │   ├── model/                            # abstract Person -> Doctor, Patient; Specialty, Appointment, Invoice, Payment, Notification, TimeSlot
    │   │   ├── dto/                              # Request/Response payloads
    │   │   ├── exception/                        # Custom exceptions + @RestControllerAdvice handler
    │   │   ├── payment/                          # PaymentGateway interface + UPI, Card, Cash + Factory
    │   │   ├── dao/                              # 100% PreparedStatement JDBC DAOs + SELECT ... FOR UPDATE tx
    │   │   ├── service/                          # ClinicService + multithreaded NotificationSchedulerService
    │   │   └── controller/                       # REST API controllers (/api/...)
    │   └── resources/
    │       ├── application.properties            # MySQL credentials (supports DB_USERNAME / DB_PASSWORD env vars)
    │       └── static/                           # Zero-build SPA (index.html, css/styles.css, js/app.js, images/avatars/*.svg)
    └── test/
        └── java/com/clinic/PaymentGatewayFactoryTest.java
```

---

## 2. Import the Database (`clinic_management`)

Run these two commands from the project root directory (the second script applies non-breaking `ALTER TABLE` auth/file columns and creates `OtpVerification` without dropping any existing tables):

```bash
mysql -u root -p < schema_and_seed.sql
mysql -u root -p < schema_update.sql
```

**Default Seeded Login Credentials (BCrypt-hashed automatically on startup by `PasswordSeedInitializer`):**
- **Patients** (password: `patient123`): e.g. `rahul.verma@example.in` / `9845011101`, `priya.deshpande@example.in` / `9822022202`, `neha.joshi@example.in` / `9820044404`
- **Doctors** (password: `doctor123`): e.g. `rajesh.kulkarni@swasthyacare.in` / `9820111201`, `ananya.sharma@swasthyacare.in` / `9820111202`, `vikram.patel@swasthyacare.in` / `9820111203`

**Seeded Highlights:**
- **6 Specialties:** Orthopedics, Dermatology, General Medicine (Physician), Cardiology, Pediatrics, ENT
- **7 Doctors** (₹400–₹800 fees). **Dr. Siddharth Rao** intentionally has zero appointments so Assignment 3 Q1(a)'s `LEFT JOIN ... WHERE appointment_id IS NULL` immediately returns a meaningful row.
- **8 Patients**, **10 Medicines**, **18 Appointments** (relative to `CURDATE()` so today/tomorrow slot chips always render realistically), **4 Prescriptions**, **18 Invoices** (PAID/UNPAID/CANCELLED), **10 Payments**, and **scheduled consultation-date Notifications**.
- Local SVG doctor portrait avatars are stored in `src/main/resources/static/images/avatars/` (with `default-doctor.svg` fallback). To use photorealistic portraits, drop `.png`/`.jpg` files into `src/main/resources/static/images/` and update `Doctor.image_url` via SQL `UPDATE`.

---

## 3. Configure & Run the Spring Boot Web App

1. Open `src/main/resources/application.properties` and set your MySQL password:
   ```properties
   spring.datasource.username=${DB_USERNAME:root}
   spring.datasource.password=${DB_PASSWORD:YOUR_MYSQL_PASSWORD}
   ```
   *(Or set `DB_USERNAME` and `DB_PASSWORD` in your terminal environment without editing the file.)*

2. Optional quick unit test (payment gateways, no DB required):
   ```bash
   mvn test
   ```

3. Start the server:
   ```bash
   mvn spring-boot:run
   ```

4. Open **http://localhost:8080** in your browser.

### REST API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | `/api/specialties` | List all clinic specialties |
| `GET` | `/api/doctors?specialtyId=&search=` | Filterable doctor directory |
| `GET` | `/api/doctors/{id}/slots?date=YYYY-MM-DD` | Live 24×7 20-min slots (72 slots/day, 12:00 AM–11:40 PM) with `AVAILABLE` / `BOOKED` / `bookedByMe` status |
| `POST` | `/api/appointments/book` | Atomic tx (`setAutoCommit(false)` + `FOR UPDATE`): patient lookup/create, `Appointment`, `Invoice`, `Notification` |
| `POST` | `/api/payments/pay` | Polymorphic `PaymentGateway` (`UPI`, `CARD`, `CASH`); UPI/Card mark `Invoice.status = 'PAID'` & record `Payment` (`PAY-2026-XXXX`); Cash keeps invoice `UNPAID` for reception |
| `GET` | `/api/patients/appointments?email=` | Patient visit history, payment refs, and reminders |
| `GET` | `/api/notifications?email=` | Upcoming consultation reminders managed by `ScheduledExecutorService` |
| `POST` | `/api/notifications/{id}/read` | Mark a reminder alert as read |
| `GET` | `/login` · `/login.html` | Dedicated full-page Login & OTP Registration portal (Patient + Doctor) |
| `POST` | `/api/auth/send-otp` | Generate 6-digit OTP in `OtpVerification` (5 min validity + console log + demo banner) |
| `POST` | `/api/auth/register-patient` | Verify OTP, BCrypt-hash password, insert `Patient` + `PatientPhone` |
| `POST` | `/api/auth/login/patient` | Login with Mobile Number **or** Gmail + Password (`HttpSession`) |
| `POST` | `/api/auth/login/doctor` | Login with Doctor Mobile **or** Gmail + Password (`HttpSession`) |
| `GET` / `POST` | `/api/auth/me` · `/api/auth/logout` | Session inspection & sign-out |
| `GET` | `/api/medicines` | List medicines from `Medicine` table |
| `GET` | `/api/doctor/appointments` | Doctor Dashboard schedule for logged-in `doctor_id` |
| `POST` | `/api/doctor/prescriptions` | Multipart/JSON prescription save (medicines + optional PDF/PNG/JPG upload → marks `COMPLETED`) |
| `GET` | `/api/patients/appointments/{id}/prescription` | Printable prescription + medicines + uploaded file download |
| `GET` | `/uploads/prescriptions/**` | Static file serving for uploaded prescriptions |

Seeded patient emails you can try immediately in **My Appointments & Reminders**:
- `rahul.verma@example.in`
- `priya.deshpande@example.in`
- `neha.joshi@example.in`

---

## 4. Executing DBMS Assignments 3, 4 & 5 (For Lab Screenshots)

Always run `schema_and_seed.sql` first so every script begins from a clean state.

### Assignment 3 — Advanced SQL, Views, Triggers, Stored Proc, SQLi & Normalization
Includes intentional negative tests in **Q1(d)** (overlapping trigger rejection) and **Q1(e)** (overlapping stored-procedure rollback). Pass `--force` so `mysql` logs the expected `ERROR 1644 (45000)` and continues through **Q1(f)** and **Q2**:

```bash
mysql --force -t -u root -p < dbms_assignments/assignment3_advanced_sql.sql
```

### Assignment 4 — Transactions, Lost Updates, 10K Seeding & Indexing
Run Q3(b) and Q4(a–e):

```bash
mysql -t -u root -p < dbms_assignments/assignment4_transactions_indexing.sql
```

For **Q3(f)** two-session Lost Update demo & `SELECT ... FOR UPDATE` fix, open **two separate MySQL terminals** and execute the numbered `[STEP A1]`, `[STEP B1]`, ... blocks in alternating order from:
- Terminal 1: `dbms_assignments/session_A.sql`
- Terminal 2: `dbms_assignments/session_B.sql`

### Assignment 5 — MongoDB (`clinic_nosql`) & Concurrency Anomalies
**Q5 (MongoDB via `mongosh`):**
```bash
mongosh --file dbms_assignments/assignment5_nosql_concurrency.js
```

**Q6 (MySQL Two-Session Concurrency — Dirty Read, Non-Repeatable Read & Deadlock):**
Open **two separate MySQL terminals** and execute the `SESSION A` and `SESSION B` blocks from `dbms_assignments/assignment5_two_session_concurrency.sql` in the labeled step order. (For Q6(c), InnoDB automatically breaks the opposite-order lock cycle with `ERROR 1213 (40001): Deadlock found when trying to get lock`.)

---

## 5. Key OOP & Security Design Highlights

- **Abstraction & Inheritance:** `abstract class Person` specialized by `Doctor` and `Patient` (`getRoleSummary()`).
- **Polymorphism & Factory Pattern:** `PaymentGateway` interface implemented by `UpiPaymentGateway`, `CardPaymentGateway`, and `CashAtClinicGateway`, resolved dynamically via `PaymentGatewayFactory`.
- **Exception Handling:** Custom exceptions (`SlotAlreadyBookedException`, `PaymentFailedException`, `ResourceNotFoundException`, `ValidationException`) mapped cleanly via `@RestControllerAdvice` (`GlobalExceptionHandler`).
- **SQL Injection Defense:** Every JDBC query uses parameterized `PreparedStatement` `?` bindings; zero string concatenation of user input.
- **Multithreading:** `NotificationSchedulerService` runs a daemon `ScheduledExecutorService` to scan upcoming consultations, transition due-today reminders to `SENT`, and serve live bell alerts.

---

## 6. True 24×7 Hosting (Docker / Cloud Deployment)

To keep the Spring Boot + MySQL 8.0 application running **24×7** on any server or cloud platform (even when your PC is off):

- **Local / VPS with Docker Compose** (automatically imports `schema_and_seed.sql` + `schema_update.sql` and persists uploads):
  ```bash
  docker compose up --build -d
  ```
- **Render / Railway:** Push this repository to GitHub and deploy using [Dockerfile](Dockerfile) / [render.yaml](render.yaml). Provision a managed MySQL 8.0 database, import `schema_and_seed.sql` then `schema_update.sql`, and set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`.

