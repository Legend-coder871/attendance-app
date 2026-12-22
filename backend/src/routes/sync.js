// Sync endpoint: lets the Android app pull everything it is missing.
// Public (no token) because the app also syncs before anyone logs in.

const router = require('express').Router();
const { z } = require('zod');
const prisma = require('../db');
const { toDateString } = require('../utils/dates');

const syncQuerySchema = z.object({
  since: z.string().optional(),
});

// Full sync select (same fields in both modes).
const centerSelect = { id: true, name: true, location: true, updatedAt: true, deletedAt: true };
const personSelect = { id: true, fullName: true, centerId: true, updatedAt: true, deletedAt: true };
const recordSelect = { id: true, personId: true, date: true, present: true, updatedAt: true, deletedAt: true };

// GET /api/sync?since=<ISO timestamp>
router.get('/', async (req, res, next) => {
  try {
    // Capture serverTime BEFORE any query. Rows written while we query will
    // have updatedAt > serverTime, so the client can safely pass serverTime
    // as the next "since" without missing anything.
    const serverTime = new Date();

    const parsed = syncQuerySchema.safeParse(req.query);
    if (!parsed.success) {
      return res.status(400).json({ error: 'since must be a string' });
    }

    let since = null;
    if (parsed.data.since !== undefined) {
      since = new Date(parsed.data.since);
      if (Number.isNaN(since.getTime())) {
        return res.status(400).json({ error: 'Invalid since. Expected an ISO timestamp.' });
      }
    }

    if (since === null) {
      // Full sync: only live rows (deleted center hides its people too).
      const [centers, people, attendance] = await Promise.all([
        prisma.center.findMany({
          where: { deletedAt: null },
          select: centerSelect,
        }),
        prisma.person.findMany({
          where: { deletedAt: null, center: { deletedAt: null } },
          select: personSelect,
        }),
        prisma.attendanceRecord.findMany({
          where: { deletedAt: null, person: { deletedAt: null } },
          select: recordSelect,
        }),
      ]);

      return res.json({
        serverTime: serverTime.toISOString(),
        centers,
        people,
        attendance: attendance.map((r) => ({ ...r, date: toDateString(r.date) })),
      });
    }

    // Delta sync: everything changed since the given time, soft-deleted rows
    // included so the app can remove them locally.
    const changed = { updatedAt: { gt: since } };
    const [centers, people, attendance] = await Promise.all([
      prisma.center.findMany({ where: changed, select: centerSelect }),
      prisma.person.findMany({ where: changed, select: personSelect }),
      prisma.attendanceRecord.findMany({ where: changed, select: recordSelect }),
    ]);

    return res.json({
      serverTime: serverTime.toISOString(),
      centers,
      people,
      attendance: attendance.map((r) => ({ ...r, date: toDateString(r.date) })),
    });
  } catch (err) {
    return next(err);
  }
});

module.exports = router;
