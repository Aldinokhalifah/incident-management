# Rancangan Autentikasi — Incident Management

> Status: **Draft / menunggu review**
> Stack: Spring Boot 4.1.1, Java 21, Maven, PostgreSQL, Spring Security (sudah ada di `pom.xml`)

---

## 1. Latar Belakang & Tujuan

Saat ini seluruh endpoint (`/api/projects`) terbuka karena `SecurityConfig` memakai `anyRequest().permitAll()` dan CSRF dimatikan. Belum ada konsep user, role, maupun audit "siapa yang mengubah data".

Tujuan penambahan autentikasi:

- Hanya user terdaftar yang dapat mengakses API.
- Pemisahan hak akses antara user biasa, admin, dan super admin.
- Menjadi fondasi audit trail (`created_by` / `updated_by`) pada Project, Service, dan Incident.
- Menyiapkan jalan menuju multi-tenant di masa depan (belum diimplementasikan di tahap ini).

---

## 2. Ringkasan Pendekatan

| Aspek | Keputusan |
| --- | --- |
| Mekanisme | JWT Bearer token (stateless) |
| Penyimpanan token | Access token di client, refresh token di database (bisa di-revoke) |
| Password | BCrypt (`BCryptPasswordEncoder`) |
| Otorisasi | Role-based, via `@PreAuthorize` + `GrantedAuthority` |
| Library JWT | `io.jsonwebtoken:jjwt` (api + impl + jackson) |
| Migrasi DB | Flyway (belum ada di project, perlu ditambahkan) |
| Session | `SessionCreationPolicy.STATELESS` |

---

## 3. Alur End-to-End

### 3.1 Register (publik)

1. Client `POST /api/auth/register` dengan `username`, `email`, `password`, `confirmPassword`.
2. Server memvalidasi input, mengecek duplikasi `username`/`email`.
3. Password di-hash dengan BCrypt, role default `USER`.
4. Response memakai format `ApiResponse` yang sudah ada (`success`, `message`, `data`).

### 3.2 Login (publik)

1. Client `POST /api/auth/login` dengan `username` + `password`.
2. Server membandingkan hash password.
3. Jika valid:
   - Generate **access token** (default 1 jam).
   - Generate **refresh token** (default 7 hari) dan simpan ke tabel `refresh_tokens`.
4. Response:

```json
{
  "success": true,
  "message": "Login berhasil",
  "data": {
    "accessToken": "eyJ...",
    "refreshToken": "abc...",
    "tokenType": "Bearer",
    "expiresIn": 3600,
    "userId": "uuid",
    "username": "aldino",
    "email": "aldino@example.com",
    "roles": ["USER"]
  }
}
```

### 3.3 Request Terautentikasi

Client mengirim header:

```
Authorization: Bearer <access_token>
```

`JwtAuthenticationFilter` memvalidasi token, membangun `UserPrincipal`, lalu mengisi `SecurityContext`. Token tidak valid / kedaluwarsa → `401 Unauthorized`.

### 3.4 Refresh

1. Client `POST /api/auth/refresh` dengan `refreshToken`.
2. Server mencari token di database, memastikan belum `revoked` dan belum `expiresAt`.
3. Jika valid: terbitkan access token baru (opsional: rotasi refresh token).
4. Jika tidak valid: `401`, user harus login ulang.

### 3.5 Logout

`POST /api/auth/logout` menandai refresh token `revoked = true`. Access token yang masih hidup akan kedaluwarsa sendiri (tanpa blacklist), kecuali nanti dibutuhkan revoke instan.

---

## 4. Data Model

### 4.1 Entity `User`

Package: `com.example.incident_management.auth.model`

```java
@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(nullable = false, length = 100)
    private String password; // BCrypt hash

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
```

### 4.2 Enum `Role`

```java
public enum Role {
    USER,
    ADMIN,
    SUPER_ADMIN
}
```

> Catatan: satu role per user untuk tahap ini. Jika nanti butuh multi-role, ubah menjadi relasi `user_roles`.

### 4.3 Entity `RefreshToken`

```java
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String token;

    @Column(nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private boolean revoked;
}
```

### 4.4 Skema SQL (Flyway)

```sql
CREATE TABLE users (
    id            UUID PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    email         VARCHAR(100) NOT NULL UNIQUE,
    password      VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMP    NOT NULL,
    updated_at    TIMESTAMP    NOT NULL
);

CREATE TABLE refresh_tokens (
    id          UUID PRIMARY KEY,
    token       VARCHAR(100) NOT NULL UNIQUE,
    user_id     UUID         NOT NULL,
    created_at  TIMESTAMP    NOT NULL,
    expires_at  TIMESTAMP    NOT NULL,
    revoked     BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_refresh_token_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_refresh_tokens_user    ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_revoked ON refresh_tokens(revoked);
```

