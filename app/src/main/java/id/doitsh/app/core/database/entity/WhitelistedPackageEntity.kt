package id.doitsh.app.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "whitelisted_packages")
data class WhitelistedPackageEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val accountSlug: String,
    val isEnabled: Boolean = true,
    val autoApprove: Boolean = false
)
