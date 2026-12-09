const assert = require('node:assert/strict');
const { randomBytes, randomUUID } = require('node:crypto');
const { after, before, test } = require('node:test');
const jwt = require('jsonwebtoken');
const openApi = require('./http');
const { issueAccessToken } = require('../src/config/jwt');

const account = { id: randomUUID(), username: 'akun-test' };
let api;
before(async () => {
  process.env.JWT_SECRET = randomBytes(32).toString('hex');
  api = await openApi();
});
after(async () => { await api.close(); });

test('semua rute CRUDS memerlukan Bearer, termasuk pencarian', async () => {
  for (const [method, path] of [
    ['GET', '/hewan'], ['GET', '/hewan?q=domba'], ['GET', '/hewan/1'],
    ['POST', '/hewan'], ['PUT', '/hewan/1'], ['DELETE', '/hewan/1']
  ]) {
    const result = await api.call('/api/v1' + path, { method });
    assert.equal(result.status, 401, method + ' ' + path);
    assert.equal(result.headers.get('www-authenticate'), 'Bearer');
  }
});

test('sesi kedaluwarsa mengembalikan 401 dan hak akses kurang mengembalikan 403', async () => {
  const { iss, aud } = jwt.decode(issueAccessToken(account));
  const sign = (scope, expiresIn) => jwt.sign({ scope }, process.env.JWT_SECRET, {
    algorithm: 'HS256', issuer: iss, audience: aud, subject: account.id, expiresIn
  });
  const expired = await api.call('/api/v1/hewan', { token: sign(['katalog:read'], -1) });
  assert.equal(expired.status, 401);
  assert.equal(expired.headers.get('www-authenticate'), 'Bearer error="invalid_token"');

  const forbidden = await api.call('/api/v1/hewan', {
    method: 'POST', token: sign(['katalog:read'], 60), data: {}
  });
  assert.equal(forbidden.status, 403);
});

test('body, ID, query, dan JSON invalid ditolak dengan 400', async () => {
  const token = issueAccessToken(account);
  const options = { token, method: 'POST', data: {} };
  const results = [
    await api.call('/api/v1/hewan', options),
    await api.call('/api/v1/hewan/0', { token }),
    await api.call('/api/v1/hewan?q=' + 'a'.repeat(101), { token }),
    await api.call('/api/v1/hewan', { method: 'POST', token, raw: '{' }),
    await api.call('/api/v1/hewan/1', { method: 'PUT', token, data: {} }),
    await api.call('/api/v1/hewan', { ...options, data: { nama: 'Domba', jenis: 'Domba', harga: [1] } })
  ];
  assert.deepEqual(results.map(result => result.status), [400, 400, 400, 400, 400, 400]);
  assert.ok(results[0].body.errors.some(error => error.path === 'harga'));
});

test('validasi registrasi menghilangkan nilai kata sandi dari respons error', async () => {
  const data = { username: 'uji', email: 'uji@example.test', password: 'pendek' };
  const response = await api.call('/api/v1/auth/register', { method: 'POST', data });
  assert.equal(response.status, 400);
  assert.ok(response.body.errors.some(error => error.path === 'password'));
  assert.equal(JSON.stringify(response.body).includes(data.password), false);
});
