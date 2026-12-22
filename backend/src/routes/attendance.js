// Attendance routes. GET is public; writes need an admin token.

const router = require('express').Router();
const { z } = require('zod');
const prisma = require('../db');
const { requireAdmin } = require('../middleware/auth');
const { toDateString, parseDateString } = require('../utils/dates');

// True when the string is a real YYYY-MM-DD date.
function isValidDateString(str) {
  try {
    parseDateString(str);
    return true;
  } catch (err) {
    return false;
  }
}

const listQuerySchema = z.object({
  date: z.string().refine(isValidDateString, 'Invalid date').optional(),
  from: z.string().refine(isValidDateString, 'Invalid date').optional(),
  to: z.string().refine(isValidDateString, 'Invalid date').optional(),
  centerId: z.string().optional(),
});

const bulkSchema = z.object({
  date: z.string().refine(isValidDateString, 'Invalid date'),
  records: z
    .array(
      z.object({
        personId: z.string().min(1),
        present: z.boolean(),
      })
    )
    .min(1),
});

// Records only count when the person AND their center are still active.
const activeRecordWhere = {
  deletedAt: null,
  person: { deletedAt: null, center: { deletedAt: null } },
};

// GET /api/attendance - public list with optional date / range / center filters.
router.get('/', async (req, res, next) => {
  try {
    const parsed = listQuerySchema.safeParse(req.query);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Invalid date. Expected YYYY-MM-DD.' });
    }
    const { date, from, to, centerId } = parsed.data;

    const where = { ...activeRecordWhere };

    if (date) {
      where.date = parseDateString(date);
    }
    if (from || to) {
      where.date = {};
      if (from) where.date.gte = parseDateString(from);
      if (to) where.date.lte = parseDateString(to);
    }
    if (centerId) {
      where.person = { ...where.person, centerId };
    }

    const records = await prisma.attendanceRecord.findMany({
      where,
      orderBy: [{ date: 'desc' }, { personId: 'asc' }],
      select: { id: true, personId: true, date: true, present: true, updatedAt: true },
    });

    // Dates go out as "YYYY-MM-DD" strings.
    return res.json(
      records.map((r) => ({
        id: r.id,
        personId: r.personId,
        date: toDateString(r.date),
        present: r.present,
        updatedAt: r.updatedAt,
      }))
    );
  } catch (err) {
    return next(err);
  }
});

// POST /api/attendance/bulk - save one day's marks for many people.
router.post('/bulk', requireAdmin, async (req, res, next) => {
  try {
    const parsed = bulkSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'date (YYYY-MM-DD) and a non-empty records array are required' });
    }
    const { records } = parsed.data;
    const date = parseDateString(parsed.data.date);

    // Every person must exist and not be soft-deleted - check BEFORE writing.
    const personIds = [...new Set(records.map((r) => r.personId))];
    const people = await prisma.person.findMany({
      where: { id: { in: personIds }, deletedAt: null },
      select: { id: true },
    });
    if (people.length !== personIds.length) {
      return res.status(404).json({ error: 'One or more people were not found' });
    }

    // One transaction: all records are saved or none of them are.
    await prisma.$transaction(
      records.map((r) =>
        prisma.attendanceRecord.upsert({
          // Unique key is (personId, date).
          where: { personId_date: { personId: r.personId, date } },
          update: { present: r.present, deletedAt: null }, // restore if soft-deleted
          create: { personId: r.personId, date, present: r.present },
        })
      )
    );

    return res.status(200).json({ date: parsed.data.date, saved: records.length });
  } catch (err) {
    return next(err);
  }
});

// DELETE /api/attendance/:id - soft delete a single record.
router.delete('/:id', requireAdmin, async (req, res, next) => {
  try {
    const { id } = req.params;

    const existing = await prisma.attendanceRecord.findFirst({
      where: { id, deletedAt: null },
      select: { id: true },
    });
    if (!existing) {
      return res.status(404).json({ error: 'Attendance record not found' });
    }

    await prisma.attendanceRecord.update({
      where: { id },
      data: { deletedAt: new Date() },
    });

    return res.json({ success: true });
  } catch (err) {
    return next(err);
  }
});

module.exports = router;
