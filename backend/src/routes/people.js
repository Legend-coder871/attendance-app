// People routes. GET is public; the rest need an admin token.

const router = require('express').Router();
const { z } = require('zod');
const prisma = require('../db');
const { requireAdmin } = require('../middleware/auth');

// Fields we return in every response.
const personSelect = {
  id: true,
  fullName: true,
  centerId: true,
  createdAt: true,
  updatedAt: true,
};

const listQuerySchema = z.object({
  centerId: z.string().optional(),
});

const createSchema = z.object({
  fullName: z.string().trim().min(1),
  centerId: z.string().min(1),
});

const updateSchema = z.object({
  fullName: z.string().trim().min(1).optional(),
  centerId: z.string().min(1).optional(),
});

// A center must exist and not be soft-deleted.
async function centerExists(centerId) {
  const found = await prisma.center.findFirst({
    where: { id: centerId, deletedAt: null },
    select: { id: true },
  });
  return found !== null;
}

// GET /api/people - public list, newest names first, optional ?centerId=.
router.get('/', async (req, res, next) => {
  try {
    const parsed = listQuerySchema.safeParse(req.query);
    if (!parsed.success) {
      return res.status(400).json({ error: 'centerId must be a string' });
    }

    const where = {
      deletedAt: null,
      // Hide people whose center was soft-deleted.
      center: { deletedAt: null },
    };
    if (parsed.data.centerId) {
      where.centerId = parsed.data.centerId;
    }

    const people = await prisma.person.findMany({
      where,
      orderBy: { fullName: 'asc' },
      select: personSelect,
    });
    return res.json(people);
  } catch (err) {
    return next(err);
  }
});

// POST /api/people - create a person (admin only).
router.post('/', requireAdmin, async (req, res, next) => {
  try {
    const parsed = createSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'fullName and centerId are required' });
    }
    const { fullName, centerId } = parsed.data;

    if (!(await centerExists(centerId))) {
      return res.status(404).json({ error: 'Center not found' });
    }

    const person = await prisma.person.create({
      data: { fullName, centerId },
      select: personSelect,
    });
    return res.status(201).json(person);
  } catch (err) {
    return next(err);
  }
});

// PUT /api/people/:id - rename / move a person (admin only).
router.put('/:id', requireAdmin, async (req, res, next) => {
  try {
    const parsed = updateSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'fullName must be a non-empty string' });
    }
    const { id } = req.params;

    const existing = await prisma.person.findFirst({
      where: { id, deletedAt: null },
      select: { id: true },
    });
    if (!existing) {
      return res.status(404).json({ error: 'Person not found' });
    }

    const data = {};
    if (parsed.data.fullName !== undefined) data.fullName = parsed.data.fullName;
    if (parsed.data.centerId !== undefined) {
      if (!(await centerExists(parsed.data.centerId))) {
        return res.status(404).json({ error: 'Center not found' });
      }
      data.centerId = parsed.data.centerId;
    }

    const person = await prisma.person.update({
      where: { id },
      data,
      select: personSelect,
    });
    return res.status(200).json(person);
  } catch (err) {
    return next(err);
  }
});

// DELETE /api/people/:id - soft delete the person and their attendance records.
router.delete('/:id', requireAdmin, async (req, res, next) => {
  try {
    const { id } = req.params;

    const existing = await prisma.person.findFirst({
      where: { id, deletedAt: null },
      select: { id: true },
    });
    if (!existing) {
      return res.status(404).json({ error: 'Person not found' });
    }

    const now = new Date();
    await prisma.$transaction([
      prisma.attendanceRecord.updateMany({
        where: { personId: id, deletedAt: null },
        data: { deletedAt: now },
      }),
      prisma.person.update({
        where: { id },
        data: { deletedAt: now },
      }),
    ]);

    return res.json({ success: true });
  } catch (err) {
    return next(err);
  }
});

module.exports = router;
