const jwt = require('jsonwebtoken');
const { verifyAccessToken } = require('../config/jwt');

function authenticate(req, res, next) {
  const header = req.get('Authorization');
  const match = typeof header === 'string' && /^Bearer ([^\s,]+)$/i.exec(header);
  if (!match) {
    res.set('WWW-Authenticate', 'Bearer');
    return res.status(401).json({ success: false, message: 'Token autentikasi wajib dikirim.' });
  }

  try {
    req.user = verifyAccessToken(match[1]);
  } catch (error) {
    if (!(error instanceof jwt.JsonWebTokenError) &&
        !(error instanceof jwt.TokenExpiredError) &&
        !(error instanceof jwt.NotBeforeError)) return next(error);
    res.set('WWW-Authenticate', 'Bearer error="invalid_token"');
    return res.status(401).json({ success: false, message: 'Token tidak valid atau kedaluwarsa.' });
  }
  return next();
}

function authorize(scope) {
  return (req, res, next) => {
    if (!Array.isArray(req.user.scope) || !req.user.scope.includes(scope)) {
      res.set('WWW-Authenticate', 'Bearer error="insufficient_scope"');
      return res.status(403).json({ success: false, message: 'Akses katalog tidak diizinkan.' });
    }
    return next();
  };
}

module.exports = { authenticate, authorize };
