// FitQuest Backend — MongoDB Query Benchmarks
// Usage: cd backend && node tests/bench-mongo.js

import mongoose from 'mongoose';
import dotenv from 'dotenv';
import { fileURLToPath } from 'url';
import path from 'path';

dotenv.config({ path: path.join(path.dirname(fileURLToPath(import.meta.url)), '..', '.env') });

const MONGO_URI = process.env.MONGODB_URI || 'mongodb://localhost:27017/fitquest';
const ITERATIONS = 100;

async function benchmark(name, fn) {
  const times = [];
  for (let i = 0; i < ITERATIONS; i++) {
    const start = performance.now();
    await fn();
    times.push(performance.now() - start);
  }
  times.sort((a, b) => a - b);
  const avg = times.reduce((a, b) => a + b, 0) / times.length;
  const p50 = times[Math.floor(times.length * 0.5)];
  const p95 = times[Math.floor(times.length * 0.95)];
  const p99 = times[Math.floor(times.length * 0.99)];
  console.log(`${name.padEnd(40)} avg=${avg.toFixed(2)}ms  p50=${p50.toFixed(2)}ms  p95=${p95.toFixed(2)}ms  p99=${p99.toFixed(2)}ms`);
}

async function main() {
  console.log('Connecting to MongoDB...');
  await mongoose.connect(MONGO_URI);
  console.log('Connected. Running benchmarks...\n');

  const { default: Territory } = await import('../src/models/Territory.js');
  const { default: User } = await import('../src/models/User.js');
  const { default: Run } = await import('../src/models/Run.js');

  // Test 1: Territory lookup by h3Index
  await benchmark('Territory.findOne(h3Index)', async () => {
    await Territory.findOne({ h3Index: '8928308280fffff' }).lean();
  });

  // Test 2: Leaderboard aggregation
  await benchmark('Territory leaderboard aggregation', async () => {
    await Territory.aggregate([
      { $match: { ownerId: { $ne: null } } },
      { $group: { _id: '$ownerId', count: { $sum: 1 } } },
      { $sort: { count: -1 } },
      { $limit: 20 }
    ]);
  });

  // Test 3: User login lookup
  await benchmark("User.findOne(email) login lookup", async () => {
    await User.findOne({ email: 'test@fitquest.dev' }).lean();
  });

  // Test 4: Run history
  await benchmark("Run.find(userId) sort limit 20", async () => {
    const user = await User.findOne({ email: 'test@fitquest.dev' });
    if (user) await Run.find({ userId: user._id }).sort({ createdAt: -1 }).limit(20).lean();
  });

  // Test 5: Territory count
  await benchmark("Territory.countDocuments(ownerId)", async () => {
    const user = await User.findOne({ email: 'test@fitquest.dev' });
    if (user) await Territory.countDocuments({ ownerId: user._id });
  });

  console.log('\nDone.');
  await mongoose.disconnect();
}

main().catch(console.error);
