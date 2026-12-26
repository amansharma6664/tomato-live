# Tomato Live
Order dispatch and live tracking backend. Java 17, Spring Boot, one deployable.

**Live URL:** _add after deployment_ · **API docs:** `/docs`

## Run
Open in VS Code (Java Extension Pack) and press F5, or `mvn spring-boot:run`.
Tests: `mvn test`. Load test: `java scripts/Simulator.java <url> 300 100`.

## Modules
| Package | Responsibility |
|---|---|
| auth, security | JWT, roles, admin seed |
| order | State machine, idempotent creation |
| payment | Signed webhook, replay protection |
| location | In-memory grid index, offline after 60s |
| dispatch | Queue worker, 30s offers, safe accept |
| tracking | SSE and ETA |
| support | AI answers through tool calls, delay reasons |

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
| Variable | Use |
|---|---|
| JWT_SECRET | 32+ random characters (set in deployment) |
| EVAL_ENABLED | `true` enables `/api/eval/actors` |
| PAYMENT_WEBHOOK_SECRET | `whsec_aiopen_r2_test` for evaluation |
| LLM_API_KEY | Groq or other OpenAI-compatible key; without it answers are rule based |
| LLM_BASE_URL, LLM_MODEL | Optional |
| DB_URL, DB_USER, DB_PASSWORD | Postgres; default is a local H2 file |
| ADMIN_EMAIL, ADMIN_PASSWORD | Creates the admin |

## Limitations
- Run a single instance: rider locations, the dispatch queue and SSE clients are in memory. Redis would be next.
- ETA is straight-line distance with a road factor, not routing.
- There is no menu service, so item prices come from the request.
- Riders can carry 2 orders, but route-based batching is not implemented.
