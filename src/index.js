const createApp = require('./app');
const { signingKey } = require('./config/jwt');
const { connectDB } = require('./models');

async function start() {
  signingKey();
  const port = Number(process.env.PORT || 3000);
  if (!Number.isInteger(port) || port < 1 || port > 65535) {
    throw new Error('PORT harus berupa angka yang valid.');
  }
  await connectDB();
  createApp().listen(port, () => console.log(`TernakKU API berjalan pada port ${port}.`));
}

start().catch(() => {
  console.error('Backend gagal dijalankan. Periksa JWT_SECRET, PORT, dan koneksi MySQL di .env.');
  process.exitCode = 1;
});
