/**
 * Demo (guest) mode data layer.
 *
 * Lets anyone open the app and click through every screen without an account
 * and without a running backend. All data below is generated locally and kept
 * in localStorage, so a visitor can also record a run and see it appear.
 */

import { latLngToCell, cellToBoundary } from 'h3-js';

export const DEMO_USER = {
  _id: 'demo-user',
  username: 'Guest Runner',
  email: 'guest@fitquest.demo'
};

const STATE_KEY = 'fitquest_demo_state';
const H3_RES = 9;

// Nagpur — same city the backend demo seed uses.
const CENTER = { lat: 21.1458, lng: 79.0882 };

const RIVALS = [
'Aarav', 'Meera', 'Kabir', 'Zoya', 'Ishaan', 'Nila', 'Rohan', 'Tara'];


const daysAgo = (n, hour = 7) => {
  const d = new Date();
  d.setDate(d.getDate() - n);
  d.setHours(hour, 15, 0, 0);
  return d;
};

// Deterministic pseudo-random so the demo looks the same on every visit.
const seeded = (seed) => {
  let s = seed;
  return () => {
    s = (s * 1103515245 + 12345) % 2147483648;
    return s / 2147483648;
  };
};

const SEED_RUNS = [
{ name: 'Morning Loop · Futala Lake', days: 1, km: 5.4, mins: 31, hexes: 7 },
{ name: 'Tempo Intervals', days: 2, km: 8.1, mins: 44, hexes: 11 },
{ name: 'Easy Recovery Jog', days: 4, km: 3.2, mins: 22, hexes: 4 },
{ name: 'Sunday Long Run', days: 6, km: 14.6, mins: 82, hexes: 19 },
{ name: 'Ambazari Hill Repeats', days: 8, km: 6.7, mins: 41, hexes: 8 }].
map((r, i) => {
  const startTime = daysAgo(r.days);
  const endTime = new Date(startTime.getTime() + r.mins * 60000);
  return {
    _id: `demo-run-${i + 1}`,
    name: r.name,
    startTime: startTime.toISOString(),
    endTime: endTime.toISOString(),
    createdAt: endTime.toISOString(),
    totalDistance: r.km,
    averagePace: parseFloat((r.mins / r.km).toFixed(2)),
    territoriesCaptured: Array.from({ length: r.hexes }, (_, h) => `demo-hex-${i}-${h}`)
  };
});

const readState = () => {
  if (typeof window === 'undefined') return { extraRuns: [], deletedRunIds: [] };
  try {
    const raw = window.localStorage.getItem(STATE_KEY);
    const parsed = raw ? JSON.parse(raw) : null;
    return {
      extraRuns: parsed?.extraRuns ?? [],
      deletedRunIds: parsed?.deletedRunIds ?? []
    };
  } catch {
    return { extraRuns: [], deletedRunIds: [] };
  }
};

const writeState = (state) => {
  if (typeof window === 'undefined') return;
  try {
    window.localStorage.setItem(STATE_KEY, JSON.stringify(state));
  } catch {
    // Storage full or blocked — the demo still works for this page view.
  }
};

export const resetDemoState = () => {
  if (typeof window !== 'undefined') window.localStorage.removeItem(STATE_KEY);
};

const getRuns = () => {
  const { extraRuns, deletedRunIds } = readState();
  return [...extraRuns, ...SEED_RUNS].
  filter((r) => !deletedRunIds.includes(r._id)).
  sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt));
};

const getProfile = () => {
  const runs = getRuns();
  const totalDistance = runs.reduce((sum, r) => sum + (r.totalDistance || 0), 0);
  const territoriesOwned = runs.reduce(
    (sum, r) => sum + (r.territoriesCaptured?.length || 0),
    0
  );
  return {
    ...DEMO_USER,
    currentStreak: runs.length ? 4 : 0,
    totalDistance,
    territoriesOwned
  };
};

const getChallenges = () => {
  const runs = getRuns();
  const today = new Date().toDateString();
  const todaysKm = runs.
  filter((r) => new Date(r.createdAt).toDateString() === today).
  reduce((sum, r) => sum + (r.totalDistance || 0), 0);

  const build = (id, type, description, targetValue, currentValue) => ({
    _id: id,
    type,
    description,
    targetValue,
    currentValue: parseFloat(currentValue.toFixed(2)),
    isCompleted: currentValue >= targetValue
  });

  return [
  build('demo-ch-1', 'distance', 'Run 5 km today', 5, todaysKm),
  build('demo-ch-2', 'capture', 'Capture 3 new hexagons', 3, 2),
  build('demo-ch-3', 'defend', 'Restore 100 health on your territory', 100, 100)];

};

