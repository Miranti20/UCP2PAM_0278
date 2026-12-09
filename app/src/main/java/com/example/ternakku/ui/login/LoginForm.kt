package com.example.ternakku.ui.login

internal data class LoginForm(val email: String = "", val password: String = "") {
    fun validate(): LoginErrors = LoginErrors(
        email = when {
            email.isBlank() -> "Email wajib diisi."
            !EMAIL_FORMAT.matches(email.trim()) -> "Masukkan alamat email yang valid."
            else -> null
        },
        password = when {
            password.isBlank() -> "Kata sandi wajib diisi."
            password.toByteArray(Charsets.UTF_8).size > 72 -> "Kata sandi maksimal 72 byte."
            else -> null
        },
    )

    private companion object {
        val EMAIL_FORMAT = Regex("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+")
    }
}

internal data class LoginErrors(val email: String? = null, val password: String? = null) {
    val isValid: Boolean get() = email == null && password == null
}
