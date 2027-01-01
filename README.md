# Zerotick

**A live online auction for damaged cars, built so that two people can never win the same one.**

[![CI](https://github.com/RoToN4iK/Zerotick/actions/workflows/ci.yml/badge.svg)](https://github.com/RoToN4iK/Zerotick/actions/workflows/ci.yml)

![A buyer is outbid three times, bids back, survives the last chance and wins a car](docs/bidding.webp)

Cars go under the hammer one after another in *lanes*. Every bid restarts a 15-second countdown. When it runs out, there
are 7 more seconds of *last chance*, and only then is the car sold.

The interesting part is what happens when many people bid at the same moment: nobody may win twice, spend money they do
not have, or lose a bid because the server restarted.

> **Status:** the auction backend works, and so do the catalog, lot and live pages. Pages for sellers and admins are
> next. All money is fake.

## What it does

- **Live lanes.** A lane opens its lots by itself, sells them on a timer and moves on. An admin can pause and resume it.
- **One-click bidding.** The button already has the next price on it. The ring shows the time left and whether you are
  leading or outbid.
- **Max bids.** Tell the system "up to €1,000" and it bids for you, before the auction or during it.
- **Buying power.** A deposit lets you bid up to ten times its size. The price of every lot you lead is reserved until
  you are outbid or you pay.
- **Reserve price.** If the bidding stops below it, the seller has 24 hours to accept the offer. No answer means no
  sale, and the money is released.
- **Live updates.** Every bid is pushed over WebSocket. A page that lost its connection notices it, reconnects and
  catches up. Bidders are shown to each other as `Bidder #A7F21C`.
- **VIN decoding.** A car's details can be filled in from its VIN using the public NHTSA database.
- **Three roles.** Buyers bid, sellers list cars, admins run yards and lanes.

<table>
  <tr>
    <td width="50%">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/catalog-dark.png">
  <img alt="Catalog with filters by make, damage and price" src="docs/catalog-light.png">
</picture>
    </td>
    <td width="50%">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/lot-dark.png">
  <img alt="A lot that the buyer has won, ready to be paid" src="docs/lot-light.png">
</picture>
    </td>
  </tr>
</table>

### Max bids by example

Anna sets a maximum of €1,000 and leads at the starting price of €500.

| Boris bids | What happens                           | Price  | Leader |
|------------|----------------------------------------|--------|--------|
| €600       | Anna's max bid answers at once         | €625   | Anna   |
| €1,100     | Above Anna's maximum, so she is outbid | €1,100 | Boris  |

Nobody ever sees Anna's maximum, not even in an error message.

## How a live bid works

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/how-a-bid-works-dark.svg">
  <img alt="Bids and timer ticks wait in one queue per lane. The engine takes them one at a time, commits to PostgreSQL and then tells everyone over WebSocket" src="docs/how-a-bid-works-light.svg">
</picture>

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

### What it does not do

- **Run on several servers.** Lane engines live in the memory of one process, so the backend is a single instance.
- **Take real money.** Deposits and payments are entries in a ledger, there is no payment provider behind them.

## Tech stack

|           |                                                                                  |
|-----------|----------------------------------------------------------------------------------|
| Backend   | Java 25, Spring Boot 4 (Web MVC, Data JPA, Security, WebSocket), Flyway          |
| Front end | Angular 22 with signals, TypeScript, Bootstrap 5                                 |
| Data      | PostgreSQL 18; Redis 8 is connected and will be used for caching and rate limits |
| Tests     | JUnit, Testcontainers, Mockito, Vitest                                           |
| Delivery  | GitHub Actions, multi-platform Docker images on GHCR, nginx                      |

## Run it

You only need Docker. The images are built by CI for amd64 and arm64 after every green run on `main`.

```bash
git clone https://github.com/RoToN4iK/Zerotick.git && cd Zerotick/deploy
cp .env.example .env
echo "JWT_SECRET=$(openssl rand -hex 32)" >> .env
docker compose up -d
```

Open <http://localhost:8088>. For an admin account, set `ADMIN_PASSWORD` in `.env` and run the last command again. A
fresh database has no cars yet; ready-made demo data is on the roadmap.

## Develop

You need Java 25, Node.js 26 and Docker.

```bash
# PostgreSQL and Redis, from the root of the repository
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

There are more than 250 tests on the backend and 240 on the front end. Integration tests use real PostgreSQL and Redis
containers and cover, among other things:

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
deploy         Docker Compose: the whole project, or only the databases for development
docs           images for this page
```

## Roadmap

- [x] Accounts, wallets, cars, lots and catalog
- [x] Live lane engine with recovery after a restart
- [x] Max bids, buying power, sale approval and payment
- [x] Live bidding in the browser: one-click bids, last chance, buying power
- [ ] Seller and admin pages, notifications, my bids
- [ ] Redis: rate limits, idempotent bids, caching
- [x] Car photos in Cloudflare R2
- [ ] Load tests and monitoring
- [ ] Public demo with bots

**License:** [MIT](LICENSE). Car photos are not covered by it, see [CREDITS.md](CREDITS.md).
