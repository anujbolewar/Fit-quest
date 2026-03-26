# FitQuest Backend — k6 Load Test
# Prerequisites: k6 installed (https://k6.io), backend running on localhost:5000
# Usage: k6 run tests/load-test.js --out json=../doc/results/load-test.json

import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

const errorRate = new Rate('errors');
const territoryLatency = new Trend('territory_latency');
const loginLatency = new Trend('login_latency');
const leaderboardLatency = new Trend('leaderboard_latency');

const BASE_URL = 'http://localhost:5000/api';
const TEST_EMAIL = 'test@fitquest.dev';
const TEST_PASSWORD = 'test123';

export const options = {
  stages: [
    { duration: '30s', target: 10 },
    { duration: '1m',  target: 50 },
    { duration: '1m',  target: 100 },
    { duration: '1m',  target: 200 },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_duration: ['p(95)<500'],
    errors: ['rate<0.05'],
  },
};

export default function () {
  // Login
  const loginPayload = JSON.stringify({ email: TEST_EMAIL, password: TEST_PASSWORD });
  const loginRes = http.post(`${BASE_URL}/users/login`, loginPayload, {
    headers: { 'Content-Type': 'application/json' },
  });

  const loginOk = check(loginRes, { 'login 200': (r) => r.status === 200 });
  loginLatency.add(loginRes.timings.duration);

  if (!loginOk) {
    errorRate.add(1);
    // Register if user doesn't exist
    const regRes = http.post(`${BASE_URL}/users/register`, JSON.stringify({
      username: `loadtest_${__VU}`, email: `load${__VU}@test.com`, password: TEST_PASSWORD
    }), { headers: { 'Content-Type': 'application/json' } });
    if (regRes.status !== 201 && regRes.status !== 200) return;
    sleep(0.5);
    return;
  }

  const token = loginRes.json('token');
  const auth = { headers: { 'Authorization': `Bearer ${token}` } };

  // Territory list
  const territoryRes = http.get(`${BASE_URL}/territories`, auth);
  territoryLatency.add(territoryRes.timings.duration);
  check(territoryRes, { 'territory 200': (r) => r.status === 200 });

  // Leaderboard
  const lbRes = http.get(`${BASE_URL}/leaderboard`);
  leaderboardLatency.add(lbRes.timings.duration);

  // Profile
  http.get(`${BASE_URL}/users/profile`, auth);

  // Challenges
  http.get(`${BASE_URL}/challenges`);

  sleep(1);
}

export function handleSummary(data) {
  return {
    'stdout': data,  // Print to console
  };
}
