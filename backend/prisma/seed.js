// Seed script. Safe to run more than once:
// - the admin user is upserted (updated if it already exists)
// - centers/people/attendance are only created when no centers exist yet
//
// Run with: npx prisma db seed   (from the backend folder)

require('dotenv').config();
const bcrypt = require('bcryptjs');
const prisma = require('../src/db');

const CENTER_NAMES = ['Central', 'North', 'East'];

// 24 realistic names: 8 per center.
const NAMES = [
  // Central
  'Amina Yusuf', 'Daniel Okoro', 'Grace Mensah', 'Kwame Asante',
  'Fatima Noor', 'Peter Okafor', 'Ruth Njeri', 'Samuel Adeyemi',
  // North
  'Ibrahim Musa', 'Chinwe Eze', 'John Banda', 'Zainab Ali',
  'Emmanuel Kiptoo', 'Esther Wanjiru', 'Michael Osei', 'Aisha Diallo',
  // East
  'Tunde Bakare', 'Ngozi Obi', 'David Mwangi', 'Halima Said',
  'Joseph Ntamack', 'Mercy Achieng', 'Oluwaseun Adebayo', 'Sarah Kimani',
];

// Last 6 days including today, as Date objects at UTC midnight.
function lastSixDays() {
  const days = [];
  const now = new Date();
  for (let i = 5; i >= 0; i--) {
    days.push(new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate() - i)));
  }
  return days;
}

async function seedAdmin() {
  const username = process.env.ADMIN_USERNAME;
  const password = process.env.ADMIN_PASSWORD;
  if (!username || !password) {
    throw new Error('ADMIN_USERNAME and ADMIN_PASSWORD must be set in .env');
  }
  const passwordHash = await bcrypt.hash(password, 10);
  await prisma.user.upsert({
    where: { username },
    update: { passwordHash, role: 'ADMIN' },
    create: { username, passwordHash, role: 'ADMIN' },
  });
  console.log(`Admin user "${username}" is ready.`);
}

async function seedData() {
  const centerCount = await prisma.center.count();
  if (centerCount > 0) {
    console.log('Centers already exist - skipping people and attendance.');
    return;
  }

  const days = lastSixDays();

  for (let c = 0; c < CENTER_NAMES.length; c++) {
    const center = await prisma.center.create({
      data: { name: CENTER_NAMES[c], location: `${CENTER_NAMES[c]} district` },
    });

    for (let p = 0; p < 8; p++) {
      const fullName = NAMES[c * 8 + p];
      const person = await prisma.person.create({
        data: { fullName, centerId: center.id },
      });

      // One record per day, present about 70% of the time.
      for (const date of days) {
        await prisma.attendanceRecord.create({
          data: {
            personId: person.id,
            date,
            present: Math.random() < 0.7,
          },
        });
      }
    }
    console.log(`Created center "${center.name}" with 8 people.`);
  }
  console.log('Seed data created.');
}

async function main() {
  await seedAdmin();
  await seedData();
}

main()
  .catch((err) => {
    console.error(err);
    process.exit(1);
  })
  .finally(async () => {
    await prisma.$disconnect();
  });
