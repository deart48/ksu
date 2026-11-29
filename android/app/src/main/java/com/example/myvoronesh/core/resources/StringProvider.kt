package com.example.myvoronesh.core.resources

import android.content.Context
import androidx.annotation.StringRes

interface StringProvider {
    fun getString(@StringRes resId: Int, vararg args: Any): String
}

class AndroidStringProvider(private val context: Context) : StringProvider {
    override fun getString(@StringRes resId: Int, vararg args: Any): String {
        return if (args.isEmpty()) {
            context.getString(resId)
        } else {
            context.getString(resId, *args)
        }
    }
}
