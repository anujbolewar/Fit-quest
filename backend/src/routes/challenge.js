import express from 'express';
import Challenge from '../models/Challenge.js';

const router = express.Router();

router.get('/', async (req, res) => {
  try {
    const now = new Date();
    const challenges = await Challenge.find({ expiresAt: { $gt: now } }).setOptions({ sanitizeFilter: false });
    res.json(challenges);
  } catch (error) {
    res.status(500).json({ message: error.message });
  }
});

export default router;
