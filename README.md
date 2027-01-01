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

So S-shape is the best choice only in narrow aisles where pickers cannot pass each other, and only while the aisles are not completely full. 2-opt always walked 4% to 7% less than nearest-first and gained 0.8% to 4.0% throughput in 16 of the 19 cases. It lost in the other 3, all in the crowded 5-aisle layout (up to -1.8% with 5 pickers). In all 3 it waited more than nearest-first (27% of the time instead of 24% with 5 pickers), so the shorter route did not pay off. `StrategyExperiment` prints all cases.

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

You need Docker, and ports 80 and 443 must be free on your computer.

1. Copy `.env.example` to `.env` and choose your passwords.
2. Run `docker compose up --build`.
3. Copy Caddy's local root certificate so curl can check the HTTPS connection:

```
docker compose cp caddy:/data/caddy/pki/authorities/local/root.crt caddy-root.crt
```

4. Create a warehouse, then compare the strategies:

```
curl --cacert caddy-root.crt -u admin:YOUR_ADMIN_PASSWORD -H "Content-Type: application/json" \
  https://localhost/api/warehouses \
  -d '{"name":"Demo","aisles":10,"baysPerAisle":30,"aisleSpacingMetres":5,"baySpacingMetres":1}'

curl --cacert caddy-root.crt -u planner:YOUR_PLANNER_PASSWORD -H "Content-Type: application/json" \
  https://localhost/api/comparisons \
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

Aisles are numbered from 0, bays from 1. Aisle 0 is the one next to the depot, and bay 0 is the
walkway at the front, so it holds no shelf. In the demo warehouse above (10 aisles, 30 bays),
`aisle` goes from 0 to 9 and `bay` from 1 to 30. So `"aisle": 1` is the second aisle, and
`"aisle": 10` is rejected.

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
| Reading passwords on the network | All traffic goes through Caddy over HTTPS. See "HTTPS with Caddy" below. |
| SQL injection | All queries go through JPA with parameters. |
| Stolen passwords from the code or logs | Passwords come from environment variables, are hashed with BCrypt in memory and are left out of error messages. Missing or short ones stop the app at startup. |
| Vulnerable libraries | Dependabot suggests updates, and CI fails a pull request that adds a library with a known vulnerability. |
| Another website using a logged-in browser (CSRF) | POST accepts only JSON, and the API gives no other website permission (CORS) to send it. |

**Deliberately not handled:**

- **A publicly trusted certificate.** The certificate comes from Caddy's own local certificate authority, so only computers that add its root certificate trust it. A real server would need a public domain name, and then Caddy could get a trusted certificate from Let's Encrypt.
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
- **Memory only.** The counts are lost when the app restarts, and two copies of the app would not share them.

The code is in `LoginAttemptLimiter` and `LoginRateLimitFilter`. Tests check the block, its end, the reset and that other addresses are not affected.

## HTTPS with Caddy

Basic authentication sends the password with every request. Over plain HTTP, anyone on the same network, for example the same Wi-Fi, could read it. So the API now sits behind Caddy, a reverse proxy that handles HTTPS.

- **HTTPS (TLS) encrypts the traffic** between the client and Caddy. Caddy then passes the request to the API inside the Docker network.
- **http:// redirects to https://.** Caddy answers every plain HTTP request with a redirect (308).
- **The API cannot be reached directly.** It has no published port, so the only way in is through Caddy on port 443.
- **HSTS header.** HTTPS responses include `Strict-Transport-Security: max-age=31536000`. It tells browsers to use only HTTPS for this site for one year, so a later visit cannot be pushed back to plain HTTP. It is not sent over plain HTTP, because an attacker in the middle could remove it there anyway. Browsers may ignore it for `localhost`, but it works on a real domain.

**Keeping the rate limit working.** Behind a proxy, every request reaches the API from Caddy's address. Without changes, 5 wrong passwords from anyone would block everyone. Caddy sends the client's real address in the `X-Forwarded-For` header, and the API uses that header, but only when the request comes from Caddy's fixed address `172.28.0.10`. From anyone else the header is ignored, because clients could otherwise send a fake address with every guess. Caddy also replaces any `X-Forwarded-For` header that a client sends itself.

Tests on a real web server check both sides: through the trusted proxy, a client is blocked after 5 wrong passwords while another client behind the same proxy is not, and from an untrusted address, a new fake `X-Forwarded-For` with every guess does not get around the block.

