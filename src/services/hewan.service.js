const { createHash } = require('node:crypto');
const { Op, UniqueConstraintError, col, fn, where } = require('sequelize');
const { db } = require('../models');
const ApiError = require('../errors/api-error');

const publicFields = ['id', 'nama', 'jenis', 'tanggal_lahir', 'harga', 'status', 'createdAt', 'updatedAt'];

function toPublic(hewan) {
  return Object.fromEntries(publicFields.map(field => [field, hewan.get(field)]));
}

const hash = (text) => createHash('sha256').update(text).digest('hex');

class HewanService {
  static async create(payload, userId, clientKey) {
    const data = {
      nama: payload.nama,
      jenis: payload.jenis,
      tanggal_lahir: payload.tanggal_lahir ?? null,
      harga: payload.harga,
      status: payload.status ?? 'tersedia'
    };
    if (!clientKey) {
      return { hewan: toPublic(await db.Hewan.create(data)), created: true };
    }

    const requestKey = hash(`${userId}:${clientKey.toLowerCase()}`);
    const fingerprint = hash(JSON.stringify(data));
    try {
      const hewan = await db.Hewan.create({ ...data, request_key: requestKey, request_fingerprint: fingerprint });
      return { hewan: toPublic(hewan), created: true };
    } catch (error) {
      if (!(error instanceof UniqueConstraintError)) throw error;
      const previous = await db.Hewan.findOne({ where: { request_key: requestKey } });
      if (!previous) throw error;
      if (previous.request_fingerprint !== fingerprint) {
        throw new ApiError(409, 'ID permintaan sudah dipakai untuk data yang berbeda.');
      }
      return { hewan: toPublic(previous), created: false };
    }
  }

  static async getAll(search) {
    const filters = search ? {
      [Op.or]: ['nama', 'jenis', 'status'].map(field =>
        where(fn('LOCATE', search.toLowerCase(), fn('LOWER', col(field))), { [Op.gt]: 0 })
      )
    } : undefined;
    const rows = await db.Hewan.findAll({
      attributes: publicFields,
      where: filters,
      order: [['createdAt', 'DESC'], ['id', 'DESC']]
    });
    return rows.map(toPublic);
  }

  static async getById(id) {
    const hewan = await db.Hewan.findByPk(id, { attributes: publicFields });
    if (!hewan) throw new ApiError(404, 'Data hewan tidak ditemukan.');
    return toPublic(hewan);
  }

  static async update(id, payload) {
    return db.sequelize.transaction(async transaction => {
      const hewan = await db.Hewan.findByPk(id, { transaction, lock: transaction.LOCK.UPDATE });
      if (!hewan) throw new ApiError(404, 'Data hewan tidak ditemukan.');
      return toPublic(await hewan.update(payload, { transaction }));
    });
  }

  static async delete(id) {
    const removed = await db.Hewan.destroy({ where: { id } });
    if (!removed) throw new ApiError(404, 'Data hewan tidak ditemukan.');
  }
}

module.exports = HewanService;
