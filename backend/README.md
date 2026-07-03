# FitQuest Backend API

Express 5 + MongoDB 7. JWT HS256 auth. 16 endpoints.

## Performance

| Metric | Value |
|--------|-------|
| Health RPS | 13,192 |
| Avg latency | 3.3ms | API — Express.js + MongoDB

> REST API for FitQuest territory-based fitness system

## Quick Start

```bash
npm install
cp .env.example .env
# Edit .env with your MONGODB_URI and JWT_SECRET
node src/index.js
```

## API Endpoints

| Method | Path | Auth | Description |
|--------|------|:---:|-------------|
| POST | /api/users/register | No | Create account (returns JWT) |
| POST | /api/users/login | No | Authenticate (returns JWT) |
| GET | /api/users/profile | JWT | Get user stats |
| GET | /api/territories | No | GeoJSON FeatureCollection |
| POST | /api/territories/capture | JWT | Capture hex territory |
| POST | /api/runs | JWT | Submit run + auto-capture |
| GET | /api/runs | JWT | Run history |
| GET | /api/leaderboard | No | Ranked users |
| GET | /api/challenges | No | Daily challenges |
| GET | /api/health | No | Health check |

## Security

- JWT HS256 pinned (no fallback secrets)
- bcryptjs (cost=10) password hashing
- Helmet.js (8 security headers: HSTS, CSP, X-Frame, etc.)
- Rate limiting: 200 req/15min global, 10 req/15min login
- CORS restricted to trusted origins
- NoSQL injection protection (typeof checks on all req.body params)
- npm audit: 0 vulnerabilities

## Performance

| Benchmark (50 conn, 30s) | Value |
|--------------------------|-------|
| Health endpoint RPS | 13,192 |
| Avg latency | 3.3ms |
| p99 latency | 11ms |
| 500 concurrent conn | 40.3ms avg, 12,265 RPS |

## Scripts

```bash
npm run dev          # Start with nodemon (auto-reload)
npm start            # Start in production mode
npm run seed         # Seed basic challenges
node src/scripts/seed-demo.js  # Seed 100 territories + 10 users + 8 runs
```

## Tests

```bash
node tests/bench-mongo.js     # MongoDB query benchmarks
bash tests/security-scan.sh   # OWASP ZAP + npm audit
```
