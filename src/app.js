const express = require('express');
const { db } = require('./models');
const routes = require('./routes/v1');
const { handleError } = require('./middlewares/errors.middleware');

function createApp() {
  const app = express();
  app.disable('x-powered-by');
  app.use(express.json({ limit: '32kb' }));

  app.get('/health', async (_req, res) => {
    try {
      await db.sequelize.authenticate();
      return res.json({ status: 'UP', database: 'Connected' });
    } catch {
      return res.status(503).json({ status: 'DOWN', message: 'Database belum siap.' });
    }
  });

  app.use('/api/v1', routes);
  app.use((_req, res) => res.status(404).json({ success: false, message: 'Endpoint tidak ditemukan.' }));
  app.use(handleError);
  return app;
}

module.exports = createApp;
