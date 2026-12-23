# Picksim: warehouse order-picking simulator

[![CI](https://github.com/khanhhungdoan/Warehouse-Picking-Simulator/actions/workflows/ci.yml/badge.svg)](https://github.com/khanhhungdoan/Warehouse-Picking-Simulator/actions/workflows/ci.yml)

In a warehouse, people or robots walk to shelves and collect the items of each order. Picksim simulates a picking team and compares ways to plan their routes. It answers one question: **which strategy gets the most order lines picked per hour?**

## Result

**S-shape routing gave 14.3% more throughput than nearest-first, but only when an aisle fits one picker at a time.** When two pickers fit in an aisle, the gain fell to 2.3%, about the same as 2-opt.

The busy case is 10 aisles, 10 pickers and 30 lines per order. Each number comes from 200 random order sets of 100 orders, and every strategy gets the same order sets. The change is the mean of the per-order-set changes, with a 95% confidence interval.

### Why S-shape wins in the busy case

S-shape enters each aisle with stops exactly once, which is the minimum. Each entry is a chance to find the aisle occupied, so fewer entries mean less waiting, as long as the aisles are not full anyway (see "Too much congestion reverses it" below).

| Strategy | Throughput vs nearest-first | Distance vs nearest-first | Aisle entries per order | Time spent waiting |
|---|---|---|---|---|
| Nearest-first | baseline | +0.0% | 10.85 | 29% |
| S-shape | **+14.3%** (+13.8 to +14.7) | +2.5% | **9.64** | 19% |
| S-shape + 2-opt | +2.5% (+2.1 to +2.9) | -3.7% | 10.26 | 29% |
| 2-opt | +0.8% (+0.5 to +1.1) | -5.0% | 10.65 | 31% |
| Midpoint | -5.3% (-5.7 to -4.9) | +10.9% | 15.35 | 29% |
| Control: each aisle once, always front to back | -0.6% (-1.1 to -0.2) | +21.9% | 9.64 | 21% |

The control row explains the other half. It also enters each aisle once and waits much less than nearest-first, but its routes are 22% longer, so the gain disappears. The serpentine (up one aisle, down the next) keeps that extra distance down to 2.5%.

The same measure explains the losers. 2-opt makes S-shape's routes shorter but splits some aisles into two visits, so most of the gain is lost. Midpoint enters every aisle except the last twice (front half going out, back half coming back), and its routes are 11% longer.

Note that the simulation has no direction of travel. An aisle is simply full or not, whichever end a picker comes from.

### The gain needs congestion

With one picker, S-shape is slightly worse than nearest-first. The gain grows as pickers start to wait for each other (30 lines per order, one picker per aisle):

| Pickers | S-shape vs nearest-first | Nearest-first waiting | S-shape waiting |
|---|---|---|---|
| 1 | -1.4% (-1.5 to -1.3) | 0% | 0% |
| 2 | +1.0% (+0.8 to +1.1) | 3% | 0% |
| 5 | +9.5% (+9.3 to +9.7) | 13% | 4% |
| 10 | +14.3% (+13.8 to +14.7) | 29% | 19% |

### Too much congestion reverses it

The gain is not "the more congestion, the better". It rises with congestion, then turns negative when the aisles are saturated (5 aisles, 30 lines per order):

| Pickers | Pickers per aisle | Nearest-first waiting | S-shape waiting | S-shape vs nearest-first |
|---|---|---|---|---|
| 3 | 1 | 10% | 2% | +7.1% (+6.8 to +7.5) |
| 5 | 1 | 24% | 16% | +9.0% (+8.1 to +9.9) |
| 10 | 1 | 53% | 53% | **-4.4%** (-5.2 to -3.6) |
| 10 | 2 | 19% | 16% | +1.8% (+1.1 to +2.5) |

Ten pickers in five single-picker aisles is saturation: at most five can work at once, so the other five are always queueing. S-shape still enters fewer aisles (5.00 against 5.45 per order), yet both wait 53% of the time. Fewer entries no longer help, because the aisles are busy either way. Throughput is then limited by how long pickers spend inside aisles, and S-shape's routes are 4% longer. This is my explanation of the numbers; the simulator does not measure time spent inside aisles separately.

The last row supports it: in the same building with the same ten pickers, room for two pickers per aisle cuts waiting from 53% to 19%, and S-shape is ahead again.

### The result depends on one assumption

The model assumes one picker fills a whole aisle, even a 30-bay one. That is the strictest possible assumption, and the result depends on it (10 pickers, 30 lines per order):

| Pickers per aisle | S-shape vs nearest-first | 2-opt vs nearest-first | Nearest-first waiting |
|---|---|---|---|
| 1 | **+14.3%** (+13.8 to +14.7) | +0.8% (+0.5 to +1.1) | 29% |
| 2 | +2.3% (+2.1 to +2.5) | +2.5% (+2.3 to +2.7) | 7% |
| Unlimited | -0.8% (-0.9 to -0.7) | +3.2% (+3.1 to +3.3) | 0% |

So S-shape is the best choice only in narrow aisles where pickers cannot pass each other. Where they can pass, 2-opt's shorter routes win.

### Other cases

S-shape loses with small orders (-4.3% at 5 lines per order). 2-opt gives a small gain in every case tested. Midpoint never beat nearest-first. `StrategyExperiment` prints all cases.

Run the experiment yourself (about 40 seconds, needs Java 21):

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

**Simplifications:** by default one picker fills a whole aisle. The main result depends on this, see above. In code, `SimulationConfig.withAisleCapacity` changes it, and the API always uses one. Walking speed (1 m/s) and pick time (5 s per unit) are assumed values, not measurements. Pickers wait only for aisles, not in the cross-aisles or at the depot. Each picker carries one order at a time, and there is no limit on what they can carry.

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
| Huge simulations that block the server | Upper limits on warehouse size, pickers, orders and lines. The largest allowed comparison (50 aisles x 100 bays, 50 pickers, 500 orders of 50 lines, all strategies) took about 0.35 seconds of simulation on a 4-core test machine. |
| SQL injection | All queries go through JPA with parameters. |
| Stolen passwords from the code or logs | Passwords come from environment variables, are hashed with BCrypt in memory and are left out of error messages. Missing or short ones stop the app at startup. |
| Vulnerable libraries | Dependabot suggests updates, and CI fails a pull request that adds a library with a known vulnerability. |
| Another website using a logged-in browser (CSRF) | POST accepts only JSON, and the API gives no other website permission (CORS) to send it. |

**Deliberately not handled:**

- **HTTPS.** Basic authentication sends the password with every request, so a real deployment needs HTTPS in front. The Compose file only listens on your own computer.
- **Password guessing and request rate limits.** There is no lockout or limit on requests per user, and no limit on the size of a request body.
- **User management.** There are two fixed accounts. Real use would need users in a database or a company login.
- **Private results.** Every logged-in user can read all results.
