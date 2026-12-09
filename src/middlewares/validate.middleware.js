const { validationResult } = require('express-validator');

function validate(req, res, next) {
  const errors = validationResult(req);
  if (errors.isEmpty()) return next();
  return res.status(400).json({
    success: false,
    message: 'Periksa input yang dikirim.',
    errors: errors.array({ onlyFirstError: true }).map(({ path, msg }) => ({ path, msg }))
  });
}

module.exports = validate;