---

## 5. Daftar Endpoint

### 5.1 Auth (publik kecuali `/me`, `/refresh`, `/logout`)

| Method | Path | Akses |
| --- | --- | --- |
| POST | `/api/auth/register` | Publik |
| POST | `/api/auth/login` | Publik |
| GET | `/api/auth/me` | Terautentikasi |
| POST | `/api/auth/refresh` | Terautentikasi (refresh token) |
| POST | `/api/auth/logout` | Terautentikasi |

### 5.2 Project

| Method | Path | Role |
| --- | --- | --- |
| GET | `/api/projects` | USER |
| POST | `/api/projects` | USER |
| GET | `/api/projects/{id}` | USER |
| PUT | `/api/projects/{id}` | USER |
| DELETE | `/api/projects/{id}` | ADMIN |
| GET | `/api/projects/{id}/services` | USER |
| POST | `/api/projects/{id}/services` | USER |

### 5.3 Service

| Method | Path | Role |
| --- | --- | --- |
| GET | `/api/services` | USER |
| POST | `/api/services` | USER |
| GET | `/api/services/{id}` | USER |
| PUT | `/api/services/{id}` | USER |
| DELETE | `/api/services/{id}` | ADMIN |

### 5.4 Incident

| Method | Path | Role |
| --- | --- | --- |
| GET | `/api/incidents` | USER |
| POST | `/api/incidents` | USER |
| GET | `/api/incidents/{id}` | USER |
| PUT | `/api/incidents/{id}` | USER |
| DELETE | `/api/incidents/{id}` | ADMIN |

> Endpoint Service & Incident belum ada controller-nya saat ini; role di tabel ini berlaku saat modul tersebut dibuat.

---

## 6. Struktur Package Baru

```
src/main/java/com/example/incident_management/
├── auth/                                  # BARU
│   ├── controller/
│   │   └── AuthController.java
│   ├── dto/
│   │   ├── LoginRequest.java
│   │   ├── RegisterRequest.java
│   │   ├── AuthResponse.java
│   │   └── RefreshTokenRequest.java
│   ├── filter/
│   │   └── JwtAuthenticationFilter.java
│   ├── model/
│   │   ├── User.java
│   │   ├── Role.java
│   │   └── RefreshToken.java
│   ├── repository/
│   │   ├── UserRepository.java
│   │   └── RefreshTokenRepository.java
│   ├── security/
│   │   ├── SecurityConfig.java
│   │   ├── JwtUtil.java
│   │   ├── UserPrincipal.java
│   │   └── RestAuthenticationEntryPoint.java
│   └── service/
│       ├── AuthService.java
│       └── TokenService.java
├── common/                                # BARU (opsional, refactor)
│   ├── dto/
│   │   └── ApiResponse.java               # dipindah dari project/dto
│   └── exception/
│       ├── GlobalExceptionHandler.java
│       └── ResourceNotFoundException.java
├── config/
│   └── SecurityConfig.java                # lama, akan digantikan auth/security
├── incident/ ...
├── project/ ...
└── service/ ...
```

### 6.1 Tanggung Jawab Tiap Komponen

| Komponen | Tanggung jawab |
| --- | --- |
| `JwtUtil` | Generate & parse access/refresh token, ambil `sub` (userId), `username`, `role` |
| `TokenService` | Simpan/rotasi/revoke refresh token, cek masa berlaku |
| `AuthService` | Register, login, refresh, logout, ambil profil user |
| `JwtAuthenticationFilter` | Baca header Bearer, validasi, isi `SecurityContext` |
| `UserPrincipal` | Implementasi `UserDetails`; bawa `userId`, `username`, `role`, authorities |
| `RestAuthenticationEntryPoint` | Response JSON 401 seragam |
| `SecurityConfig` | Rule endpoint, stateless session, daftarkan filter |
| `GlobalExceptionHandler` | Ubah exception jadi `ApiResponse` yang konsisten |

### 6.2 Catatan Penting

- `AuthenticationManager` bisa memakai `DaoAuthenticationProvider` + `UserDetailsService` yang membaca `UserRepository`.
- Jangan simpan token di `SecurityContext` mentah; cukup `UserPrincipal` + authorities.
- Hindari bentrok nama dengan package `service` yang sudah ada (`Service` entity vs `org.springframework.stereotype.Service`). Pertimbangkan menambahkan `@Service` secara fully-qualified jika perlu.

---

## 7. Dependency Baru (`pom.xml`)

