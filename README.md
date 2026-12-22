# Picksim: warehouse order-picking simulator

In a warehouse, people or robots walk to shelves and collect the items of each order. Picksim simulates a picking team and compares ways to plan their routes. It answers one question: **which strategy gets the most order lines picked per hour?**

## Result

In a 10-aisle warehouse with 10 pickers and 30 lines per order, the S-shape strategy gave **14.3% more throughput** than nearest-first, even though its pickers walked **2.5% further**. Pickers got in each other's way less.

10 pickers, 200 random order sets of 100 orders. Every strategy gets the same order sets. The range is a 95% confidence interval.

| Aisles | Lines per order | S-shape vs nearest-first | 2-opt vs nearest-first | Midpoint vs nearest-first | S-shape + 2-opt vs nearest-first |
|---|---|---|---|---|---|
| 10 | 5 | -4.3% (-4.6 to -4.0) | +2.8% (+2.5 to +3.1) | -2.0% (-2.3 to -1.6) | +2.3% (+1.9 to +2.6) |
| 10 | 15 | +2.0% (+1.6 to +2.3) | +2.1% (+1.8 to +2.5) | -3.6% (-4.0 to -3.2) | +1.7% (+1.4 to +2.1) |
| 10 | 30 | **+14.3%** (+13.8 to +14.7) | +0.8% (+0.5 to +1.1) | -5.3% (-5.7 to -4.9) | +2.5% (+2.1 to +2.9) |
| 5 | 30 | -4.4% (-5.2 to -3.6) | +1.2% (+0.8 to +1.6) | -9.6% (-10.5 to -8.8) | +1.1% (+0.6 to +1.6) |
| 20 | 30 | +2.6% (+2.4 to +2.9) | +3.5% (+3.2 to +3.7) | -0.4% (-0.7 to -0.1) | +2.8% (+2.5 to +3.0) |

No strategy wins everywhere. 2-opt gives a small gain in every case tested. S-shape gives a large gain in one situation and a loss in others. Midpoint never beat nearest-first here: it comes close with small orders and falls further behind as orders grow, when its routes get up to 11% longer (24% in the 5-aisle case).

**Why S-shape wins in the busy case:** S-shape + 2-opt visits the same stops as S-shape, but 2-opt reorders them to make the route shorter. Its routes were 6% shorter than S-shape's, yet the 14.3% gain fell to 2.5%, and pickers spent 29% of their time waiting instead of 19%. So the gain comes from every picker moving through the aisles in the same direction, not from walking less.

Run the experiment yourself (about 15 seconds, needs Java 21):

```
./mvnw -q -pl engine compile
java -cp engine/target/classes com.picksim.engine.experiment.StrategyExperiment
```

On Windows, use `.\mvnw.cmd` instead of `./mvnw`.

## How it works

| Module | Contents |
|---|---|
| `engine` | Plain Java, no framework. The warehouse model, the picking strategies, the simulation and the experiment. |
| `api` | Spring Boot REST API, PostgreSQL, security. It calls the engine. The engine does not know it exists. |

**Strategies** (all implement `PickingStrategy`):

- `NEAREST_FIRST`: always walk to the closest remaining stop. This is the baseline.
- `S_SHAPE`: go up one aisle and down the next, visiting each aisle once.
- `TWO_OPT`: start from nearest-first, then reverse parts of the route while that makes it shorter.
- `MIDPOINT`: take the front half of each aisle on the way out and the back half on the way back.
- `S_SHAPE_TWO_OPT`: start from S-shape, then improve the route with 2-opt.

**Simulation:** a discrete-event simulation, which means the clock jumps from one event to the next. An aisle fits one picker at a time, and others wait at its entrance. The same seed always gives the same result.

**Simplifications:** walking speed (1 m/s) and pick time (5 s per unit) are assumed values, not measurements. Pickers wait only for aisles, not in the cross-aisles or at the depot. Each picker carries one order at a time, and there is no limit on what they can carry.

## Run the API

You need Docker.

1. Copy `.env.example` to `.env` and choose your passwords.
2. Run `docker compose up --build`.
3. Create a warehouse, then compare the strategies:

```
curl -u admin:YOUR_ADMIN_PASSWORD -H "Content-Type: application/json" http://localhost:8080/api/warehouses \
  -d '{"name":"Demo","aisles":10,"baysPerAisle":30,"aisleSpacingMetres":5,"baySpacingMetres":1}'

curl -u planner:YOUR_PLANNER_PASSWORD -H "Content-Type: application/json" http://localhost:8080/api/comparisons \
  -d '{"warehouseId":1,"pickers":10,"seed":42,"orderCount":100,"linesPerOrder":30}'
```

These commands are for Bash. On Windows, run them in Git Bash.

| Endpoint | Who | What |
|---|---|---|
| `POST /api/warehouses` | admin | Create a warehouse |
| `GET /api/warehouses`, `GET /api/warehouses/{id}` | admin, planner | Read warehouses |
| `POST /api/simulations` | admin, planner | Run one strategy on orders you send |
| `POST /api/comparisons` | admin, planner | Run all strategies on orders generated from a seed |
| `GET /api/simulations?warehouseId=1`, `GET /api/simulations/{id}` | admin, planner | Read saved results |

To send your own orders:

```json
{"warehouseId": 1, "strategy": "S_SHAPE", "pickers": 2,
 "orders": [{"lines": [{"aisle": 1, "bay": 4, "quantity": 2}]}]}
```

## Tests

`./mvnw verify` runs all tests. Docker must be running, because the API tests start a real PostgreSQL.

- Simulation times are checked against calculations done by hand.
- 2-opt is compared with the best possible route, found by trying every route for small orders.
- API tests cover the rejection cases: no login, wrong role, bad input, unknown ids.

## Threat model

**What is protected:** the saved warehouses and results, the passwords, and the server's CPU time.

**Against whom:** people without an account, and planners who try to do admin work or overload the server.

| Threat | Protection |
|---|---|
| Access without an account | Every endpoint needs a login. Endpoints without an explicit rule are closed to everyone. |
| Planner acts as admin | Roles are checked on the server, and tests cover it. |
| Huge simulations that block the server | Upper limits on warehouse size, pickers, orders and lines. |
| SQL injection | All queries go through JPA with parameters. |
| Stolen passwords from the code or logs | Passwords come from environment variables, are hashed with BCrypt in memory and are left out of error messages. Missing or short ones stop the app at startup. |
| Vulnerable libraries | Dependabot suggests updates, and CI fails a pull request that adds a library with a known vulnerability. |
| Another website using a logged-in browser (CSRF) | POST accepts only JSON, and the API gives no other website permission (CORS) to send it. |

**Deliberately not handled:**

- **HTTPS.** Basic authentication sends the password with every request, so a real deployment needs HTTPS in front. The Compose file only listens on your own computer.
- **Password guessing and request rate limits.** There is no lockout or limit on requests per user, and no limit on the size of a request body.
- **User management.** There are two fixed accounts. Real use would need users in a database or a company login.
- **Private results.** Every logged-in user can read all results.
