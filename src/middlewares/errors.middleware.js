const { UniqueConstraintError, ValidationError } = require('sequelize');
const ApiError = require('../errors/api-error');

const asyncRoute = (action) => (req, res, next) =>
  Promise.resolve(action(req, res)).catch(next);

function handleError(error, _req, res, next) {
  if (res.headersSent) return next(error);

  if (error instanceof ApiError) {
    return res.status(error.status).json({ success: false, message: error.message });
  }
  if (error.type === 'entity.parse.failed') {
    return res.status(400).json({ success: false, message: 'Format JSON tidak valid.' });
  }
  if (error.type === 'entity.too.large') {
    return res.status(413).json({ success: false, message: 'Ukuran request terlalu besar.' });
  }
  if (error instanceof UniqueConstraintError) {
    return res.status(409).json({ success: false, message: 'Data sudah terdaftar.' });
  }
  if (error instanceof ValidationError) {
    return res.status(400).json({ success: false, message: 'Periksa data yang dikirim.' });
  }

  console.error('Terjadi kesalahan internal saat memproses request.');
  return res.status(500).json({ success: false, message: 'Server sedang bermasalah.' });
}

module.exports = { asyncRoute, handleError };
