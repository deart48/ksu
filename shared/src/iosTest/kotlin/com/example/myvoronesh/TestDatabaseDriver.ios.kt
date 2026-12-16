package com.example.myvoronesh

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.inMemoryDriver
import com.example.myvoronesh.data.local.db.MyVoroneshDatabase

actual fun createInMemoryDatabaseDriver(): SqlDriver =
    inMemoryDriver(MyVoroneshDatabase.Schema)
