// One shared Prisma client for the whole backend.
// Reusing a single instance avoids opening too database connections.

const { PrismaClient } = require('@prisma/client');

const prisma = new PrismaClient();

module.exports = prisma;
