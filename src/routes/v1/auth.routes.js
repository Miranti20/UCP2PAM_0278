const router = require('express').Router();
const authController = require('../../controllers/auth.controller');
const authVal = require('../../validations/auth.validation');
const validate = require('../../middlewares/validate.middleware');
const { asyncRoute } = require('../../middlewares/errors.middleware');

router.post('/register', authVal.register, validate, asyncRoute(authController.register));
router.post('/login', authVal.login, validate, asyncRoute(authController.login));

module.exports = router;
