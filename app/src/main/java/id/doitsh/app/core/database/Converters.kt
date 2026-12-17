package id.doitsh.app.core.database

import androidx.room.TypeConverter
import id.doitsh.app.core.database.entity.AccountType
import id.doitsh.app.core.database.entity.PendingStatus
import id.doitsh.app.core.database.entity.TransactionSource
import id.doitsh.app.core.database.entity.TransactionType

class Converters {
    @TypeConverter fun fromAccountType(v: AccountType): String = v.name
    @TypeConverter fun toAccountType(v: String): AccountType = AccountType.valueOf(v)

    @TypeConverter fun fromTransactionType(v: TransactionType): String = v.name
    @TypeConverter fun toTransactionType(v: String): TransactionType = TransactionType.valueOf(v)

    @TypeConverter fun fromTransactionSource(v: TransactionSource): String = v.name
    @TypeConverter fun toTransactionSource(v: String): TransactionSource = TransactionSource.valueOf(v)

    @TypeConverter fun fromPendingStatus(v: PendingStatus): String = v.name
    @TypeConverter fun toPendingStatus(v: String): PendingStatus = PendingStatus.valueOf(v)
}
