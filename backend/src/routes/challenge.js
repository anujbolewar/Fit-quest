import express from 'express';
import Challenge from '../models/Challenge.js';

const router = express.Router();

router.get('/', async (req, res) => {
  try {
    // NOTE: uses aggregate because global sanitizeFilter wraps $gt in $eq on find() filters
    const challenges = await Challenge.aggregate([
      { $match: { expiresAt: { $gt: new Date() } } }
    ]);
    res.json(challenges);
  } catch (error) {
    res.status(500).json({ message: error.message });
  }
});

export default router;
