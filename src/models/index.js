const { DataTypes } = require('sequelize');
const sequelize = require('../config/database');
const Account = require('./Account.model');
const Hewan = require('./Hewan.model');

async function migrateCatalogRequestKeys() {
  const schema = sequelize.getQueryInterface();
  const table = Hewan.getTableName();
  const columns = await schema.describeTable(table);

  // Database starter yang sudah berisi data hanya mendapatkan kolom opsional.
  for (const field of ['request_key', 'request_fingerprint']) {
    if (!columns[field]) {
      await schema.addColumn(table, field, { type: DataTypes.STRING(64), allowNull: true });
    }
  }

  const indexName = 'hewans_request_key_unique';
  const indexes = await schema.showIndex(table);
  if (!indexes.some(index => index.name === indexName)) {
    await schema.addIndex(table, ['request_key'], { name: indexName, unique: true });
  }
}

async function connectDB() {
  await sequelize.authenticate();
  await sequelize.sync();
  await migrateCatalogRequestKeys();
}

module.exports = { db: { sequelize, Account, Hewan }, connectDB };
