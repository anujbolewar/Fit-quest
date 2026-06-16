import express from 'express';
import jwt from 'jsonwebtoken';
import User from '../models/User.js';
import { protect } from '../middleware/auth.js';

const router = express.Router();

const generateToken = (id) => {
  return jwt.sign({ id }, process.env.JWT_SECRET, { expiresIn: '15m', algorithm: 'HS256' });
};

router.post('/register', async (req, res) => {
  try {
    const { username:raw, email, password } = req.body;
    const username = raw.trim().replace(/[<>]/g,'');
    if (typeof email !== 'string' || typeof password !== 'string' || typeof username !== 'string') {
      return res.status(400).json({ message: 'Invalid input types' });
    }
    if (!email || !password || !username) {
      return res.status(400).json({ message: 'All fields are required' });
    }
    if (password.length < 6) {
      return res.status(400).json({ message: 'Password must be at least 6 characters' });
    }
    const userExists = await User.findOne({ email });
    if (userExists) return res.status(400).json({ message: 'User already exists' });
    const user = await User.create({ username, email, passwordHash: password });
    if (user) {
      res.status(201).json({
        _id: user.id, username: user.username, email: user.email, token: generateToken(user.id)
      });
    } else {
      res.status(400).json({ message: 'Invalid user data' });
    }
  } catch (error) { console.error(error); res.status(500).json({ message: 'Server error' }); }
});

router.post('/login', async (req, res) => {
  try {
    const { email, password } = req.body;
    if (typeof email !== 'string' || typeof password !== 'string') {
      return res.status(400).json({ message: 'Invalid input' });
    }
    const user = await User.findOne({ email }).select('+passwordHash').lean().maxTimeMS(3000);
    if (user && (await user.matchPassword(password))) {
      res.json({
        _id: user.id, username: user.username, email: user.email, token: generateToken(user.id)
      });
    } else {
      res.status(401).json({ message: 'Invalid email or password' });
    }
  } catch (error) { res.status(500).json({ message: error.message }); }
});

router.get('/profile', protect, async (req, res) => {
  try {
    const user = await User.findById(req.user.id);
    if (user) res.json(user); else res.status(404).json({ message: 'User not found' });
  } catch (error) { res.status(500).json({ message: error.message }); }
});

export{router as userRoutes};
export default router;
