// Seed demo data for FitQuest screenshots
// Usage: cd backend && node src/scripts/seed-demo.js

import mongoose from 'mongoose';
import dotenv from 'dotenv';
import { latLngToCell, cellToBoundary } from 'h3-js';
import User from '../models/User.js';
import Territory from '../models/Territory.js';
import Run from '../models/Run.js';
import Challenge from '../models/Challenge.js';

dotenv.config();

const MONGO_URI = process.env.MONGODB_URI;
if(!MONGO_URI){console.error('MONGODB_URI required');process.exit(1)}
const H3_RES = 9;

// Nagpur center: 21.1458°N, 79.0882°E
const NAGPUR = { lat: 21.1458, lng: 79.0882 };

// Generate H3 indexes in a disk around a center point
function generateHexIndexes(centerLat, centerLng, radius) {
  const centerIdx = latLngToCell(centerLat, centerLng, H3_RES);
  const indexes = new Set([centerIdx]);
  // Add offsets to generate neighboring cells
  for (let dLat = -radius; dLat <= radius; dLat += 0.0015) {
    for (let dLng = -radius; dLng <= radius; dLng += 0.0015) {
      if (Math.random() > 0.6) continue; // Randomize for natural look
      const idx = latLngToCell(centerLat + dLat, centerLng + dLng, H3_RES);
      indexes.add(idx);
    }
  }
  return [...indexes].slice(0, 100);
}

function hexToGeometry(h3Index) {
  const boundary = cellToBoundary(h3Index);
  const coords = boundary.map(([lng, lat]) => [lng, lat]);
  coords.push(coords[0]); // Close the polygon loop for GeoJSON
  return { type: 'Polygon', coordinates: [coords] };
}

function daysAgo(n) {
  const d = new Date(); d.setDate(d.getDate() - n); d.setHours(8 + Math.floor(Math.random() * 8));
  return d;
}

