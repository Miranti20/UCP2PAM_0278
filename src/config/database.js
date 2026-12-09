const { Sequelize } = require('sequelize');
require('dotenv').config();

module.exports = new Sequelize(
  process.env.DB_NAME || 'ternakku',
  process.env.DB_USER || 'ternakku',
  process.env.DB_PASSWORD || '',
  {
    host: process.env.DB_HOST || '127.0.0.1',
    port: Number(process.env.DB_PORT || 3306),
    dialect: 'mysql',
    logging: false,
    timezone: '+00:00',
    pool: { max: 5, min: 0, acquire: 15000, idle: 10000 }
  }
);
