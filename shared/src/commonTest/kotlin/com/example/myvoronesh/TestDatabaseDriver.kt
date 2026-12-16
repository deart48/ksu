package com.example.myvoronesh

import app.cash.sqldelight.db.SqlDriver

expect fun createInMemoryDatabaseDriver(): SqlDriver
