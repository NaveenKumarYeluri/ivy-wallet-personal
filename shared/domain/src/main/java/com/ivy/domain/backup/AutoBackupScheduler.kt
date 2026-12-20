package com.ivy.domain.backup

interface AutoBackupScheduler {
    fun scheduleOrCancel()
    fun scheduleEncryptedOrCancel()
    fun runNow()
}
