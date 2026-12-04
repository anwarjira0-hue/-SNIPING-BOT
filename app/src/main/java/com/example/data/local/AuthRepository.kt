package com.example.data.local

import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AuthRepository(
    private val db: AppDatabase,
    private val sessionManager: SessionManager
) {
    private val userDao = db.userAccountDao()
    private val demoAccountDao = db.demoAccountDao()
    private val riskDao = db.riskSettingsDao()
    private val settingsDao = db.appSettingsDao()

    val activeUserEmail: Flow<String?> = sessionManager.activeUserEmail

    fun observeUser(email: String): Flow<UserAccountEntity?> = userDao.observeByEmail(email)

    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        securityQuestion: String,
        securityAnswer: String,
        initialDemoCapitalUsd: Double
    ): Result<UserAccountEntity> {
        val cleanEmail = email.trim().lowercase()
        val cleanName = fullName.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Please enter your full name."))
        }
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        if (securityAnswer.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Please provide a recovery answer."))
        }
        if (initialDemoCapitalUsd < 100.0 || initialDemoCapitalUsd > 1_000_000.0) {
            return Result.failure(IllegalArgumentException("Virtual demo capital must be between $100 and $1,000,000."))
        }

        val existing = userDao.getByEmail(cleanEmail)
        if (existing != null) {
            return Result.failure(IllegalStateException("An account with this email already exists."))
        }

        val salt = PasswordHasher.generateSaltBase64()
        val passwordHash = PasswordHasher.hashSecret(password, salt)
        val answerHash = PasswordHasher.hashSecret(securityAnswer.trim().lowercase(), salt)

        val account = UserAccountEntity(
            email = cleanEmail,
            fullName = cleanName,
            passwordHash = passwordHash,
            passwordSalt = salt,
            securityQuestion = securityQuestion.trim(),
            securityAnswerHash = answerHash,
            createdAtMs = System.currentTimeMillis()
        )
        userDao.insert(account)

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        demoAccountDao.upsert(
            DemoAccountEntity(
                userEmail = cleanEmail,
                balanceUsd = initialDemoCapitalUsd,
                initialCapitalUsd = initialDemoCapitalUsd,
                dailyPnlUsd = 0.0,
                dailyPnlDate = today,
                totalPnlUsd = 0.0,
                peakEquityUsd = initialDemoCapitalUsd,
                emergencyLocked = false,
                autoTradingEnabled = false,
                selectedMarket = "XAUUSD",
                selectedTimeframe = "M5",
                selectedLotSize = 0.05
            )
        )
        riskDao.upsert(RiskSettingsEntity(userEmail = cleanEmail))
        settingsDao.upsert(AppSettingsEntity(userEmail = cleanEmail))
        sessionManager.setActiveUserEmail(cleanEmail)
        return Result.success(account)
    }

    suspend fun login(email: String, password: String): Result<UserAccountEntity> {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Email and password are required."))
        }
        val account = userDao.getByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("No account found for $cleanEmail."))
        val valid = PasswordHasher.verifySecret(password, account.passwordSalt, account.passwordHash)
        if (!valid) {
            return Result.failure(IllegalArgumentException("Incorrect password."))
        }
        sessionManager.setActiveUserEmail(cleanEmail)
        return Result.success(account)
    }

    suspend fun getSecurityQuestion(email: String): Result<String> {
        val cleanEmail = email.trim().lowercase()
        val account = userDao.getByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("No account found for $cleanEmail."))
        return Result.success(account.securityQuestion)
    }

    suspend fun resetPassword(
        email: String,
        securityAnswer: String,
        newPassword: String
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        val account = userDao.getByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("Account not found."))
        val validAnswer = PasswordHasher.verifySecret(
            securityAnswer.trim().lowercase(),
            account.passwordSalt,
            account.securityAnswerHash
        )
        if (!validAnswer) {
            return Result.failure(IllegalArgumentException("Security answer does not match."))
        }
        val newSalt = PasswordHasher.generateSaltBase64()
        val newHash = PasswordHasher.hashSecret(newPassword, newSalt)
        // Re-hash security answer with new salt too
        val newAnswerHash = PasswordHasher.hashSecret(securityAnswer.trim().lowercase(), newSalt)
        userDao.update(
            account.copy(
                passwordHash = newHash,
                passwordSalt = newSalt,
                securityAnswerHash = newAnswerHash
            )
        )
        return Result.success(Unit)
    }

    suspend fun logout() {
        sessionManager.clearSession()
    }
}
