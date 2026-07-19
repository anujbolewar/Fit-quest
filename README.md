# FitQuest

> **Territory-Based Gamified Fitness System — Integrating Blockchain and Machine Learning for Sustained Physical Activity**

*Department of Computer Science and Engineering, Yeshwantrao Chavan College of Engineering, Nagpur*

**Team:** Khushi Vegad, Atul Thakre, Anuj Bolewar, Divesh Kshirsagar, Om Ingle  
**Guide:** Prof. Anuradha Hiwase

---

## What is FitQuest?

FitQuest transforms physical activity into a territorial conquest game. Walk, run, or cycle through real-world hexagonal cells to capture territory. Owned territories are recorded as NFTs on the Base blockchain. An AI coach provides personalized motivation based on your activity patterns.

### Three Core Components

| Component | Technology | Location |
|-----------|-----------|----------|
| **Mobile App** | Kotlin + Jetpack Compose | [`app/`](./app/) |
| **Backend API** | Express.js + MongoDB | [`backend/`](./backend/) |
| **Web3 Marketplace** | Solidity + Next.js + Base L2 | [`marketplace/`](./marketplace/) |
| **AI Coach** | Python FastAPI + RAG | [`ml/`](./ml/) |
| **Research Paper** | LaTeX (42 pages, 45 refs) | [`paper/`](./paper/) |

### Key Features

- **H3 Hexagonal Grid** — World partitioned at Resolution 9 (~0.1 km^2 cells)
- **On-Device Privacy** — GPS→H3 conversion before any data leaves the phone (35-60x location ambiguity)
- **Blockchain Ownership** — Territory NFTs on Base L2 ($0.004/tx, 2.1s confirmation)
- **AI Coaching** — XGBoost challenge recommendation + RAG motivational messages
- **NFT Marketplace** — ERC-721 marketplace with auctions and Uniswap V3 ETH→USDC swaps
- **Security-Hardened** — 0 npm audit vulnerabilities, OWASP-compliant, JWT HS256 pinned

---

## Quick Start

```bash
# 1. Start MongoDB
./mongodb/mongod --dbpath /tmp/mongo-data --fork --logpath /tmp/mongo.log

# 2. Start Backend API
cd backend && npm install && node src/index.js
# Runs on http://localhost:5000

# 3. Seed demo data (optional, for screenshots)
node src/scripts/seed-demo.js

# 4. Start Marketplace (optional)
cd ../marketplace && bun install && bun run dev
# Runs on http://localhost:3000

# 5. Start AI Coach (optional)
cd ../ml && pip install -r requirements.txt && uvicorn main:app --port 8000
# Runs on http://localhost:8000

# 6. Build Mobile App
cd ../app && ./gradlew assembleDebug
```

### Test Account

```
Email:    test@fitquest.dev
Password: test123
```

---

## Folder Structure

```
FITQUEST/
├── README.md                     # This file
├── start.sh                      # Launch script
├── docker-compose.yml            # Full stack deployment
│
├── app/                          # Android Mobile App
│   ├── README.md
│   ├── build.gradle.kts
│   └── app/src/main/java/com/sdevprem/runtrack/
│
├── backend/                      # Express.js REST API
│   ├── package.json
│   ├── src/
│   │   ├── index.js              # Server + security (helmet, CORS, rate-limit)
│   │   ├── models/               # User, Territory, Run, Challenge
│   │   ├── routes/               # users, territories, runs, leaderboard
│   │   ├── services/             # captureService, streakService
│   │   ├── jobs/                 # decayJob (cron)
│   │   ├── utils/                # h3Utils
│   │   └── scripts/              # seed.js, seed-demo.js
│   └── tests/                    # k6 load test, MongoDB benchmarks, security scan
│
├── marketplace/                  # Web3 NFT dApp
│   ├── contracts/                # Solidity (TerritoryNFT, Marketplace, Auction)
│   ├── api/                      # Elysia backend (Bun)
│   ├── web/                      # Next.js 14 frontend (Wagmi/RainbowKit)
│   ├── subgraph/                 # The Graph indexing
│   └── GAME_BRIDGE_API.md
│
├── ml/                           # AI Coach
│   ├── main.py                   # FastAPI app
│   ├── services/                 # RAG pipeline, message generator
│   ├── triggers/                 # Trigger engine
│   └── database/                 # Supabase schema + client
│
├── paper/                        # Research Paper (42 pages)
│   ├── main.tex
│   ├── main.pdf
│   ├── references.bib            # 45 verified citations
│   ├── sections/                 # 14 section files
│   ├── tikz/                     # 6 architecture diagrams
│   ├── pgfplots/                 # 4 data charts
│   └── screenshots/              # 12 PNG screenshots
│
├── doc/                          # Documentation
│   ├── STATUS.md                 # Project status
│   ├── competitive-analysis.md
│   ├── open-source-survey.md
│   ├── implementation-plan.md
│   └── backend/                  # 7 backend research documents
│
└── results/                      # Benchmark results
    ├── npm-audit.json
    └── charts/
```

---

## Technology Stack

| Layer | Technology | Version |
|-------|-----------|---------|
| Mobile | Kotlin + Jetpack Compose | 1.9.22 |
| Backend | Node.js + Express.js | 22 / 5.2 |
| Database | MongoDB + Mongoose | 7.0 / 9.2 |
| Security | JWT (HS256) + bcryptjs + Helmet | — |
| Blockchain | Solidity (Foundry) + Base L2 | 0.8.24 |
| Web3 Frontend | Next.js + Wagmi + RainbowKit | 14 / v2 |
| AI/ML | Python FastAPI + XGBoost + RAG | 3.11 |
| Geospatial | Uber H3 (Resolution 9) | 4.4 |
| Testing | autocannon + k6 + OWASP ZAP | — |
| Paper | LaTeX (TikZ + PGFPlots) | — |

## Backend API Performance (50 conn, 30s)

| Endpoint | Avg Latency | p99 | RPS | Errors |
|----------|:---:|:---:|:---:|:---:|
| GET /api/health | 3.3ms | 11ms | 13,192 | 0 |
| GET /api/territories | 3.2ms | 10ms | 13,412 | 0 |
| POST /api/users/login | 4.5ms | 13ms | 9,963 | 0 |
| At 500 conn (health) | 40.3ms | 73ms | 12,265 | 0 |

## Security Audit Results

| Metric | Result |
|--------|--------|
| npm audit vulnerabilities | **0** |
| OWASP ZAP HIGH/MEDIUM alerts | **0** |
| JWT alg:none attack | Blocked |
| NoSQL injection | Blocked (typeof checks) |
| Rate limiting | 200 req/15min (global), 10 req/15min (login) |
| Security headers | 8 (HSTS, CSP, X-Frame, etc.) |

---

## License

This project is part of an academic minor project at Yeshwantrao Chavan College of Engineering, Nagpur.