async function seed() {
  await mongoose.connect(MONGO_URI);

  // Clear existing data
  await User.deleteMany({ email: { $ne: 'test@fitquest.dev' } });
  await Territory.deleteMany({});
  await Run.deleteMany({});
  await Challenge.deleteMany({});

  console.log('Cleared existing demo data (kept test@fitquest.dev)');

  // 1. Create 10 demo users
  const demoUsers = [];
  const names = ['hex_hunter', 'crypto_runner', 'blockchain_walker', 'territory_king',
    'fit_beast', 'nagpur_strider', 'step_warrior', 'map_conqueror', 'trail_blazer', 'pixel_pacer'];
  for (const name of names) {
    const user = await User.create({
      username: name, email: `${name}@fitquest.dev`, passwordHash: 'demo123456'
    });
    demoUsers.push(user);
  }
  console.log(`Created ${demoUsers.length} demo users`);

  // Get test user
  let testUser = await User.findOne({ email: 'test@fitquest.dev' });
  if (!testUser) {
    testUser = await User.create({ username: 'testuser', email: 'test@fitquest.dev', passwordHash: 'test123' });
  }
  const allUsers = [testUser, ...demoUsers];

  // 2. Create 80 territories around Nagpur
  const hexIndexes = generateHexIndexes(NAGPUR.lat, NAGPUR.lng, 0.015);
  console.log(`Generated ${hexIndexes.length} H3 hex cells`);

  let territoryCount = 0;
  for (const h3Index of hexIndexes) {
    const r = Math.random();
    let ownerId = null, health = 0;
    if (r < 0.35) {
      ownerId = testUser._id; health = 60 + Math.floor(Math.random() * 40);
    } else if (r < 0.65) {
      ownerId = demoUsers[Math.floor(Math.random() * demoUsers.length)]._id;
      health = 40 + Math.floor(Math.random() * 60);
    } else if (r < 0.85) {
      ownerId = demoUsers[Math.floor(Math.random() * demoUsers.length)]._id;
      health = 5 + Math.floor(Math.random() * 25); // Decaying
    }
    await Territory.create({
      h3Index, ownerId, health,
      geometry: hexToGeometry(h3Index),
      lastCapturedAt: daysAgo(Math.floor(Math.random() * 14))
    });
    territoryCount++;
  }
  console.log(`Created ${territoryCount} territories`);

  // 3. Create 8 runs for test user
  const runs = [
    { name: 'Morning Campus Loop', dist: 3.2, pace: 5.5, days: 1, hexes: 7 },
    { name: 'Evening Stroll', dist: 1.8, pace: 8.2, days: 2, hexes: 4 },
    { name: 'Weekend Long Run', dist: 8.5, pace: 6.1, days: 3, hexes: 15 },
    { name: 'Quick Walk', dist: 1.2, pace: 9.5, days: 3, hexes: 3 },
    { name: 'Territory Defense Run', dist: 4.7, pace: 5.8, days: 5, hexes: 11 },
    { name: 'Neighborhood Explorer', dist: 6.1, pace: 6.5, days: 6, hexes: 12 },
    { name: 'Late Night Walk', dist: 2.1, pace: 7.8, days: 8, hexes: 5 },
    { name: 'Hill Climb Challenge', dist: 7.3, pace: 7.2, days: 10, hexes: 9 },
  ];

  for (const r of runs) {
    const startTime = daysAgo(r.days);
    const endTime = new Date(startTime.getTime() + r.dist * r.pace * 60000);
    // Generate synthetic route with multiple points
    const pts = [];
    for (let i = 0; i < 20; i++) {
      pts.push([NAGPUR.lng + (Math.random() - 0.5) * 0.02, NAGPUR.lat + (Math.random() - 0.5) * 0.02]);
    }
    await Run.create({
      userId: testUser._id, name: r.name, startTime, endTime,
      totalDistance: r.dist, averagePace: r.pace,
      route: { type: 'LineString', coordinates: pts },
      territoriesCaptured: hexIndexes.slice(0, r.hexes)
    });
  }
  console.log(`Created ${runs.length} runs for test user`);

  // 4. Update test user stats
  const ownedCount = await Territory.countDocuments({ ownerId: testUser._id });
  await User.updateOne({ _id: testUser._id }, {
    $set: {
      currentStreak: 12, totalDistance: 38.5, territoriesOwned: ownedCount,
      lastRunDate: daysAgo(1)
    }
  });

  // Update demo user stats
  for (const user of demoUsers) {
    const count = await Territory.countDocuments({ ownerId: user._id });
    await User.updateOne({ _id: user._id }, {
      $set: { currentStreak: Math.floor(Math.random() * 15), totalDistance: 10 + Math.random() * 50, territoriesOwned: count }
    });
  }
  console.log('Updated all user stats');

  // 5. Create daily challenges
  const tomorrow = new Date(); tomorrow.setDate(tomorrow.getDate() + 1);
  const challenges = [
    { title: 'Morning Walker', description: 'Walk 3km today to earn bonus points', targetType: 'DISTANCE', targetValue: 3, expiresAt: tomorrow, progress: 2.1, completed: false },
    { title: 'Territory Grabber', description: 'Capture 5 new hex territories', targetType: 'TERRITORIES', targetValue: 5, expiresAt: tomorrow, progress: 3, completed: false },
    { title: 'Streak Master', description: 'Maintain your 12-day streak', targetType: 'DISTANCE', targetValue: 1, expiresAt: tomorrow, progress: 1, completed: true },
  ];
  for (const c of challenges) {
    await Challenge.create({ ...c, userId: testUser._id });
  }
  console.log('Created challenges');

  // 6. Verify
  const totalUsers = await User.countDocuments();
  const totalTerritories = await Territory.countDocuments();
  const totalRuns = await Run.countDocuments();
  const totalChallenges = await Challenge.countDocuments();
  console.log(`\n=== Seeding Complete ===`);
  console.log(`Users: ${totalUsers} | Territories: ${totalTerritories} | Runs: ${totalRuns} | Challenges: ${totalChallenges}`);

  await mongoose.disconnect();
}

seed().catch(err => { console.error(err); process.exit(1); });
