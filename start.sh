#!/bin/bash
set -e
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

MONGO_BIN="/tmp/mongodb-linux-x86_64-ubuntu2204-7.0.14/bin/mongod"
MONGO_DATA="/tmp/mongo-data"
MONGO_LOG="/tmp/mongo.log"

echo "==========================================="
echo "  FitQuest — Full Stack Launch"
echo "==========================================="

# Kill old processes
echo "[1/6] Cleaning up..."
pkill -f "node src/index" 2>/dev/null || true
pkill -f "next dev" 2>/dev/null || true
sleep 1

# MongoDB
echo "[2/6] MongoDB..."
pgrep mongod > /dev/null 2>&1 || $MONGO_BIN --dbpath "$MONGO_DATA" --fork --logpath "$MONGO_LOG" 2>&1
sleep 1

# Backend API
echo "[3/6] Backend API (port 5000)..."
cd "$SCRIPT_DIR/backend"
npm install --silent 2>/dev/null
nohup node src/index.js > /tmp/fitquest-backend.log 2>&1 &
sleep 2
curl -s http://localhost:5000/api/health > /dev/null 2>&1 && echo "       OK" || echo "       FAILED"

# Seed demo data
echo "[4/6] Seed demo data..."
cd "$SCRIPT_DIR/backend"
node src/scripts/seed-demo.js 2>/dev/null && echo "       OK" || echo "       SKIPPED"

# Marketplace frontend
echo "[5/6] Marketplace (port 3000)..."
cd "$SCRIPT_DIR/marketplace"
if [ -f "package.json" ]; then
    bun install --silent 2>/dev/null || true
    nohup bun run dev > /tmp/fitquest-marketplace.log 2>&1 &
    sleep 3
    echo "       Started (http://localhost:3000)"
else
    echo "       SKIPPED (no package.json)"
fi

# AI Coach
echo "[6/6] AI Coach (port 8000)..."
cd "$SCRIPT_DIR/ml"
if [ -f "main.py" ]; then
    pip install -r requirements.txt --quiet 2>/dev/null || true
    nohup uvicorn main:app --host 0.0.0.0 --port 8000 > /tmp/fitquest-ml.log 2>&1 &
    sleep 2
    echo "       Started (http://localhost:8000)"
else
    echo "       SKIPPED (no main.py)"
fi

echo ""
echo "==========================================="
echo "  Backend API:    http://localhost:5000"
echo "  Marketplace:    http://localhost:3000"
echo "  AI Coach:       http://localhost:8000"
echo ""
echo "  Login:          test@fitquest.dev"
echo "  Password:       test123"
echo "==========================================="
