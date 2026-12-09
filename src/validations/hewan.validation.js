const { body, header, param, query } = require('express-validator');

const fields = ['nama', 'jenis', 'harga', 'tanggal_lahir', 'status'];
const validId = param('id')
  .isInt({ min: 1, max: 2147483647 }).withMessage('ID hewan tidak valid.').toInt();

const validateText = (field, label, optional) => {
  const chain = body(field);
  if (optional) chain.optional();
  return chain.isString().withMessage(`${label} wajib diisi.`).bail()
    .trim().isLength({ min: 1, max: 255 }).withMessage(`${label} harus berisi 1–255 karakter.`);
};

const price = (optional) => {
  const chain = body('harga');
  if (optional) chain.optional();
  return chain.custom(value => typeof value === 'number' || typeof value === 'string')
    .withMessage('Harga harus berupa bilangan bulat positif.').bail()
    .isInt({ min: 1, max: 2147483647 }).withMessage('Harga harus berupa bilangan bulat positif.').toInt();
};

const tanggal = () => body('tanggal_lahir').optional()
  .custom((value) => {
    if (value === null) return true;
    if (typeof value !== 'string' || !/^[1-9]\d{3}-\d{2}-\d{2}$/.test(value)) return false;
    const parsed = new Date(`${value}T00:00:00.000Z`);
    return !Number.isNaN(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value;
  }).withMessage('Tanggal lahir harus berupa tanggal valid dengan format YYYY-MM-DD.');

const status = () => body('status').optional()
  .isString().withMessage('Status hewan tidak valid.').bail()
  .isIn(['tersedia', 'terjual']).withMessage('Status hewan tidak valid.');

const hewanFields = (optional) => [
  validateText('nama', 'Nama hewan', optional),
  validateText('jenis', 'Jenis hewan', optional),
  price(optional),
  tanggal(),
  status()
];

exports.validId = validId;
exports.search = query('q').optional()
  .isString().withMessage('Kata kunci harus berupa teks.').bail().trim()
  .isLength({ max: 100 }).withMessage('Kata kunci maksimal 100 karakter.');
exports.create = [
  ...hewanFields(false),
  header('idempotency-key').optional().isUUID(4).withMessage('ID permintaan tidak valid.')
];
exports.update = [
  validId,
  ...hewanFields(true),
  body().custom(value => value != null && fields.some(field => Object.hasOwn(value, field)))
    .withMessage('Isi setidaknya satu kolom yang akan diubah.')
];
exports.payload = (bodyData) => Object.fromEntries(
  fields.filter(field => Object.hasOwn(bodyData ?? {}, field)).map(field => [field, bodyData[field]])
);
