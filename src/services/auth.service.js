const bcrypt = require('bcrypt');
const { Op } = require('sequelize');
const { db } = require('../models');
const ApiError = require('../errors/api-error');
const { issueAccessToken } = require('../config/jwt');

class AuthService {
  static async register({ username, email, password }) {
    const existing = await db.Account.findOne({ where: { [Op.or]: [{ email }, { username }] } });
    if (existing) throw new ApiError(409, 'Email atau username sudah terdaftar.');

    const passwordHash = await bcrypt.hash(password, 12);
    const user = await db.Account.create({ username, email, password: passwordHash });
    return { id: user.id, username: user.username, email: user.email };
  }

  static async login(email, password) {
    const user = await db.Account.findOne({ where: { email } });
    if (!user || !(await bcrypt.compare(password, user.password))) {
      throw new ApiError(401, 'Email atau kata sandi salah.');
    }
    return { token: issueAccessToken(user), user: { id: user.id, username: user.username } };
  }
}

module.exports = AuthService;
