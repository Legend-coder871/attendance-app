// Builds the Express app. Kept separate from server.js so tests can import it
// without starting a listener.

const express = require('express');
const cors = require('cors');
const prisma = require('./db');
const authRoutes = require('./routes/auth');
const centerRoutes = require('./routes/centers');
const peopleRoutes = require('./routes/people');
const attendanceRoutes = require('./routes/attendance');
const syncRoutes = require('./routes/sync');

const app = express();

// Read JSON request bodies.
app.use(express.json());

// Allow requests from the Android app / other origins.
app.use(cors());

// Health check: also proves the database is reachable.
app.get('/api/health', async (req, res) => {
  try {
    await prisma.$queryRaw`SELECT 1`;
    res.json({ status: 'ok', db: 'connected' });
  } catch (err) {
    console.error(err);
    res.status(500).json({ status: 'error', db: 'disconnected' });
  }
});

// Auth routes: POST /api/auth/login, GET /api/auth/me.
app.use('/api/auth', authRoutes);

// Center routes: GET is public, the rest need an admin token.
app.use('/api/centers', centerRoutes);

// People routes: GET is public, the rest need an admin token.
app.use('/api/people', peopleRoutes);

// Attendance routes: GET is public, writes need an admin token.
app.use('/api/attendance', attendanceRoutes);

// Sync route: public, used by the app to download changes.
app.use('/api/sync', syncRoutes);

// 404 for any path we do not know about. Always JSON.
app.use((req, res) => {
  res.status(404).json({ error: 'Not found' });
});

// Global error handler. Express calls this when a handler throws.
// Always returns JSON: { "error": "<message>" }.
app.use((err, req, res, next) => {
  const status = err.status || 500;
  const message = err.message || 'Internal server error';
  console.error(err);
  res.status(status).json({ error: message });
});

module.exports = app;