```xml
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.12.3</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.12.3</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.12.3</version>
    <scope>runtime</scope>
</dependency>
```

Untuk migrasi (opsional tapi direkomendasikan):

```xml
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-database-postgresql</artifactId>
</dependency>
```

---

## 8. Konfigurasi

`application.properties`:

```properties
# JWT
jwt.secret=${JWT_SECRET:change-me-in-production-min-32-chars}
jwt.access-token-validity-ms=3600000     # 1 jam
jwt.refresh-token-validity-ms=604800000   # 7 hari

# CORS
cors.allowed-origins=${CORS_ORIGINS:http://localhost:3000}
```

Catatan:

- `jwt.secret` wajib diisi dari environment variable di produksi (minimal 32 byte untuk HS256).
- Jangan commit secret asli ke repository.
- Pertimbangkan profile `application-dev.properties` dan `application-prod.properties`.

---

## 9. Format Error (`ApiResponse`)

Contoh response gagal:

```json
{
  "success": false,
  "message": "Username atau password salah",
  "data": null
}
```

Pemetaan exception:

| Exception | HTTP | Pesan |
| --- | --- | --- |
| `BadCredentialsException` | 401 | Username atau password salah |
| `JwtException` / token expired | 401 | Token tidak valid atau kedaluwarsa |
| `AccessDeniedException` | 403 | Anda tidak memiliki izin untuk aksi ini |
| `MethodArgumentNotValidException` | 400 | Request tidak valid (+ detail per field) |
| `ResourceNotFoundException` | 404 | Data tidak ditemukan |
| `RuntimeException` lain | 500 | Terjadi kesalahan pada server |

---

## 10. Perubahan pada Kode yang Sudah Ada

1. **Hapus / ganti** `config/SecurityConfig.java` lama (`anyRequest().permitAll()`).
2. **Refactor** `project/dto/ApiResponse.java` → `common/dto/ApiResponse.java`, update import di `ProjectController` dan handler baru.
3. **Ganti** `RuntimeException("Project tidak ditemukan!")` di `ProjectService` menjadi `ResourceNotFoundException`.
4. **Tambahkan** `@PreAuthorize` pada method controller/service yang butuh role.
5. **Opsional**: tambah kolom `created_by` / `updated_by` (UUID) pada `Project`, `Service`, `Incident`.

---

## 11. Rencana Implementasi Bertahap

### Tahap A — Minimum Viable Auth

- [ ] Entity `User` + `Role` + `UserRepository`
- [ ] Flyway + migrasi tabel `users`
- [ ] `JwtUtil` (access token saja)
- [ ] Register & Login
- [ ] `JwtAuthenticationFilter` + `SecurityConfig` baru
- [ ] Proteksi `/api/**` (cukup terautentikasi, role belum detail)

### Tahap B — Full Auth

- [ ] Entity `RefreshToken` + repository + migrasi tabel
- [ ] Endpoint refresh & logout (revoke)
- [ ] `UserPrincipal` + `@PreAuthorize` per endpoint
- [ ] `AuthService` + `TokenService` dirapikan
- [ ] `GlobalExceptionHandler` + `ApiResponse` dipindah ke `common`

### Tahap C — Hardening (opsional)

- [ ] Audit columns (`created_by`, `updated_by`)
- [ ] Rate limiting login
- [ ] Rotasi refresh token & deteksi reuse
- [ ] Multi-tenant / scoping data per project owner
- [ ] Test integrasi (MockMvc) untuk auth & otorisasi

---

## 12. Risiko & Catatan

| Risiko | Mitigasi |
| --- | --- |
| Secret JWT hardcoded | Gunakan env var / secret manager |
| Refresh token bocor | Simpan hash atau minimal jangan log token; dukung revoke |
| Token tidak bisa dicabut sebelum expired | Access token pendek + refresh rotation |
| `ddl-auto=update` bertabrakan dengan Flyway | Set `spring.jpa.hibernate.ddl-auto=validate` setelah migrasi stabil |
| Nama package `service` bentrok dengan anotasi Spring | Hati-hati import; pertimbangkan rename ke `catalog`/`servicecatalog` |
| Kredensial DB hardcoded di properties | Pindahkan ke env var sebelum produksi |

---

## 13. Referensi File Terkait

- `src/main/java/com/example/incident_management/config/SecurityConfig.java`
- `src/main/java/com/example/incident_management/project/controller/ProjectController.java`
- `src/main/java/com/example/incident_management/project/service/ProjectService.java`
- `src/main/java/com/example/incident_management/project/dto/ApiResponse.java`
- `src/main/resources/application.properties`
- `pom.xml`
