package com.example.myvoronesh.core.platform

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.example.myvoronesh.data.local.db.MyVoroneshDatabase

actual class DatabaseDriverFactory(
    private val context: Context
) {
    actual fun createDriver(): SqlDriver =
        AndroidSqliteDriver(
            schema = MyVoroneshDatabase.Schema,
            context = context,
            name = "myvoronesh_offline.db"
        )
}
