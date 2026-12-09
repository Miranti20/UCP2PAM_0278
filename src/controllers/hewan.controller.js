const HewanService = require('../services/hewan.service');
const { payload } = require('../validations/hewan.validation');

exports.getMany = async (req, res) => {
  const data = await HewanService.getAll(req.query.q);
  return res.json({ success: true, message: 'Data berhasil diambil.', data });
};

exports.getOne = async (req, res) => {
  const data = await HewanService.getById(req.params.id);
  return res.json({ success: true, message: 'Data berhasil diambil.', data });
};

exports.create = async (req, res) => {
  const { hewan, created } = await HewanService.create(
    payload(req.body), req.user.sub, req.get('Idempotency-Key')
  );
  return res.status(created ? 201 : 200).json({
    success: true,
    message: created ? 'Data berhasil ditambahkan.' : 'Data untuk permintaan ini sudah tersimpan.',
    data: hewan
  });
};

exports.update = async (req, res) => {
  const data = await HewanService.update(req.params.id, payload(req.body));
  return res.json({ success: true, message: 'Data berhasil diperbarui.', data });
};

exports.remove = async (req, res) => {
  await HewanService.delete(req.params.id);
  return res.json({ success: true, message: 'Data hewan berhasil dihapus.' });
};
