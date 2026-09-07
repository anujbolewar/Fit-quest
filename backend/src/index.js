import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';
import dotenv from 'dotenv';
import mongoose from 'mongoose';
import connectDB from './config/db.js';
import userRoutes from './routes/user.js';
import territoryRoutes from './routes/territory.js';
import runRoutes from './routes/run.js';
import challengeRoutes from './routes/challenge.js';
import leaderboardRoutes from './routes/leaderboard.js';
import { startDecayJob } from './jobs/decayJob.js';

dotenv.config();

connectDB();

const app = express();
const PORT = process.env.PORT || 5000;

app.use(helmet({contentSecurityPolicy:{directives:{defaultSrc:["'self'"]}},crossOriginEmbedderPolicy:true}));

app.use(cors({methods:['GET','POST','PUT','PATCH','DELETE','OPTIONS'],allowedHeaders:['Content-Type','Authorization'],
  origin: process.env.NODE_ENV === 'production'
    ? ['https://fitquest.vercel.app', 'https://fitquest-web-production.up.railway.app', ...(process.env.FRONTEND_URL ? [process.env.FRONTEND_URL] : [])]
    : ['http://localhost:3000', 'http://localhost:3001'],
  credentials: true
}));

app.use(express.json({ limit: '1mb', strict: true }));

const globalLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 200,
  standardHeaders: true,
  legacyHeaders: false,
  message: { message: 'Too many requests, please try again later.' }
});
app.set('trust proxy',1);
app.use(globalLimiter);

const loginLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 10,
  message: { message: 'Too many login attempts, please try again later.' }
});
app.use('/api/users/login', loginLimiter);

app.use('/api/users', userRoutes);
app.use('/api/territories', territoryRoutes);
app.use('/api/runs', runRoutes);
app.use('/api/challenges', challengeRoutes);
app.use('/api/leaderboard', leaderboardRoutes);

app.get('/api/health', (req, res) => {
  res.json({ status: 'ok', version: '1.0.0', db: mongoose.connection.readyState===1?'connected':'disconnected', uptime: process.uptime(), message: 'FitQuest Backend API is running' });
});

app.use((err, req, res, next) => {
  console.error(err.stack);
  res.status(500).json({ message: 'Internal server error' });
});

const server = app.listen(PORT, () => {
  server.keepAliveTimeout=65000;
  server.headersTimeout=66000;
  console.log(`Server is running on port ${PORT}`);
  startDecayJob();
});
