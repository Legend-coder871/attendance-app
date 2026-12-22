// Date helpers. All dates are handled in UTC and stored as "YYYY-MM-DD".

// Date -> "YYYY-MM-DD" (UTC).
function toDateString(date) {
  return date.toISOString().slice(0, 10);
}

// "YYYY-MM-DD" -> Date at UTC midnight. Throws on bad input.
function parseDateString(str) {
  if (typeof str !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(str)) {
    throw new Error(`Invalid date "${str}". Expected format YYYY-MM-DD.`);
  }
  const date = new Date(`${str}T00:00:00.000Z`);
  // Catches impossible dates like 2026-02-31, which JS would roll over.
  if (Number.isNaN(date.getTime()) || toDateString(date) !== str) {
    throw new Error(`Invalid date "${str}". Expected a real calendar date.`);
  }
  return date;
}

module.exports = { toDateString, parseDateString };
