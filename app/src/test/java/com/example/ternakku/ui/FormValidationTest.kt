package com.example.ternakku.ui

import com.example.ternakku.ui.katalog.HewanForm
import com.example.ternakku.ui.login.LoginForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormValidationTest {
    @Test
    fun loginChecksEmailAndPasswordSeparately() {
        val empty = LoginForm().validate()
        assertNotNull(empty.email)
        assertNotNull(empty.password)

        val invalidEmail = LoginForm("miranti@", "uji").validate()
        assertNotNull(invalidEmail.email)
        assertNull(invalidEmail.password)
        assertFalse(LoginForm("miranti@example.test", "  ").validate().isValid)
        assertTrue(LoginForm(" miranti@example.test ", "kata sandi").validate().isValid)
    }

    @Test
    fun animalFormFindsAllInvalidFieldsBeforeSubmission() {
        val errors = HewanForm(
            nama = " ",
            jenis = "A".repeat(256),
            tanggal = "2025-02-29",
            harga = "2147483648",
            status = "dijual",
        ).validate()
        assertNotNull(errors.nama)
        assertNotNull(errors.jenis)
        assertNotNull(errors.tanggal)
        assertNotNull(errors.harga)
        assertNotNull(errors.status)
    }

    @Test
    fun animalFormAcceptsEmptyDateAndValidLeapDay() {
        val form = HewanForm("  Domba  ", "Domba", harga = " 200000 ")
        assertNull(form.validate().firstMessage)
        assertEquals("Domba", form.toRequest().nama)
        assertEquals(200000, form.toRequest().harga)
        assertNull(form.toRequest().tanggalLahir)
        assertNull(form.copy(tanggal = "2024-02-29").validate().firstMessage)
        assertNotNull(form.copy(tanggal = "2024-2-9").validate().tanggal)
        assertNotNull(form.copy(harga = "0").validate().harga)
    }
}
