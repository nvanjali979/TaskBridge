# TaskBridge — Architecture

> **Status:** v1.1 (2026-11-28). The MVP scope is approved: see [MVP scope](#mvp-scope-approved). Sections 2–14 describe the **target architecture**. Where the MVP is simpler, the MVP scope section takes precedence. Open items are listed in [§15](#15-decisions).

TaskBridge is a home services booking platform. It does not simply list tradespeople. It **matches and assigns** the most suitable available professional to each service request.

**Proposition:** *The right worker, for the right job, at the right time.*

## Contents

1. [Scope](#1-scope)
2. [Architecture style](#2-architecture-style)
3. [Technology stack](#3-technology-stack)
4. [Repository structure](#4-repository-structure)
5. [Modules](#5-modules)
6. [Data model](#6-data-model)
7. [Booking lifecycle](#7-booking-lifecycle)
8. [Assignment engine](#8-assignment-engine)
9. [Concurrency and consistency](#9-concurrency-and-consistency)
10. [Pricing](#10-pricing)
11. [Roles and user journeys](#11-roles-and-user-journeys)
12. [Security](#12-security)
13. [Testing strategy](#13-testing-strategy)
14. [Roadmap](#14-roadmap)
15. [Open decisions](#15-open-decisions)

---

## 1. Scope

### Supported services

| Code | Service | Notes |
|---|---|---|
| `BOILER` | Boiler (cv-ketel) maintenance | Requires a verified CO-safety certification (*to confirm: BRL 6000-25 scheme*) |
| `PLUMBING` | Plumbing | |
| `ELECTRICAL` | Electrical repairs | Qualification recommended (*to confirm: e.g. NEN 3140*) |
| `CLEANING_HOUSE` | House cleaning | |
| `CLEANING_GARDEN` | Garden cleaning | |
| `PAINTING` | Painting | |
| `APPLIANCE` | Appliance repair and servicing | |
| `PEST_CONTROL` | Pest control | |
| `FURNITURE_ASSEMBLY` | Furniture assembly | |

### MVP scope (approved)

The first release keeps the core stack and the assignment engine, and leaves out everything that isn't needed to show the main flow working from start to finish.

**Kept from the target architecture:** Spring Boot 4 + Java 21 + Maven; React + TypeScript + MUI as one app; PostgreSQL + Flyway + docker-compose; JWT login with three roles; the assignment engine (hard filters, weighted score, ranking); offers with accept/decline, timeout and moving on to the next candidate; the `worker_reservations` exclusion constraint against double-booking; GitHub Actions CI.

**Simplified or deferred for the MVP:**

| Target architecture | MVP |
|---|---|
| PostGIS `geography` + `ST_DWithin` | `latitude` / `longitude` columns; distance calculated in Java (Haversine). `btree_gist` is still used for the exclusion constraint |
| Spring Modulith boundary verification | Package-by-feature by convention only |
| Generated OpenAPI types in the frontend | Hand-written TypeScript types (Swagger UI still available) |
| MapStruct | Manual mapping in DTO records |
| Access + rotating refresh tokens | Access token only (24 h lifetime) |
| `strategy_profiles` table, admin strategy editor | Weights, offer timeout and max attempts in `application.yml` |
| Urgent broadcast mode | Urgent jobs use a shorter timeout and a distance-heavy weighting only |
| ShedLock | Plain `@Scheduled` sweeper (single instance) |
| Bayesian rating | Simple average; workers with fewer than 3 reviews get a neutral score |
| `time_off`, `notifications`, complaints | Not included; status is shown by polling |
| Separate `pricing_rules` table | Multipliers and BTW rate are columns on `service_categories` (one rule set per service) |
| `customer_profiles` + saved `addresses` | Not yet; each booking stores its verified address snapshot. Name and phone live on `users` |

**Booking rules implemented in step 2:**
- Customers choose a date and one of six 2-hour arrival windows (08:00–20:00, Dutch time). The 18:00 window is charged the out-of-hours rate.
- Standard jobs need the window to start at least 12 hours ahead; urgent jobs at least 1 hour ahead; at most 60 days ahead.
- The server re-verifies the address with PDOK and recalculates the price; client-side values are never trusted.
- `POST /api/bookings` requires an `Idempotency-Key` header, unique per customer. A repeat returns the original booking with `200`.
- Weekend and out-of-hours surcharges are not stacked; the higher one applies. The urgency surcharge does stack.

> **Feature switch:** automatic matching and job offers (steps 3–4 below) are switched on. They can be
> switched off with `taskbridge.assignment.enabled=false` in the backend and `FEATURES.jobOffers = false`
> in `frontend/src/config/features.ts`. Bookings then stay `REQUESTED` and workers only manage the
> services they offer.

**Matching rules implemented in step 3:**
- Matching runs synchronously right after the booking transaction commits (`BookingRequested` event). If it fails, the booking stays `REQUESTED`.
- A worker is eligible only if all of these hold:
  - the worker and their account are `ACTIVE`, and the profile has a base location;
  - they have the skill, plus a certification number where the service requires one;
  - their working hours that weekday cover the whole arrival window;
  - the job is within their travel radius (great-circle distance computed in SQL);
  - they have no overlapping reservation and are under their daily job limit;
  - they have not already been offered this booking.
- Availability (A) scores 100 if the whole job (window end + duration) fits in the worker's hours, otherwise 70. Rating (R) uses a Bayesian average with a prior of 4.0 stars weighted as 5 reviews.
- A reservation blocks `[arrival window start, window end + job duration + 30 min travel buffer)`. The `no_overlapping_jobs` exclusion constraint enforces it. If two bookings race for one worker, the loser moves on to the next candidate.
- Weights, offer timeouts (15 min standard, 2 min urgent) and the travel buffer are set in `taskbridge.assignment.*`. Offer expiry is recorded but only acted on from step 4.
- Workers see the postcode digits and city of a job, not the full address.

**Offer lifecycle implemented in step 4:**
- **Accept:** the offer becomes `ACCEPTED`, the reservation `CONFIRMED` and the booking `CONFIRMED` with `assigned_worker_id`. The worker then sees the full address and the customer's name and phone; the customer sees the professional's name and phone.
- **Decline or expiry:** the offer becomes `DECLINED`/`EXPIRED`, the reservation `RELEASED` and the booking returns to `MATCHING`. After commit (`OfferReleased` event), the engine offers it to the next candidate. A worker who has been offered a booking is never offered it again.
- **Expiry job:** `OfferExpirySweeper` runs every `sweep-interval-ms` (15 s). It expires each due offer in its own transaction with `FOR UPDATE SKIP LOCKED`, so it never blocks a worker who is accepting at that moment and is safe with several app instances. Accepting after `expires_at` is rejected with `409` even before the sweeper has run.
- **Attempt limit:** after `max-attempts` offers (5), or when no candidate is left, the booking becomes `UNASSIGNED`.
- **Customer cancels:** the open offer is `WITHDRAWN` and any `HELD`/`CONFIRMED` reservation is released, in the same transaction.
- **Lock order:** every flow locks the offer row before updating the booking row, so a simultaneous accept and cancel cannot deadlock; exactly one wins. This is tested with concurrent requests.
- **On the day:** the assigned worker moves the booking `CONFIRMED → IN_PROGRESS → COMPLETED` (`/api/worker/jobs/{id}/start|complete`). Other workers get `404`.
| AWS deployment | Local docker-compose only |

**MVP screens:**

| Role | Screens |
|---|---|
| Public | Login, Register |
| Customer | Home (service grid with "from €X" prices), booking form in 4 steps (details → date/time → address → review and price), My bookings, Booking detail (status timeline, assigned worker, cancel, rate) |
| Worker | Profile setup (skills, radius, weekly hours, max jobs per day), Job offers (countdown, accept/decline), My jobs (start/complete) |
| Admin | Workers (verify/suspend), Bookings (filter by status, unassigned queue), Services (prices and durations) |

The UI follows the usual home-services marketplace pattern with TaskBridge's own branding.

**MVP build order:**

| Step | Outcome |
|---|---|
| 1. Foundations + login | Project skeletons, docker-compose, Flyway, CI; customers and workers can register and log in |
| 2. Services + booking form | Browse the 9 services, see a price estimate, submit a booking |
| 3. Worker profile + matching | Workers set up profiles; new bookings are automatically offered to the best-matching worker |
| 4. Offers + status tracking | Accept/decline, timeout and reassignment; customers see the status change |
| 5. Admin + reviews | Verify workers, monitor bookings, rate completed jobs |

### Market: the Netherlands

| Concern | Decision |
|---|---|
| Currency | EUR, stored as `numeric(10,2)` |
| VAT (BTW) | Prices shown to consumers include BTW. The rate is configured per category (21% standard; some labour may qualify for 9%, *to confirm per service*) |
| Addresses | Dutch postcode (`1234 AB`) + house number + optional addition (e.g. `12-A`), from which street and city are looked up |
| Geocoding | PDOK Locatieserver (official Dutch government service, free, no API key) |
| Time zone | `Europe/Amsterdam`. Timestamps stored as `timestamptz` (UTC) |
| Privacy | GDPR (AVG): data minimisation, retention limits, right to erasure |
| Language | English first; UI strings externalised so Dutch can be added (*open decision*) |

### Core workflow

1. A customer selects a service.
2. They describe the work, choose a preferred date and arrival window, set the urgency and give the service location.
3. The assignment engine finds eligible workers (skills, availability, service area) and ranks them (skill, availability, distance, rating, workload).
4. The job is offered to the top candidate.
5. The worker accepts or declines. If they decline or don't respond in time, the job is offered to the next candidate.
6. The customer is told the booking status throughout.
7. The worker starts and completes the job, and the booking is closed and can be rated.

### MVP and later features

| In MVP | Later |
|---|---|
| Customer and worker registration | Payment gateway |
| Service category management | Live GPS tracking |
| Worker skills, availability and service areas | Customer–worker chat |
| Service requests with price estimates | Email/SMS notifications |
| Automatic assignment with reassignment | Real-time push (SSE/WebSockets) |
| Accept/decline, timeouts, urgent jobs | ML-based recommendations |
| Booking status tracking and reviews | |
| Admin dashboard | |

---

## 2. Architecture style

**A modular monolith:** one Spring Boot deployable with strictly separated modules, one PostgreSQL database and one React single-page app.

```
┌──────────────────────── React + TypeScript (single SPA) ─────────────────────────┐
│   /customer/*            /worker/*              /admin/*      (role-guarded routes) │
└───────────────────────────────────┬──────────────────────────────────────────────┘
                                    │ REST/JSON + JWT  (types generated from OpenAPI)
┌───────────────────────────────────▼──────────────────────────────────────────────┐
│ Spring Boot 4 (Java 21)    Security · Validation · Error handling · OpenAPI       │
│ ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌────────────┐ ┌──────────┐  │
│ │ identity │ │ catalogue│ │  worker  │ │ booking  │ │ assignment │ │  review  │  │
│ └──────────┘ └──────────┘ └──────────┘ └──────────┘ └────────────┘ └──────────┘  │
│ ┌──────────┐ ┌──────────────┐ ┌──────────┐                                       │
│ │ customer │ │ notification │ │  admin   │   Modules communicate through public  │
│ └──────────┘ └──────────────┘ └──────────┘   APIs and domain events only.         │
│ Scheduler: offer-timeout sweeper (ShedLock)                                       │
└───────────────────────────────────┬──────────────────────────────────────────────┘
                     ┌──────────────▼───────────────┐
                     │ PostgreSQL 17 + PostGIS       │  Flyway migrations
                     └───────────────────────────────┘
```

### Why this shape

- **Monolith, not microservices.** Assigning a worker safely means changing the booking, the offer and the worker's schedule in one atomic transaction. In a single database that is a local transaction. Across separate services it would need sagas and compensating actions, which is cost without benefit at this stage.
- **Module boundaries are enforced, not just intended.** Spring Modulith checks at test time that modules only use each other's public API packages. This keeps it possible to extract a module into its own service later.
- **Modules are connected by domain events.** Spring `ApplicationEvent`s published after commit decouple the modules. For example, `BookingCreated` triggers matching, and `OfferAccepted` triggers the booking status change and a notification. A transactional outbox can replace these later if events have to leave the process.

---

## 3. Technology stack

| Area | Technology | Rationale |
|---|---|---|
| Language/runtime | Java 21 | LTS; records for DTOs; virtual threads available |
| Framework | Spring Boot 4.x | Current major version; Spring Security 7, Hibernate 7; first-class security, data and testing support |
| Module boundaries | Spring Modulith | Verifies module dependencies in tests; event publication support |
| Persistence | Spring Data JPA / Hibernate | Hibernate is set to `ddl-auto=validate`; it never generates the schema |
| Migrations | Flyway | Versioned, reviewable SQL migrations |
| Database | PostgreSQL 17 + PostGIS + `btree_gist` | Index-backed geographic distance queries; exclusion constraints prevent double-booking |
| Geocoding | PDOK Locatieserver behind a `GeocodingPort` interface | Official Dutch address data, free, no key; can be swapped for another provider |
| Authentication | Spring Security, JWT access token + rotating refresh token | Stateless API; the refresh token is held in an httpOnly cookie |
| Mapping/validation | MapStruct, Jakarta Bean Validation | |
| API documentation | springdoc-openapi (Swagger UI) | The spec is also the source for generated frontend types |
| Scheduling | Spring `@Scheduled` + ShedLock | Offer timeouts; safe when more than one instance is running |
| Backend testing | JUnit 5, Mockito, AssertJ, Testcontainers (PostGIS), Spring Modulith tests | Integration and concurrency tests run against a real Postgres |
| Frontend | React 18, TypeScript, Vite | |
| Frontend libraries | React Router, TanStack Query, React Hook Form + Zod, MUI, Leaflet/OpenStreetMap | Server-state caching, typed forms, admin data grids, maps |
| Frontend testing | Vitest, React Testing Library, Playwright (end-to-end, later) | |
| Containers | Docker, docker-compose | Local Postgres/PostGIS and app |
| Build | Maven (with Maven Wrapper) | |
| CI/CD | GitHub Actions | The code is hosted on GitHub; no CI server to maintain |
| Cloud (later) | AWS ECS Fargate, RDS PostgreSQL, S3 + CloudFront | |

---

## 4. Repository structure

A monorepo with backend and frontend side by side. The backend is organised **by feature (module)**, not by technical layer.

```
TaskBridge/
├── backend/
│   └── src/
│       ├── main/java/nl/taskbridge/
│       │   ├── TaskBridgeApplication.java
│       │   ├── shared/          config, security (JWT filter), ProblemDetail error handling,
│       │   │                    base entity, Clock, geo utilities, idempotency support
│       │   ├── identity/        users, registration, login, refresh tokens
│       │   ├── customer/        customer profile, saved addresses
│       │   ├── worker/          profile, skills, working hours, time off, service area
│       │   ├── catalogue/       service categories, pricing rules, price estimator
│       │   ├── booking/         service requests, lifecycle state machine, status history
│       │   ├── assignment/      candidate search, scoring, strategies, offers, reservations
│       │   ├── review/          ratings and worker rating aggregate
│       │   ├── notification/    in-app notifications (email/SMS adapters later)
│       │   └── admin/           reporting queries, rule configuration
│       ├── main/resources/
│       │   ├── application.yml, application-local.yml
│       │   └── db/migration/    V1__init.sql, V2__seed_categories.sql, …
│       └── test/java/nl/taskbridge/…
├── frontend/
│   └── src/
│       ├── app/                 router, providers, query client, auth context, route guards
│       ├── api/                 generated OpenAPI types + typed HTTP client
│       ├── features/            auth, booking, catalogue, availability, offers, reviews, admin-*
│       ├── pages/               customer/, worker/, admin/
│       ├── components/ui/       shared UI components
│       └── lib/                 formatting, dates, validation schemas
├── docs/                        architecture.md, adr/, diagrams
├── docker-compose.yml
└── .github/workflows/
```

### Layout inside each backend module

```
booking/
├── api/              REST controllers, request/response DTOs        (public)
├── application/      use-case services, event listeners             (public facade only)
├── domain/           entities, enums, state machine, domain policies
└── infrastructure/   JPA repositories, external adapters
```

Other modules may only call a module's public facade and listen to its events. They never use its repositories or entities directly.

### One SPA for all three roles

The customer, worker and admin portals share authentication, the API client and UI components, so they live in one app with role-guarded route trees. The admin area can be split into its own app later if needed.

---

## 5. Modules

| Module | Owns (tables) | Responsibilities |
|---|---|---|
| **identity** | `users`, `refresh_tokens` | Registration, login, password hashing, JWT issuing and refresh, roles, account status |
| **customer** | `customer_profiles`, `addresses` | Customer profile; saved addresses, geocoded once and stored as a point |
| **worker** | `worker_profiles`, `worker_skills`, `working_hours`, `time_off` | Professional profile, skills per category, weekly working hours, holidays, base location and travel radius, maximum daily jobs, verification status |
| **catalogue** | `service_categories`, `pricing_rules` | Service categories, default durations, base and hourly prices, required certifications, price estimation |
| **booking** | `bookings`, `booking_status_history` | Create requests (idempotent), validate slots, enforce the lifecycle state machine, cancel and reschedule, booking views for customers and workers |
| **assignment** | `assignment_offers`, `worker_reservations`, `strategy_profiles` | Candidate search, scoring and ranking, offering, accept/decline, timeouts, reassignment, urgent handling, double-booking protection |
| **review** | `reviews` | Ratings after completion; updates the worker's rating aggregate |
| **notification** | `notifications` | Listens to domain events and creates user notifications |
| **admin** | — (read models across modules) | Worker verification, category and strategy management, monitoring, reports |

### Key domain events

| Event | Published by | Consumed by |
|---|---|---|
| `BookingCreated` | booking | assignment (start matching), notification |
| `BookingCancelled` / `BookingRescheduled` | booking | assignment (withdraw the offer, release the reservation, re-match) |
| `OfferCreated` | assignment | notification (alert the worker) |
| `OfferAccepted` | assignment | booking (→ `CONFIRMED`), notification |
| `OfferDeclined` / `OfferExpired` | assignment | assignment (next candidate), notification |
| `AssignmentFailed` | assignment | booking (→ `UNASSIGNED`), notification (admin queue) |
| `BookingCompleted` | booking | review (enable rating), admin reports |
| `ReviewSubmitted` | review | worker (update rating aggregate) |

---

## 6. Data model

### Relationships

```
users 1──1 customer_profiles 1──* addresses
  │
  └──1 worker_profiles 1──* worker_skills *──1 service_categories 1──* pricing_rules
             │  1──* working_hours
             │  1──* time_off
             │  1──* worker_reservations *──1 bookings
             │  1──* assignment_offers   *──1 bookings
             │  1──* reviews             1──1 bookings
bookings *──1 customer_profiles
bookings *──1 service_categories
bookings *──0..1 worker_profiles   (assigned worker)
bookings *──1 strategy_profiles
bookings 1──* booking_status_history
```

### Entities

| Table | Key columns |
|---|---|
| `users` | `id uuid`, `email` (unique, lower-case), `password_hash`, `full_name`, `phone`, `role` (`CUSTOMER`/`WORKER`/`ADMIN`), `status`, `created_at`, `version` |
| `refresh_tokens` | `id`, `user_id`, `token_hash`, `expires_at`, `revoked_at` |
| `customer_profiles` | `user_id` (PK/FK), preferences (name and phone live on `users`, shared by all roles) |
| `addresses` | `id`, `customer_id`, `postcode`, `house_number`, `house_number_addition`, `street`, `city`, `location geography(Point)` |
| `worker_profiles` | `user_id` (PK/FK), `display_name`, `bio`, `base_location geography(Point)`, `max_travel_km`, `max_daily_jobs`, `status` (`PENDING_VERIFICATION`/`ACTIVE`/`SUSPENDED`), `rating_sum`, `rating_count`, `version` |
| `service_categories` | `id`, `code` (unique), `name`, `description`, `default_duration_min`, `callout_fee`, `hourly_rate`, `required_certification`, `active` |
| `pricing_rules` | `category_id`, `urgency_multiplier`, `out_of_hours_multiplier`, `weekend_multiplier`, `vat_rate` |
| `worker_skills` | PK(`worker_id`, `category_id`), `experience_level` (`JUNIOR`/`SKILLED`/`EXPERT`), `certification_ref`, `verified` |
| `working_hours` | `worker_id`, `day_of_week`, `start_time`, `end_time` |
| `time_off` | `worker_id`, `period tstzrange`, `reason` |
| `bookings` | `id`, `reference` (human-readable), `customer_id`, `category_id`, `description`, address snapshot + `location geography(Point)`, `requested_slot tstzrange`, `urgency` (`STANDARD`/`URGENT`), `status`, `estimated_price`, `final_price`, `assigned_worker_id`, `strategy_id`, `idempotency_key` (unique), `version` |
| `booking_status_history` | `booking_id`, `from_status`, `to_status`, `actor_id`, `reason`, `occurred_at` |
| `assignment_offers` | `id`, `booking_id`, `worker_id`, `attempt_no`, `status` (`OFFERED`/`ACCEPTED`/`DECLINED`/`EXPIRED`/`WITHDRAWN`), `score`, `score_breakdown jsonb`, `offered_at`, `expires_at`, `responded_at` |
| `worker_reservations` | `id`, `worker_id`, `booking_id`, `slot tstzrange` (job window + travel buffer), `status` (`HELD`/`CONFIRMED`/`RELEASED`) |
| `strategy_profiles` | `id`, `name`, `w_skill`, `w_availability`, `w_distance`, `w_rating`, `w_workload`, `offer_timeout_sec`, `max_attempts`, `broadcast_size`, `is_default` |
| `reviews` | `id`, `booking_id` (unique), `customer_id`, `worker_id`, `rating` (1–5), `comment`, `created_at` |
| `notifications` | `id`, `user_id`, `type`, `payload jsonb`, `created_at`, `read_at` |

### Modelling decisions

- **There is one `bookings` table.** A service request becomes a booking through its status, so no data is copied between "request" and "booking" tables.
- **Each booking keeps a copy of its address.** If a customer edits a saved address later, past jobs keep the address they were done at.
- **The worker's response is recorded on the offer, not the booking.** A worker declines an *offer*. The booking itself goes back to matching. Keeping two separate lifecycles gives a full audit trail of every assignment attempt.
- **Reservations are separate from offers.** A reservation represents time blocked in a worker's diary, and holds the database-level overlap guarantee (see §9).
- **Every offer stores the score breakdown behind it,** so each assignment can be explained to admins and, in part, to customers.
- **The rating aggregate is denormalised** (`rating_sum`, `rating_count`) onto the worker profile for fast scoring, and updated when a `ReviewSubmitted` event is handled.

---

## 7. Booking lifecycle

```
REQUESTED ─▶ MATCHING ─▶ OFFERED ─▶ CONFIRMED ─▶ IN_PROGRESS ─▶ COMPLETED
                ▲            │
                └────────────┘   decline / timeout → next candidate (attempt_no + 1)

MATCHING ─▶ UNASSIGNED     no candidates left or max attempts reached → admin queue
REQUESTED | MATCHING | OFFERED | CONFIRMED ─▶ CANCELLED
MATCHING | OFFERED ─▶ EXPIRED                 slot start passed before confirmation
UNASSIGNED ─▶ MATCHING | OFFERED              admin retries or assigns manually
```

| Status | Meaning |
|---|---|
| `REQUESTED` | Saved and validated; matching not yet started |
| `MATCHING` | The engine is searching for or ranking candidates |
| `OFFERED` | An offer is open for one (or, for urgent jobs, several) workers |
| `CONFIRMED` | A worker accepted; their reservation is confirmed |
| `IN_PROGRESS` | The worker has started the job |
| `COMPLETED` | Job finished; final price recorded; can be reviewed |
| `UNASSIGNED` | No suitable worker found; needs admin action |
| `CANCELLED` | Cancelled by the customer or an admin before work started |
| `EXPIRED` | The slot passed without confirmation |

The allowed transitions are defined in one place, a transition map on the `BookingStatus` enum. Any other transition is rejected with `409 Conflict`, and every change is written to `booking_status_history`.

**Rescheduling** (allowed before `IN_PROGRESS`) releases the current reservation, withdraws any open offer and sends the booking back to `MATCHING` with the new slot.

---

## 8. Assignment engine

The assignment engine is the platform's main differentiator.

### 8.1 Pipeline

```
BookingCreated
     │
     ▼
1. Candidate search (SQL hard filters)
     │
     ▼
2. Scoring (Java, per candidate, 0–100 per factor)
     │
     ▼
3. Ranking (strategy weights + tie-breakers)
     │
     ▼
4. Offer to top candidate (transaction: reservation HELD + offer OFFERED + booking OFFERED)
     │                    │
     │ reservation clash   │ success
     ▼                    ▼
   next candidate     5. Wait for response ──▶ accept  → CONFIRMED
                                           ──▶ decline → next candidate
                                           ──▶ timeout → next candidate
     no candidates left / max attempts ──▶ UNASSIGNED
```

### 8.2 Hard filters (eligibility)

A worker is a candidate only if **all** of the following are true. These checks are applied in one query using PostGIS and range operators:

- The worker's status is `ACTIVE`.
- They have a skill for the requested category, with a verified certification if the category requires one.
- The job location is within their travel radius: `ST_DWithin(base_location, :job_location, max_travel_km * 1000)`.
- The requested slot falls within their working hours for that day.
- The slot does not overlap any `time_off` period.
- The slot does not overlap any `HELD` or `CONFIRMED` reservation (including travel buffer).
- They have fewer than `max_daily_jobs` jobs that day.
- They have not already declined or let an offer for this booking expire.

### 8.3 Scoring

Every factor is normalised to 0–100.

| Factor | Symbol | Calculation |
|---|---|---|
| Skill match | S | Experience level: `JUNIOR` 60, `SKILLED` 80, `EXPERT` 100; +10 if verified (capped at 100) |
| Availability | A | 100 if the preferred slot is free; decreases if the job only fits elsewhere in the customer's flexibility window |
| Distance | D | `100 × (1 − distance / max_travel_km)` |
| Rating | R | Bayesian average scaled to 0–100: `(C·m + Σratings) / (C + n)`, where `m` is the platform mean and `C` a confidence constant (e.g. 5) |
| Workload | W | `100 × (1 − jobs_that_day / max_daily_jobs)` |

**Default ("best match") formula:**

```
Score = 0.35·S + 0.25·A + 0.20·D + 0.10·R + 0.10·W
```

The weights are **configurable business rules** stored in `strategy_profiles`, not fixed values.

The Bayesian rating stops a new worker with a single 5★ review from outranking an established worker with 4.8★ across hundreds of jobs.

### 8.4 Strategies

The engine uses the Strategy pattern. Each strategy is a weight profile, so admins can tune existing strategies or add new ones without code changes.

| Strategy | S | A | D | R | W |
|---|---|---|---|---|---|
| `BEST_MATCH` (default) | 0.35 | 0.25 | 0.20 | 0.10 | 0.10 |
| `NEAREST` | 0 | 0 | 1.0 | 0 | 0 |
| `HIGHEST_RATED` | 0 | 0 | 0 | 1.0 | 0 |
| `LEAST_BUSY` | 0 | 0 | 0 | 0 | 1.0 |
| `URGENT` | 0.20 | 0.30 | 0.40 | 0.05 | 0.05 |

If two candidates have the same score, the closer one wins; if still tied, the one with fewer jobs that day wins.

### 8.5 Explainability

Each offer stores its score breakdown, for example:

```json
{
  "strategy": "BEST_MATCH",
  "total": 87.4,
  "factors": { "skill": 90, "availability": 100, "distance": 76, "rating": 94, "workload": 67 },
  "facts": { "distanceKm": 3.2, "rating": 4.8, "ratingCount": 212, "jobsThatDay": 1 }
}
```

Admins can see why a worker was chosen, and the ranked candidate list can be shown when an admin assigns a job manually.

### 8.6 Offers, timeouts and reassignment

- **Sequential offering (default):** one worker at a time, with `expires_at = now + offer_timeout_sec`.
- **Timeout sweeper:** a scheduled job runs about every 15 seconds and selects offers past `expires_at` using `FOR UPDATE SKIP LOCKED`, so concurrent instances never process the same offer. Each expired offer becomes `EXPIRED`, its reservation is `RELEASED`, and matching continues.
- **Decline:** same as a timeout, but triggered straight away.
- **Max attempts:** when the strategy's `max_attempts` is reached or no candidates remain, the booking becomes `UNASSIGNED` and appears in the admin queue.

### 8.7 Urgent jobs

- They use the `URGENT` strategy (distance and availability weighted most heavily).
- They have a shorter offer timeout (e.g. 2 minutes vs 15 minutes for standard jobs).
- **Optional broadcast mode:** the job is offered to the top `broadcast_size` candidates at once, and the first to accept wins. The other offers are `WITHDRAWN` and their reservations released. The concurrency guarantees in §9 make "first accept wins" safe.

---

## 9. Concurrency and consistency

The main risk is double-booking: two customers' jobs assigned to the same worker for overlapping times. Protection is layered, and the final guarantee comes from the database.

### 9.1 Database exclusion constraint

```sql
CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE worker_reservations
  ADD CONSTRAINT no_overlapping_jobs
  EXCLUDE USING gist (worker_id WITH =, slot WITH &&)
  WHERE (status IN ('HELD', 'CONFIRMED'));
```

However transactions interleave, PostgreSQL rejects a second overlapping active reservation for the same worker. The engine catches the violation and moves on to the next candidate.

### 9.2 Optimistic locking

`bookings` and `worker_profiles` carry a `@Version` column. This prevents lost updates, for example a customer cancelling at the same moment a worker accepts. The losing request gets a `409 Conflict` and the client refreshes.

### 9.3 Idempotency

- `POST /api/bookings` requires an `Idempotency-Key` header, backed by a unique constraint on `bookings.idempotency_key`. A retried or double-clicked submit returns the original booking.
- Accepting or declining an offer that is no longer `OFFERED` returns `409` with the offer's current state. It is never applied twice.

### 9.4 Transaction boundaries

- **Making an offer:** insert the reservation (`HELD`), insert the offer (`OFFERED`) and update the booking (`OFFERED`) in one transaction.
- **Accepting:** reservation `HELD → CONFIRMED`, offer `OFFERED → ACCEPTED`, booking `OFFERED → CONFIRMED` in one transaction.
- **Side effects** (notifications) are triggered by events handled **after commit**, so nobody is notified about a change that was rolled back.

### 9.5 Verification

Testcontainers integration tests start N concurrent threads booking the same worker for overlapping slots, and assert that exactly one reservation succeeds.

---

## 10. Pricing

Customers see an estimate before they submit:

```
estimate = (callout_fee + hourly_rate × duration_hours)
           × urgency_multiplier
           × out_of_hours_multiplier   (or weekend_multiplier)
```

- Amounts are in EUR and shown **including BTW**. The BTW rate is stored per category, and the net amount and BTW are stored separately for reporting.
- It is shown as a range (±15%) to allow for variation on site.
- `estimated_price` is stored on the booking when it is created. The worker records `final_price` on completion.
- Rates and multipliers are admin-configurable per category.

---

## 11. Roles and user journeys

### Customer

1. Registers and browses the service categories, each showing a "from" price.
2. Selects a service, describes the job, chooses a date and arrival window, sets the urgency and enters a postcode or saved address.
3. Sees the live price estimate and submits. The booking shows **Finding a professional…**
4. Is updated as the status changes. Once a worker confirms, sees the worker's name and rating and the confirmed time. (The MVP uses polling; push updates come later.)
5. Can cancel or reschedule before work starts.
6. Rates the worker after completion.

### Worker

1. Registers and builds a profile: skills, certifications, base postcode, travel radius, weekly hours, time off and maximum daily jobs. Remains `PENDING_VERIFICATION` until an admin approves.
2. Receives offers showing a countdown, job details, distance and estimated earnings, and accepts or declines.
3. Marks the job **started** (`IN_PROGRESS`), then **completed** with the final price and notes (`COMPLETED`).
4. Views their schedule, job history, earnings and rating.

### Administrator

1. Verifies workers and certifications; suspends accounts.
2. Manages service categories and pricing rules.
3. Configures strategy profiles: weights, timeouts, max attempts and broadcast size.
4. Monitors live bookings and works the `UNASSIGNED` queue, assigning manually with the engine's ranked candidates and score breakdowns as guidance.
5. Handles cancellations and complaints.
6. Views reports: fill rate, time to assignment, acceptance rate, revenue per category and worker utilisation.

---

## 12. Security

- **Authentication:**
  - Short-lived JWT access tokens (about 15 minutes).
  - Rotating refresh tokens stored as hashes and sent in an httpOnly, Secure, SameSite cookie.
  - Passwords hashed with BCrypt (or Argon2).
- **Authorisation:**
  - Role-based route protection (`/api/admin/**` is admin only).
  - Ownership checks in services: customers see only their own bookings; workers see only their own offers and jobs.
- **Validation:** Bean Validation on every request DTO. Errors are returned as RFC 7807 `ProblemDetail` responses.
- **Data protection:**
  - Customer addresses are revealed to a worker only once the offer is `CONFIRMED`. Until then the worker sees the area and the distance.
- **Hardening (Phase 9):**
  - Rate limiting on authentication endpoints.
  - Restricted CORS.
  - Secrets supplied via environment variables (AWS Secrets Manager in cloud environments).

---

## 13. Testing strategy

| Level | Tooling | Focus |
|---|---|---|
| Unit | JUnit 5, Mockito, AssertJ | Scoring maths, strategy weights, state-machine transitions, price calculation |
| Module | Spring Modulith `@ApplicationModuleTest` | Each module in isolation; module boundary verification |
| Integration | Testcontainers (PostGIS) | Repository queries, the candidate search SQL, Flyway migrations, transactions |
| Concurrency | Testcontainers + parallel executors | Double-booking prevention, simultaneous accept/cancel, timeout sweeper |
| API | MockMvc / RestAssured | Security rules, validation, error responses |
| Frontend | Vitest, React Testing Library | Forms, route guards, query hooks |
| End-to-end (later) | Playwright | Full booking → assignment → completion journey |

---

## 14. Roadmap

Each phase ends with working, tested software merged through a pull request.

| Phase | Deliverable |
|---|---|
| **0. Foundations** | Backend and frontend skeletons, docker-compose (PostGIS), Flyway baseline, health endpoint, Swagger UI, CI pipeline, README, first ADR |
| **1. Identity** | Customer and worker registration and login, JWT + refresh, role guards, frontend auth pages |
| **2. Catalogue & pricing** | Seeded service categories, admin category management, price estimate endpoint, service browsing UI |
| **3. Worker supply** | Worker profile, skills, working hours, time off, service radius, geocoding, admin verification |
| **4. Booking request** | Idempotent booking creation, state machine and status history, "My bookings" |
| **5. Assignment engine v1** | Candidate search, scoring, strategies, reservation exclusion constraint, offer creation, score breakdown, concurrency tests |
| **6. Offer lifecycle** | Accept/decline, timeout sweeper, automatic reassignment, `UNASSIGNED` path, urgent jobs and broadcast mode |
| **7. Job execution & reviews** | Start/complete, final price, ratings, Bayesian rating aggregate |
| **8. Admin dashboard** | Live monitoring, strategy editor, manual assignment, reports |
| **9. Hardening & deployment** | Rate limiting, structured logging, metrics (Actuator/Micrometer), AWS deployment |
| **Later** | Payments (Stripe), email/SMS, SSE push updates, GPS tracking, chat, ML recommendations, transactional outbox |

---

## 15. Decisions

### Confirmed

| Decision | Choice |
|---|---|
| Target market | Netherlands (EUR, Dutch postcodes, PDOK geocoding, BTW-inclusive prices) |
| CI/CD platform | GitHub Actions |
| Backend build tool | Maven |
| Frontend UI kit | MUI |
| MVP scope | Approved 2026-11-28 (see [MVP scope](#mvp-scope-approved)) |

### Open

| # | Decision | Current default |
|---|---|---|
| 1 | Certifications required per service in the Netherlands | Boiler: CO-safety certification (BRL 6000-25), to verify |
| 2 | BTW rate per service | 21% unless a reduced rate is confirmed |
| 3 | UI language | English first, i18n-ready for Dutch |
| 4 | Real-time status updates | Polling in the MVP; SSE later |

Significant decisions will be recorded as Architecture Decision Records in `docs/adr/`.
