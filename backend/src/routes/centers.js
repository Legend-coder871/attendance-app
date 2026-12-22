// Center routes. GET is public; the rest need an admin token.

const router = require('express').Router();
const { z } = require('zod');
const prisma = require('../db');
const { requireAdmin } = require('../middleware/auth');

// Fields we return in every response.
const centerSelect = {
  id: true,
  name: true,
  location: true,
  createdAt: true,
  updatedAt: true,
};

const createSchema = z.object({
  name: z.string().trim().min(1),
  location: z.string().optional(),
});

const updateSchema = z.object({
  name: z.string().trim().min(1).optional(),
  location: z.string().optional(),
});

// Case-insensitive name lookup among non-deleted centers.
// excludeId lets an update ignore its own record.
async function nameTaken(name, excludeId) {
  const found = await prisma.center.findFirst({
    where: {
      deletedAt: null,
      name: { equals: name, mode: 'insensitive' },
      ...(excludeId ? { id: { not: excludeId } } : {}),
    },
    select: { id: true },
  });
  return found !== null;
}

// GET /api/centers - public list of non-deleted centers, sorted by name.
router.get('/', async (req, res, next) => {
  try {
    const centers = await prisma.center.findMany({
      where: { deletedAt: null },
      orderBy: { name: 'asc' },
      select: centerSelect,
    });
    return res.json(centers);
  } catch (err) {
    return next(err);
  }
});

// POST /api/centers - create a center (admin only).
router.post('/', requireAdmin, async (req, res, next) => {
  try {
    const parsed = createSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'name is required and must not be empty' });
    }
    const { name, location } = parsed.data;

    if (await nameTaken(name)) {
      return res.status(409).json({ error: `A center named "${name}" already exists` });
    }

    const center = await prisma.center.create({
      data: { name, location },
      select: centerSelect,
    });
    return res.status(201).json(center);
  } catch (err) {
    return next(err);
  }
});

// PUT /api/centers/:id - rename / move a center (admin only).
router.put('/:id', requireAdmin, async (req, res, next) => {
  try {
    const parsed = updateSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'name must be a non-empty string' });
    }
    const { id } = req.params;

    const existing = await prisma.center.findFirst({
      where: { id, deletedAt: null },
      select: { id: true },
    });
    if (!existing) {
      return res.status(404).json({ error: 'Center not found' });
    }

    const data = {};
    if (parsed.data.name !== undefined) data.name = parsed.data.name;
    if (parsed.data.location !== undefined) data.location = parsed.data.location;

    if (data.name !== undefined && (await nameTaken(data.name, id))) {
      return res.status(409).json({ error: `A center named "${data.name}" already exists` });
    }

    const center = await prisma.center.update({
      where: { id },
      data,
      select: centerSelect,
    });
    return res.status(200).json(center);
  } catch (err) {
    return next(err);
  }
});

// DELETE /api/centers/:id - soft delete the center, its people and their records.
router.delete('/:id', requireAdmin, async (req, res, next) => {
  try {
    const { id } = req.params;

    const existing = await prisma.center.findFirst({
      where: { id, deletedAt: null },
      select: { id: true },
    });
    if (!existing) {
      return res.status(404).json({ error: 'Center not found' });
    }

    const now = new Date();
    await prisma.$transaction(async (tx) => {
      // Attendance records of all non-deleted people in this center.
      const people = await tx.person.findMany({
        where: { centerId: id, deletedAt: null },
        select: { id: true },
      });
      const personIds = people.map((p) => p.id);
      if (personIds.length > 0) {
        await tx.attendanceRecord.updateMany({
          where: { personId: { in: personIds }, deletedAt: null },
          data: { deletedAt: now },
        });
        await tx.person.updateMany({
          where: { centerId: id, deletedAt: null },
          data: { deletedAt: now },
        });
      }
      await tx.center.update({
        where: { id },
        data: { deletedAt: now },
      });
    });

    return res.json({ success: true });
  } catch (err) {
    return next(err);
  }
});

module.exports = router;
