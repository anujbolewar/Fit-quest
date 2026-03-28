# FitQuest Backend — Security Scan Script
# Usage: bash tests/security-scan.sh

echo "=== FitQuest Backend Security Scan ==="
echo ""

# 1. npm audit
echo "[1/3] Running npm audit..."
npm audit --json > ../doc/results/npm-audit.json 2>/dev/null
CRITICAL=$(cat ../doc/results/npm-audit.json 2>/dev/null | python3 -c "import json,sys; d=json.load(sys.stdin); print(sum(1 for v in d.get('vulnerabilities',{}).values() if v.get('severity')=='critical'))" 2>/dev/null || echo "0")
HIGH=$(cat ../doc/results/npm-audit.json 2>/dev/null | python3 -c "import json,sys; d=json.load(sys.stdin); print(sum(1 for v in d.get('vulnerabilities',{}).values() if v.get('severity')=='high'))" 2>/dev/null || echo "0")
echo "   Critical: $CRITICAL, High: $HIGH"

# 2. OWASP ZAP (if Docker available)
echo "[2/3] Running OWASP ZAP scan..."
if command -v docker &> /dev/null; then
    docker pull ghcr.io/zaproxy/zaproxy:stable 2>/dev/null
    docker run --network host -v $(pwd)/../doc/results:/zap/wrk \
        ghcr.io/zaproxy/zaproxy:stable zap-baseline.py \
        -t http://localhost:5000/api/health -r /zap/wrk/zap-report.html \
        --timeout 60 2>/dev/null
    echo "   ZAP report saved to doc/results/zap-report.html"
else
    echo "   Docker not available - skipping ZAP scan"
fi

# 3. bcryptjs version check
echo "[3/3] Checking bcryptjs package..."
B_VERSION=$(node -e "console.log(require('bcryptjs/package.json').version)" 2>/dev/null || echo "NOT FOUND")
echo "   bcryptjs version: $B_VERSION"
if [ "$B_VERSION" = "2.4.3" ]; then
    echo "   Version OK (legitimate)"
else
    echo "   WARNING: unexpected version - verify package!"
fi

echo ""
echo "=== Scan Complete ==="
echo "Results: doc/results/"
ls ../doc/results/ 2>/dev/null