const getLeaderboard = () => {
  const me = getProfile();
  const rand = seeded(42);
  const rows = RIVALS.map((username, i) => ({
    _id: `demo-rival-${i + 1}`,
    username,
    territoriesOwned: Math.round(18 + rand() * 70),
    totalDistance: parseFloat((40 + rand() * 180).toFixed(1)),
    currentStreak: Math.round(rand() * 12)
  }));

  rows.push({
    _id: DEMO_USER._id,
    username: me.username,
    territoriesOwned: me.territoriesOwned,
    totalDistance: parseFloat(me.totalDistance.toFixed(1)),
    currentStreak: me.currentStreak
  });

  return rows.
  sort((a, b) => b.territoriesOwned - a.territoriesOwned).
  map((row, i) => ({ ...row, rank: i + 1 }));
};

const hexFeature = (lat, lng, ownerId, ownerName, health) => {
  const h3Index = latLngToCell(lat, lng, H3_RES);
  const boundary = cellToBoundary(h3Index).map(([bLat, bLng]) => [bLng, bLat]);
  boundary.push(boundary[0]);
  return {
    type: 'Feature',
    geometry: { type: 'Polygon', coordinates: [boundary] },
    properties: { h3Index, ownerId, ownerName, health }
  };
};

const getTerritories = () => {
  const rand = seeded(7);
  const seen = new Set();
  const features = [];

  const add = (lat, lng, ownerId, ownerName, health) => {
    const feature = hexFeature(lat, lng, ownerId, ownerName, health);
    if (seen.has(feature.properties.h3Index)) return;
    seen.add(feature.properties.h3Index);
    features.push(feature);
  };

  // A cluster owned by the guest, plus rival and neutral hexes around it.
  for (let dLat = -0.012; dLat <= 0.012; dLat += 0.004) {
    for (let dLng = -0.014; dLng <= 0.014; dLng += 0.004) {
      const roll = rand();
      const lat = CENTER.lat + dLat;
      const lng = CENTER.lng + dLng;
      if (roll < 0.4) {
        add(lat, lng, DEMO_USER._id, DEMO_USER.username, Math.round(60 + rand() * 40));
      } else if (roll < 0.75) {
        const rival = RIVALS[Math.floor(rand() * RIVALS.length)];
        add(lat, lng, `demo-rival-${rival}`, rival, Math.round(40 + rand() * 60));
      } else if (roll < 0.85) {
        add(lat, lng, 'neutral', 'Neutral', Math.round(10 + rand() * 30));
      }
    }
  }

  return { type: 'FeatureCollection', features };
};

const createRun = (body = {}) => {
  const state = readState();
  const now = new Date().toISOString();
  const run = {
    _id: `demo-run-local-${Date.now()}`,
    name: body.name || 'Untitled Run',
    startTime: body.startTime || now,
    endTime: body.endTime || now,
    createdAt: now,
    totalDistance: body.totalDistance || 0,
    averagePace: body.averagePace || 0,
    territoriesCaptured: Array.from(
      { length: Math.max(1, Math.round((body.totalDistance || 0) * 1.3)) },
      (_, i) => `demo-hex-local-${Date.now()}-${i}`
    )
  };
  writeState({ ...state, extraRuns: [run, ...state.extraRuns] });
  return run;
};

const deleteRun = (id) => {
  const state = readState();
  writeState({
    extraRuns: state.extraRuns.filter((r) => r._id !== id),
    deletedRunIds: [...new Set([...state.deletedRunIds, id])]
  });
  return { message: 'Run removed (demo)' };
};

/**
 * Resolve an API call against the local demo data.
 * Returns { status, data }, or null when the route has no demo equivalent.
 */
export const resolveDemoRequest = (method, url, body) => {
  const path = String(url || '').split('?')[0].replace(/\/+$/, '') || '/';
  const verb = String(method || 'get').toLowerCase();

  if (verb === 'get') {
    if (path === '/users/profile') return { status: 200, data: getProfile() };
    if (path === '/challenges') return { status: 200, data: getChallenges() };
    if (path === '/runs') return { status: 200, data: getRuns() };
    if (path === '/leaderboard') return { status: 200, data: getLeaderboard() };
    if (path === '/territories') return { status: 200, data: getTerritories() };
  }

  if (verb === 'post' && path === '/runs') {
    return { status: 201, data: createRun(body) };
  }

  if (verb === 'delete' && path.startsWith('/runs/')) {
    return { status: 200, data: deleteRun(path.slice('/runs/'.length)) };
  }

  if (verb === 'post' && path === '/territories/capture') {
    return { status: 200, data: { message: 'Captured (demo)' } };
  }

  return null;
};
