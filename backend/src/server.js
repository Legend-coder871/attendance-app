// Entry point: load environment variables, start the HTTP server.

require('dotenv').config();

const app = require('./app');

const port = process.env.PORT || 3000;

// Bind to 0.0.0.0 so the Android emulator can reach the laptop.
app.listen(port, '0.0.0.0', () => {
  console.log(`Server listening on http://0.0.0.0:${port}`);
});
