const jwt = require('jsonwebtoken');

const CATALOG_READ = 'katalog:read';
const CATALOG_WRITE = 'katalog:write';
const issuer = 'ternakku-api';
const audience = 'ternakku-mobile';
const algorithm = 'HS256';

function signingKey() {
  const key = process.env.JWT_SECRET;
  if (!key || Buffer.byteLength(key, 'utf8') < 32) {
    throw new Error('JWT_SECRET harus diisi dengan nilai acak minimal 32 byte.');
  }
  return key;
}

function issueAccessToken(user) {
  return jwt.sign(
    { id: user.id, username: user.username, scope: [CATALOG_READ, CATALOG_WRITE] },
    signingKey(),
    { algorithm, issuer, audience, subject: user.id, expiresIn: '1d' }
  );
}

function verifyAccessToken(token) {
  const key = signingKey();
  const claims = jwt.verify(token, key, { algorithms: [algorithm], issuer, audience });
  if (!claims || typeof claims.sub !== 'string' || typeof claims.exp !== 'number') {
    throw new jwt.JsonWebTokenError('required claims missing');
  }
  return claims;
}

module.exports = { CATALOG_READ, CATALOG_WRITE, issueAccessToken, verifyAccessToken, signingKey };
