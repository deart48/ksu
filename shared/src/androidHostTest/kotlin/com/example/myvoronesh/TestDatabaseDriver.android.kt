package com.example.myvoronesh

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.example.myvoronesh.data.local.db.MyVoroneshDatabase

actual fun createInMemoryDatabaseDriver(): SqlDriver {
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
    MyVoroneshDatabase.Schema.create(driver)
    return driver
}
