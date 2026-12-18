package id.doitsh.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import id.doitsh.app.core.database.entity.MerchantCategoryRuleEntity
import id.doitsh.app.core.database.entity.ParserRuleEntity
import id.doitsh.app.core.database.entity.WhitelistedPackageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RulesDao {
    @Query("SELECT * FROM parser_rules ORDER BY priority ASC, id ASC")
    fun observeParserRules(): Flow<List<ParserRuleEntity>>

    @Query("SELECT * FROM parser_rules WHERE isEnabled = 1 ORDER BY priority ASC, id ASC")
    suspend fun getEnabledParserRulesOnce(): List<ParserRuleEntity>

    @Query("SELECT * FROM parser_rules WHERE packageName = :packageName AND isEnabled = 1 ORDER BY priority ASC, id ASC")
    suspend fun getEnabledRulesForPackage(packageName: String): List<ParserRuleEntity>

    @Query("SELECT COUNT(*) FROM parser_rules")
    suspend fun countParserRules(): Int

    @Query("SELECT * FROM parser_rules WHERE isBuiltIn = 1")
    suspend fun getBuiltInParserRulesOnce(): List<ParserRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParserRule(rule: ParserRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParserRules(rules: List<ParserRuleEntity>)

    @Update
    suspend fun updateParserRule(rule: ParserRuleEntity)

    @Query("DELETE FROM parser_rules WHERE id = :id")
    suspend fun deleteParserRule(id: Long)

    // Merchant Auto-Category Rules
    @Query("SELECT * FROM merchant_category_rules ORDER BY priority ASC, id ASC")
    fun observeMerchantRules(): Flow<List<MerchantCategoryRuleEntity>>

    @Query("SELECT * FROM merchant_category_rules ORDER BY priority ASC, id ASC")
    suspend fun getMerchantRulesOnce(): List<MerchantCategoryRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMerchantRules(rules: List<MerchantCategoryRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMerchantRule(rule: MerchantCategoryRuleEntity): Long

    @Query("DELETE FROM merchant_category_rules WHERE id = :id")
    suspend fun deleteMerchantRule(id: Long)

    // Package Whitelist
    @Query("SELECT * FROM whitelisted_packages ORDER BY displayName ASC")
    fun observeWhitelistedPackages(): Flow<List<WhitelistedPackageEntity>>

    @Query("SELECT * FROM whitelisted_packages WHERE packageName = :pkg LIMIT 1")
    suspend fun findWhitelistedPackage(pkg: String): WhitelistedPackageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWhitelistedPackages(items: List<WhitelistedPackageEntity>)

    @Update
    suspend fun updateWhitelistedPackage(item: WhitelistedPackageEntity)

    @Query("DELETE FROM parser_rules WHERE isBuiltIn = 0")
    suspend fun deleteCustomParserRules()
}
