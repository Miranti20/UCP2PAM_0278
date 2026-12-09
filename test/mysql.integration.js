const assert = require('node:assert/strict');
const { randomBytes, randomUUID } = require('node:crypto');
const { after, before, test } = require('node:test');
const openApi = require('./http');
const { connectDB, db } = require('../src/models');

let api;
before(async () => {
  await connectDB();
  api = await openApi();
});
after(async () => {
  if (api) await api.close();
  await db.sequelize.close();
});

test('MySQL menyimpan akun, login JWT, CRUDS, dan mencegah duplikasi request', async () => {
  const suffix = randomBytes(5).toString('hex');
  const email = `uji-${suffix}@example.test`;
  const credentials = {
    username: 'uji-' + suffix,
    email,
    password: randomBytes(16).toString('hex')
  };
  const savedIds = new Set();

  try {
    const registered = await api.call('/api/v1/auth/register', { method: 'POST', data: credentials });
    assert.equal(registered.status, 201);
    assert.equal(registered.body.data.password, undefined);
    const account = await db.Account.findOne({ where: { email } });
    assert.notEqual(account.password, credentials.password);

    const wrong = await api.call('/api/v1/auth/login', {
      method: 'POST', data: { email, password: randomBytes(16).toString('hex') }
    });
    assert.equal(wrong.status, 401);

    const login = await api.call('/api/v1/auth/login', { method: 'POST', data: credentials });
    assert.equal(login.status, 200);
    assert.ok(login.body.token);
    const token = login.body.token;

    const nama = `Domba ${suffix}`;
    const data = { nama, jenis: 'Domba', harga: 250000, tanggal_lahir: '2024-02-29' };
    const create = () => api.call('/api/v1/hewan', { method: 'POST', token, key, data });
    const key = randomUUID();
    const results = await Promise.all([create(), create()]);
    results.forEach(result => { if (result.body.data?.id) savedIds.add(result.body.data.id); });

    assert.deepEqual(results.map(result => result.status).sort(), [200, 201]);
    assert.equal(savedIds.size, 1);
    const id = [...savedIds][0];
    assert.equal(results[0].body.data.request_key, undefined);

    const duplicateConflict = await api.call('/api/v1/hewan', {
      method: 'POST', token, key, data: { ...data, harga: 300000 }
    });
    assert.equal(duplicateConflict.status, 409);

    const search = await api.call('/api/v1/hewan?q=' + suffix.toUpperCase(), { token });
    assert.equal(search.status, 200);
    assert.deepEqual(search.body.data.map(item => item.id), [id]);

    const detail = await api.call('/api/v1/hewan/' + id, { token });
    assert.equal(detail.body.data.tanggal_lahir, '2024-02-29');
    assert.equal(detail.body.data.status, 'tersedia');

    const updated = await api.call('/api/v1/hewan/' + id, {
      method: 'PUT', token, data: { status: 'terjual', tanggal_lahir: null }
    });
    assert.equal(updated.status, 200);
    assert.equal(updated.body.data.status, 'terjual');
    assert.equal(updated.body.data.tanggal_lahir, null);

    const removed = await api.call('/api/v1/hewan/' + id, { method: 'DELETE', token });
    assert.equal(removed.status, 200);
    const missing = await api.call('/api/v1/hewan/' + id, { token });
    assert.equal(missing.status, 404);
    const empty = await api.call('/api/v1/hewan?q=' + suffix, { token });
    assert.deepEqual(empty.body.data, []);
  } finally {
    for (const id of savedIds) await db.Hewan.destroy({ where: { id } });
    await db.Account.destroy({ where: { email } });
  }
});
