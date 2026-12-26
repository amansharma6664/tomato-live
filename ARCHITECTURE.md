# Architecture

## Diagram
```mermaid
flowchart LR
  C[Customer] -->|REST| API[Order API]
  P[Payment provider] -->|signed webhook| API
  R[Rider] -->|ping every 5s| LOC[Location store, in memory grid]
  R -->|accept offer| D[Dispatch service]
  API --> DB[(Postgres)]
  API -->|order READY| Q[[In-process queue]]
  Q --> W[Dispatch worker]
  W --> LOC
  W -->|30s offer| DB
  D -->|conditional claim| DB
  DB --> T[SSE tracking]
  LOC --> T
  T --> C
  C --> S[AI support] -->|tool calls| DB
```

## Data model
| Table | Main columns |
|---|---|
| users | id, email, password_hash, role, capacity, lat, lng |
| orders | id, customer_id, restaurant_id, rider_id, status, total, paid, idempotency_key, version |
| order_items | order_id, name, qty, price |
| offers | id, order_id, rider_id, status, expires_at |
| payment_event | id (event id, primary key), order_id |

Unique `(customer_id, idempotency_key)` prevents duplicate orders.
Rider live positions are kept in memory, not in the database.

## Concurrency
- An order is claimed by one conditional update (`rider_id is null and status = READY`).
- The rider row is locked while accepting, so capacity is counted one accept at a time.
- An offer is accepted only while pending and unexpired.
- A sweeper re-queues unassigned READY orders every second, so a restart loses no work.

## Trade-offs
| Choice | Why | Cost |
|---|---|---|
| In-memory location grid | No extra service, no write per ping | Single instance; Redis GEO is the next step |
| In-process queue backed by DB state | Simple, restart safe | Not shared between instances |
| SSE instead of WebSocket | Updates only flow to the client | No client messages |
| Straight-line ETA | No maps dependency | Less accurate than routing |
| Rule-based delay reasons | Same facts give same label | Thresholds are fixed |
| Batch only same-restaurant orders | One pickup, predictable route | Misses cross-restaurant batches |
