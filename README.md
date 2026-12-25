# Picksim: warehouse order-picking simulator

[![CI](https://github.com/khanhhungdoan/Warehouse-Picking-Simulator/actions/workflows/ci.yml/badge.svg)](https://github.com/khanhhungdoan/Warehouse-Picking-Simulator/actions/workflows/ci.yml)

This project simulates a team of warehouse pickers and compares five ways to plan their routes. My question was simple: which strategy gets the most order lines picked per hour?

I chose warehouse picking because I want to work for companies that build industrial and logistics automation, and route planning and congestion are real problems in that field.

## Result

S-shape routing gave 14.3% more throughput than nearest-first, but only when an aisle fits one picker at a time. When two pickers fit, the gain dropped to 2.3%, about the same as 2-opt.

The busy case is 10 aisles, 10 pickers and 30 lines per order. Every number comes from 200 random order sets of 100 orders, and all strategies get the same order sets. The change is the mean of the per-set changes, with a 95% confidence interval.

| Strategy | Throughput vs nearest-first | Distance vs nearest-first | Aisle entries per order | Time spent waiting |
|---|---|---|---|---|
| Nearest-first | baseline | +0.0% | 10.85 | 29% |
| S-shape | **+14.3%** (+13.8 to +14.7) | +2.5% | **9.64** | 19% |
| S-shape + 2-opt | +2.5% (+2.1 to +2.9) | -3.7% | 10.26 | 29% |
| 2-opt | +0.8% (+0.5 to +1.1) | -5.0% | 10.65 | 31% |
| Midpoint | -5.3% (-5.7 to -4.9) | +10.9% | 15.35 | 29% |
| Control: each aisle once, always front to back | -0.6% (-1.1 to -0.2) | +21.9% | 9.64 | 21% |

S-shape enters each aisle only once, which is the minimum. Every entry is a chance to find the aisle occupied, so fewer entries means less waiting. The zig-zag keeps the extra walking small. The control row shows this: it also enters each aisle once, but walks 22% further and gains nothing. 2-opt and Midpoint enter more aisles, so they wait more.

### When the gain appears and disappears

The gain needs congestion, but too much congestion reverses it (30 lines per order):

| Aisles | Pickers | Pickers per aisle | Nearest-first waiting | S-shape vs nearest-first |
|---|---|---|---|---|
| 10 | 1 | 1 | 0% | -1.4% (-1.5 to -1.3) |
| 10 | 5 | 1 | 13% | +9.5% (+9.3 to +9.7) |
| 10 | 10 | 1 | 29% | **+14.3%** (+13.8 to +14.7) |
| 5 | 10 | 1 | 53% | **-4.4%** (-5.2 to -3.6) |
| 5 | 10 | 2 | 19% | +1.8% (+1.1 to +2.5) |
| 10 | 10 | 2 | 7% | +2.3% (+2.1 to +2.5) |
| 10 | 10 | unlimited | 0% | -0.8% (-0.9 to -0.7) |

With one picker, there is nothing to wait for, so S-shape's longer route makes it slightly worse. With ten pickers in five aisles, the aisles are full all the time. S-shape still enters fewer aisles, but both strategies wait 53% of the time, so S-shape's 4% longer routes cost it. My explanation is that throughput then depends on how long pickers stay inside the aisles, but the simulator does not measure that directly.

So S-shape is the best choice only in narrow aisles where pickers cannot pass each other, and only while the aisles are not completely full. 2-opt gives a small gain in every case I tested. `StrategyExperiment` prints all cases.

Run the experiment (about 40 seconds, needs Java 21):

```
./mvnw -q -pl engine compile
java -cp engine/target/classes com.picksim.engine.experiment.StrategyExperiment
```

On Windows, use `.\mvnw.cmd` instead of `./mvnw`.

## What I got wrong

1. **Pickers moving in the same direction.** My first explanation was that S-shape wins because all pickers move through the aisles in the same direction. But the simulation has no direction of travel at all. An aisle is just full or free, no matter which end a picker comes from. A review pointed this out, and I replaced it with aisle entries, which I can actually measure.
2. **The 5-aisle case.** The aisle-entries explanation did not hold in a 5-aisle building: S-shape entered fewer aisles but waited just as much and lost. I first treated it as "small buildings are different". It turned out to be saturation, not building size. Ten pickers in five aisles means the aisles are always busy. In the same building with room for two pickers per aisle, S-shape wins again.

The biggest lesson for me was that a result is not finished until I can explain the cases where it does not hold.

## How it works

- `engine`: plain Java with no framework. It has the warehouse model, the strategies, the simulation and the experiment.
- `api`: a Spring Boot REST API with PostgreSQL and Spring Security. It uses the engine, but the engine does not depend on it.

The strategies all implement `PickingStrategy`:

- `NEAREST_FIRST`: always walk to the closest remaining stop. This is the baseline.
- `S_SHAPE`: go up one aisle and down the next, visiting each aisle once.
- `TWO_OPT`: start from nearest-first, then reverse parts of the route while that makes it shorter.
- `MIDPOINT`: take the front half of each aisle on the way out and the back half on the way back.
- `S_SHAPE_TWO_OPT`: start from S-shape, then shorten it with 2-opt.

The simulation is discrete-event, so the clock jumps from one event to the next. The same seed always gives the same result.

Simplifications: by default one picker fills a whole aisle, and the result depends on this. All aisles have the same capacity, there is no direction of travel, and each picker carries one order per trip. Walking speed (1 m/s) and pick time (5 s per unit) are my assumptions, not measurements. The open issues cover the next steps.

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
| `GET /api/simulations?warehouseId=1`, `GET /api/simulations/{id}` | admin, planner | Read saved results. Planners only see their own runs, admins see all. |

To send your own orders:

```json
{"warehouseId": 1, "strategy": "S_SHAPE", "pickers": 2,
 "orders": [{"lines": [{"aisle": 1, "bay": 4, "quantity": 2}]}]}
```

## Tests

`./mvnw verify` runs all tests. Docker must be running, because the API tests start a real PostgreSQL. I check simulation times against calculations done by hand, compare 2-opt with the best route found by trying every route on small orders, and test that the API rejects missing logins, wrong roles and bad input.

## Threat model

**What is protected:** the saved warehouses and results, the passwords, and the server's CPU time.

**Against whom:** people without an account, and planners who try to do admin work or overload the server.

| Threat | Protection |
|---|---|
| Access without an account | Every endpoint needs a login. Endpoints without an explicit rule are closed to everyone. |
| Planner acts as admin | Roles are checked on the server, and tests cover it. |
| Reading someone else's results (broken access control) | Planners only get runs they created. Asking for another user's run by id gives 404, the same as a run that does not exist, so a planner cannot even find out which ids exist. Admins see every run. |
| Huge simulations that block the server | Upper limits on warehouse size, pickers, orders and lines. The largest allowed comparison (50 aisles x 100 bays, 50 pickers, 500 orders of 50 lines, all strategies) took about 0.35 seconds of simulation on a 4-core test machine. |
| Password guessing (brute force) | After 5 wrong passwords from one IP address within 15 minutes, that address is blocked for 15 minutes. See "Login rate limit" below. |
| SQL injection | All queries go through JPA with parameters. |
| Stolen passwords from the code or logs | Passwords come from environment variables, are hashed with BCrypt in memory and are left out of error messages. Missing or short ones stop the app at startup. |
| Vulnerable libraries | Dependabot suggests updates, and CI fails a pull request that adds a library with a known vulnerability. |
| Another website using a logged-in browser (CSRF) | POST accepts only JSON, and the API gives no other website permission (CORS) to send it. |

**Deliberately not handled:**

- **HTTPS.** Basic authentication sends the password with every request, so a real deployment needs HTTPS in front. The Compose file only listens on your own computer.
- **General rate limits.** Only failed logins are limited. A logged-in user can still send many requests, and there is no limit on the size of a request body.
- **User management.** There are two fixed accounts. Real use would need users in a database or a company login.
- **Private warehouses.** Results are private, but every logged-in user can still see all warehouses. With only one planner account, private results mostly hide the admin's runs from the planner today. They matter more once there are real user accounts.

## Login rate limit

Basic authentication sends a username and password with every request, so an attacker can try passwords one after another. To stop this, the API counts wrong passwords per IP address. After 5 wrong passwords in 15 minutes, every request from that address gets `429 Too Many Requests` for 15 minutes, even with the right password. The `Retry-After` header says how many seconds are left. A correct password resets the count.

Choices I made:

- **Block the IP address, not the account.** If I locked the account, an attacker could lock out the real admin just by typing wrong passwords on purpose. That would hurt availability, one part of the CIA triad.
- **Use the address of the TCP connection, not the `X-Forwarded-For` header.** The client writes that header itself, so an attacker could send a new fake address with every request and never get blocked.
- **Only requests with a password count.** A request with no password is not a guess.

Limits I know about:

- **Shared addresses.** Many users behind one router (NAT), such as a school or office network, share one public IP address. One person guessing would block all of them.
- **Many addresses.** An attacker with many IP addresses, for example a botnet, gets 5 tries from each one. IPv6 makes it easy to get many addresses.
- **Behind a proxy.** If the API ran behind a reverse proxy, every request would come from the proxy's address. Then the proxy would need to pass the real address, and the API would need to trust that header only from the proxy.
- **Memory only.** The counts are lost when the app restarts, and two copies of the app would not share them.

The code is in `LoginAttemptLimiter` and `LoginRateLimitFilter`. Tests check the block, its end, the reset and that other addresses are not affected.
