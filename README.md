# Tomato Live

Order dispatch and live tracking backend. Java 17, Spring Boot, one deployable.

**Live URL:** https://tomato-live-0w6u.onrender.com · **API docs:** https://tomato-live-0w6u.onrender.com/docs

Free hosting sleeps when idle, so the first request can take about a minute. Architecture: [ARCHITECTURE.md](ARCHITECTURE.md).

## Setup

Needs JDK 17. Copy `.env.example` to `.env` and fill it in.

## Run

Open in VS Code (Java Extension Pack) and press F5, or `mvn spring-boot:run`.
Tests: `mvn test`. Load test: `java scripts/Simulator.java <url> 300 100`.

## Modules

| Package        | Responsibility                               |
| -------------- | -------------------------------------------- |
| auth, security | JWT, roles, admin seed                       |
| order          | State machine, idempotent creation           |
| payment        | Signed webhook, replay protection            |
| location       | In-memory grid index, offline after 60s      |
| dispatch       | Queue worker, 30s offers, safe accept        |
| tracking       | SSE and ETA                                  |
| support        | AI answers through tool calls, delay reasons |

## Order flow

PLACED → ACCEPTED (after payment) → READY → PICKED_UP → DELIVERED.
Cancel: customer while PLACED, restaurant until ACCEPTED, admin until READY.

## Order request

`POST /api/orders` with `Idempotency-Key`:

    {"restaurant_id": 1, "items": [{"name": "Thali", "qty": 1, "price": 200}],
     "delivery": {"lat": 23.69, "lng": 86.98}}

## Tracking channel (SSE)

`GET /api/orders/{id}/track` with `Authorization: Bearer <token>`.
Events `status` and `location`, data: `{order_id, status, rider_id, rider: {lat, lng}, eta_seconds}`.
The stream closes when the order is delivered or cancelled.

## Design notes

- **No double assignment:** one conditional update claims the order only while it has no rider.
- **Capacity:** the rider row is locked during accept, then active orders are counted.
- **Late accept:** the offer update requires `expiresAt > now`, otherwise 409.
- **Location writes:** memory only, no database write per ping.

## Environment

| Variable                     | Use                                                                    |
| ---------------------------- | ---------------------------------------------------------------------- |
| JWT_SECRET                   | 32+ random characters (set in deployment)                              |
| EVAL_ENABLED                 | `true` enables `/api/eval/actors`                                  |
| PAYMENT_WEBHOOK_SECRET       | `whsec_aiopen_r2_test` for evaluation                                |
| LLM_API_KEY                  | Groq or other OpenAI-compatible key; without it answers are rule based |
| LLM_BASE_URL, LLM_MODEL      | Optional                                                               |
| DB_URL, DB_USER, DB_PASSWORD | Postgres; default is a local H2 file                                   |
| ADMIN_EMAIL, ADMIN_PASSWORD  | Creates an admin                                                       |
| DEMO_LOGINS                  | `true` creates the test logins below                                 |

## Limitations

- Run a single instance: rider locations, the dispatch queue and SSE clients are in memory. Redis would be next.
- ETA is straight-line distance with a road factor, not routing.
- There is no menu service, so item prices come from the request.
- Batching covers orders from the same restaurant only.
- Surge is a simple waiting-orders against riders-in-range rule, with no pricing.

## Batching and surge

- A rider already collecting from the same restaurant gets the next order if the drops are within 2 km.
- When waiting orders outnumber riders in range, the radius grows 1.6x and the batching distance becomes 3.5 km.
- `GET /api/riders/{id}/route` returns the stop order. `GET /api/dispatch/stats` (admin) shows batched and surge offers.

## Test logins (demo only)

`POST /api/auth/login`

| Role       | Email                | Password     |
| ---------- | -------------------- | ------------ |
| Customer   | customer@demo.test   | DemoPass123  |
| Restaurant | restaurant@demo.test | DemoPass123  |
| Rider      | rider@demo.test      | DemoPass123  |
| Admin      | admin@demo.test      | DemoAdmin123 |

## Feature status

| Item                                                   | Status                                     |
| ------------------------------------------------------ | ------------------------------------------ |
| M1 to M7                                               | Done                                       |
| Support tools                                          | `get_order_status`, `get_delay_reason` |
| G1 race tests, G2 simulator                            | Done                                       |
| Bonus: batching, surge-aware assignment, rate limiting | Done                                       |

## Load test (300 orders, 100 riders)

| Where                                           | Delivered | Double assignments | Capacity violations |
| ----------------------------------------------- | --------- | ------------------ | ------------------- |
| Local (before the batching change)              | 300/300   | 0                  | 0                   |
| Render free tier (current code, 5 minute limit) | 219/300   | 0                  | 0                   |

On the free tier, throughput is limited and assignment lags under full load.

## AI usage log

| Area                         | AI (Claude)                     | Me                                      |
| ---------------------------- | ------------------------------- | --------------------------------------- |
| Code, tests, simulator, docs | Generated in chat, part by part | Added to the repo and committed         |
| Deployment                   | Dockerfile and steps            | Set up Render and environment variables |
| Verification                 | Did not compile the Java code   | Ran the app and the load tests          |
