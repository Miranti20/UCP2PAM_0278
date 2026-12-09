const AuthService = require('../services/auth.service');

exports.register = async (req, res) => {
  const data = await AuthService.register(req.body);
  return res.status(201).json({ message: 'Registrasi Berhasil', data });
};

exports.login = async (req, res) => {
  const { email, password } = req.body;
  const result = await AuthService.login(email, password);
  res.set('Cache-Control', 'no-store');
  return res.json({ message: 'Login Berhasil', ...result });
};
