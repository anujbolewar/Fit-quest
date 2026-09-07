import express from 'express';
import Territory from '../models/Territory.js';
import { protect } from '../middleware/auth.js';

const router = express.Router();

// Optional auth - allows public access, attaches user if token present
const optionalAuth = (req, res, next) => next();

router.get('/', optionalAuth, async (req, res) => {
  try {
    const territories = await Territory.find({}).select('h3Index ownerId health geometry').lean().maxTimeMS(5000).read('secondaryPreferred').populate('ownerId', 'username');
    // Convert to GeoJSON FeatureCollection for Mapbox
    const features = territories.map(t => ({
      type: 'Feature',
      geometry: t.geometry,
      properties: {
        h3Index: t.h3Index,
        ownerId: t.ownerId ? t.ownerId._id : 'neutral',
        ownerName: t.ownerId ? t.ownerId.username : 'Neutral',
        health: t.health
      }
    }));
    res.json({ type: 'FeatureCollection', features });
  } catch (error) {
    res.status(500).json({ message: error.message });
  }
});

router.post('/capture', protect, async (req, res) => {
  try {
    const { h3Index, geometry } = req.body;
    if (typeof h3Index !== 'string' || !/^[0-9a-fA-F]{15}$/.test(h3Index)) {
      return res.status(400).json({ message: 'Invalid H3 index format' });
    }
    let territory = await Territory.findOne({ h3Index });
    if (!territory) {
      territory = await Territory.create({
        h3Index, ownerId: req.user.id, health: 100, geometry
      });
    } else {
      territory.ownerId = req.user.id;
      territory.health = 100;
      territory.lastCapturedAt = Date.now();
      await territory.save();
    }
    res.json(territory);
  } catch (error) {
    res.status(500).json({ message: error.message });
  }
});

export{router as territoryRoutes};
export default router;
