// Auth routes: POST /api/auth/login and GET /api/auth/me.

const router = require('express').Router();
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { z } = require('zod');
const prisma = require('../db');
const { requireAdmin } = require('../middleware/auth');

// Login body must be { username: string, password: string }.
const loginSchema = z.object({
  username: z.string().min(1),
  password: z.string().min(1),
});

// POST /api/auth/login -> { token, username, role }
router.post('/login', async (req, res, next) => {
  try {
    const parsed = loginSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'username and password are required' });
    }
    const { username, password } = parsed.data;

    const user = await prisma.user.findUnique({ where: { username } });
    if (!user) {
      // Same message for unknown user and wrong password.
      return res.status(401).json({ error: 'Invalid username or password' });
    }

    const passwordOk = await bcrypt.compare(password, user.passwordHash);
    if (!passwordOk) {
      return res.status(401).json({ error: 'Invalid username or password' });
    }

    // Token payload is { sub: user.id, role }. Valid for 12 hours.
    const token = jwt.sign(
      { sub: user.id, role: user.role },
      process.env.JWT_SECRET,
      { expiresIn: '12h' }
    );

    return res.status(200).json({ token, username: user.username, role: user.role });
  } catch (err) {
    return next(err);
  }
});

// GET /api/auth/me -> { username, role } for the logged-in admin.
router.get('/me', requireAdmin, async (req, res, next) => {
  try {
    const user = await prisma.user.findUnique({ where: { id: req.user.sub } });
    if (!user) {
      return res.status(401).json({ error: 'Invalid or expired token' });
    }
    return res.json({ username: user.username, role: user.role });
  } catch (err) {
    return next(err);
  }
});

module.exports = router;
