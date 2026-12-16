package com.example.myvoronesh.core.platform

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.example.myvoronesh.data.local.db.MyVoroneshDatabase

actual class DatabaseDriverFactory {
    actual fun createDriver(): SqlDriver =
        NativeSqliteDriver(
            schema = MyVoroneshDatabase.Schema,
            name = "myvoronesh_offline.db"
        )
}
