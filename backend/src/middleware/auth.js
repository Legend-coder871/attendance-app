// Checks that the request carries a valid admin JWT.

const jwt = require('jsonwebtoken');

function requireAdmin(req, res, next) {
  const header = req.headers.authorization || '';
  const [scheme, token, extra] = header.split(' ');

  if (scheme !== 'Bearer' || !token || extra) {
    return res.status(401).json({ error: 'Missing or malformed Authorization header' });
  }

  let payload;
  try {
    payload = jwt.verify(token, process.env.JWT_SECRET);
  } catch (err) {
    // Invalid signature or expired token.
    return res.status(401).json({ error: 'Invalid or expired token' });
  }

  if (payload.role !== 'ADMIN') {
    return res.status(403).json({ error: 'Admin access required' });
  }

  // Make the payload available to the route handler.
  req.user = payload;
  next();
}

module.exports = { requireAdmin };
