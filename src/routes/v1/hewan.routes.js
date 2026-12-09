const router = require('express').Router();
const hewanController = require('../../controllers/hewan.controller');
const { CATALOG_READ, CATALOG_WRITE } = require('../../config/jwt');
const { authenticate, authorize } = require('../../middlewares/auth.middleware');
const validate = require('../../middlewares/validate.middleware');
const { asyncRoute } = require('../../middlewares/errors.middleware');
const input = require('../../validations/hewan.validation');

router.use(authenticate);

router.get('/', authorize(CATALOG_READ), input.search, validate, asyncRoute(hewanController.getMany));
router.get('/:id', authorize(CATALOG_READ), input.validId, validate, asyncRoute(hewanController.getOne));
router.post('/', authorize(CATALOG_WRITE), input.create, validate, asyncRoute(hewanController.create));
router.put('/:id', authorize(CATALOG_WRITE), input.update, validate, asyncRoute(hewanController.update));
router.delete('/:id', authorize(CATALOG_WRITE), input.validId, validate, asyncRoute(hewanController.remove));

module.exports = router;
