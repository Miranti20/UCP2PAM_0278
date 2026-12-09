const { body } = require('express-validator');

const email = () => body('email')
  .isString().withMessage('Email wajib diisi.').bail()
  .trim().isEmail().withMessage('Format email tidak valid.').bail()
  .isLength({ max: 255 }).withMessage('Email maksimal 255 karakter.').bail()
  .normalizeEmail();

const password = (min) => body('password')
  .isString().withMessage('Kata sandi wajib diisi.').bail()
  .custom(value => value.trim().length >= min && Buffer.byteLength(value, 'utf8') <= 72)
  .withMessage(min === 1 ? 'Kata sandi tidak valid.' : 'Kata sandi minimal 8 karakter dan maksimal 72 byte.');

exports.login = [email(), password(1)];
exports.register = [
  body('username').isString().withMessage('Username wajib diisi.').bail()
    .trim().isLength({ min: 3, max: 255 }).withMessage('Username harus berisi 3–255 karakter.').bail()
    .matches(/^\S+$/).withMessage('Username tidak boleh mengandung spasi.'),
  email(),
  password(8)
];
