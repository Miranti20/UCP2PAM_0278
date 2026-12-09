const { once } = require('node:events');
const createApp = require('../src/app');

async function openApi() {
  const server = createApp().listen(0, '127.0.0.1');
  await once(server, 'listening');
  const base = `http://127.0.0.1:${server.address().port}`;

  const call = async (path, { method = 'GET', token, key, data, raw } = {}) => {
    const headers = {};
    if (token) headers.Authorization = `Bearer ${token}`;
    if (key) headers['Idempotency-Key'] = key;
    if (data !== undefined || raw !== undefined) headers['Content-Type'] = 'application/json';

    const response = await fetch(base + path, {
      method, headers, body: raw ?? (data === undefined ? undefined : JSON.stringify(data))
    });
    return { status: response.status, body: await response.json(), headers: response.headers };
  };

  return { call, close: () => new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve())) };
}

module.exports = openApi;
