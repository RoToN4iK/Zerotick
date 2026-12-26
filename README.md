# Zerotick

[![CI](https://github.com/RoToN4iK/Zerotick/actions/workflows/ci.yml/badge.svg)](https://github.com/RoToN4iK/Zerotick/actions/workflows/ci.yml)

An online auction for damaged cars with live bidding. Lots go under the hammer one after another in *lanes*, each lot
opens for 20 seconds, and a late bid keeps it open for at least 10 more.

The interesting part is what happens when many people bid at the same moment: nobody may win twice, spend money they do
not have, or lose a bid because the server restarted.

> **Status:** the auction backend works and is covered by tests. The Angular front end is in progress. All money is
> fake.

## What it does

- **Live lanes.** A lane opens its lots by itself, closes them on a timer and moves on. An admin can pause and resume
  it.
- **Max bids.** Tell the system "up to €1,000" and it bids for you, before the auction or during it.
- **Buying power.** A deposit lets you bid up to ten times its size. The price of every lot you lead is reserved until
  you are outbid or you pay.
- **Reserve price.** If the bidding stops below it, the seller has 24 hours to accept the offer. No answer means no
  sale, and the money is released.
- **Live updates.** Every bid is pushed over WebSocket. Bidders are shown to each other as `Bidder #A7F2`.
- **VIN decoding.** A car's details can be filled in from its VIN using the public NHTSA database.
- **Three roles.** Buyers bid, sellers list cars, admins run yards and lanes.

### Max bids by example

Anna sets a maximum of €1,000 and leads at the starting price of €500.

| Boris bids | What happens                           | Price  | Leader |
|------------|----------------------------------------|--------|--------|
| €600       | Anna's max bid answers at once         | €625   | Anna   |
| €1,100     | Above Anna's maximum, so she is outbid | €1,100 | Boris  |

Nobody ever sees Anna's maximum, not even in an error message.

## How a live bid works

```mermaid
flowchart LR
    A[Bidders] -->|HTTP| G[Lane gateway]
    T[Timer] --> Q
    G --> Q[Lane queue]
    Q --> E[Lane engine<br/>one virtual thread]
    E -->|one transaction| P[(PostgreSQL)]
    E -->|after commit| W[WebSocket topic]
    W --> A
```

Each running lane has one queue and one virtual thread. Bids, timer ticks and pauses all go through that queue, so
within a lane they are handled strictly one by one and "who was first" always has one answer.

### Design decisions

- **PostgreSQL is the source of truth.** The engine keeps only the current lot in memory. A bid is confirmed after its
  transaction commits. After a crash the lane reads the database and continues the same lot with the same bid and leader
  and a fresh timer.
- **Buying power is checked across lanes.** One person can bid in several lanes at once. The wallets involved are locked
  in the order of user id, so two lanes cannot deadlock or spend the same money twice.
- **The max bid rules are a pure function.** `ProxyResolver` takes the state of the auction and returns the new price,
  leader and history. It knows nothing about the database, so it can be tested against 2,000 random auctions in
  milliseconds.
- **Every change of a wallet is written to a ledger.** After each auction test the reserved amounts must match both the
  ledger and the lots being led.
- **An unclear result is reported as unclear.** If the engine does not answer in time, the client gets `RESULT_UNKNOWN`
  and is told to reload, instead of a guess.

**Known limit:** lane engines live in the memory of one process, so the backend runs as a single instance.

## Tech stack

|           |                                                                                  |
|-----------|----------------------------------------------------------------------------------|
| Backend   | Java 25, Spring Boot 4 (Web MVC, Data JPA, Security, WebSocket), Flyway          |
| Front end | Angular 22 with signals, TypeScript, Bootstrap 5                                 |
| Data      | PostgreSQL 18; Redis 8 is connected and will be used for caching and rate limits |
| Tests     | JUnit, Testcontainers, Mockito, Vitest                                           |
| CI        | GitHub Actions                                                                   |

## Run it locally

You need Java 25, Node.js 26 and Docker.

```bash
# PostgreSQL and Redis
cp deploy/.env.example deploy/.env
docker compose -f deploy/compose.dev.yml up -d

# Backend on http://localhost:8080
cd backend
SPRING_PROFILES_ACTIVE=dev ./gradlew bootRun
```

```bash
# Front end on http://localhost:4200, in a second terminal
cd frontend
npm ci
npm start
```

With the `dev` profile the API can be explored at <http://localhost:8080/swagger-ui.html>. The admin account for local
use is in [`application-dev.yml`](backend/src/main/resources/application-dev.yml).

## Tests

```bash
cd backend && ./gradlew test                 # needs Docker
cd frontend && npm test -- --watch=false
```

The backend has more than 250 tests. Integration tests use real PostgreSQL and Redis containers and cover, among other
things:

- fifty bidders on one lot at the same time;
- the same people bidding in two lanes on one deposit;
- a restart in the middle of a lot;
- the seller approving a sale at the very moment its deadline passes;
- a double click on "Pay".

## Project layout

```text
backend/src/main/java/me/roton/zerotick
├── auth       registration, login, JWT access and refresh tokens
├── bidding    bid steps, max bids, ProxyResolver
├── lane       lanes, the live engine, WebSocket messages
├── lot        lots, catalog, approval, payment
├── vehicle    cars added by sellers
├── vin        VIN validation and decoding
├── wallet     deposits, buying power, ledger
└── yard       the places where cars are stored
frontend       Angular app
deploy         Docker Compose for local development
```

## Roadmap

- [x] Accounts, wallets, cars, lots and catalog
- [x] Live lane engine with recovery after a restart
- [x] Max bids, buying power, sale approval and payment
- [ ] Angular front end, notifications
- [ ] Redis: rate limits, idempotent bids, caching
- [ ] Car photos in Cloudflare R2
- [ ] Load tests and monitoring
- [ ] Public demo with bots
