package com.example.myvoronesh.core.resources

import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString as composeGetString

interface StringProvider {
    suspend fun getString(res: StringResource, vararg args: Any): String
}

class ComposeStringProvider : StringProvider {
    override suspend fun getString(res: StringResource, vararg args: Any): String {
        return if (args.isEmpty()) {
            composeGetString(res)
        } else {
            composeGetString(res, *args)
        }
    }
}
