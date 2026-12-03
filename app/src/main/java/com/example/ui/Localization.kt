package com.example.ui

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.AppLanguage
import java.util.Locale

val LocalAppResources = staticCompositionLocalOf<Resources> {
    error("LocalAppResources not provided")
}

@Composable
fun rememberLocalizedResources(baseContext: Context, language: AppLanguage): Resources {
    return remember(baseContext, language) {
        val locale = Locale.forLanguageTag(language.tag)
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
        }
        baseContext.createConfigurationContext(config).resources
    }
}

@Composable
@ReadOnlyComposable
fun appString(@StringRes id: Int): String =
    LocalAppResources.current.getString(id)

@Composable
@ReadOnlyComposable
fun appString(@StringRes id: Int, vararg formatArgs: Any): String =
    LocalAppResources.current.getString(id, *formatArgs)

@Composable
@ReadOnlyComposable
fun appStringArray(@ArrayRes id: Int): Array<String> =
    LocalAppResources.current.getStringArray(id)
