package com.ascoding.cityguide.feature.translator.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.ascoding.cityguide.feature.translator.TranslatorRoute
import com.ascoding.cityguide.feature.translator.TranslatorViewModel
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.PolymorphicModuleBuilder

@Serializable
data object TranslatorKey : NavKey

fun EntryProviderScope<NavKey>.translatorEntry(viewModel: TranslatorViewModel, onBack: () -> Unit) {
    entry<TranslatorKey> { TranslatorRoute(viewModel, onBack) }
}

fun PolymorphicModuleBuilder<NavKey>.translatorNavKeys() {
    subclass(TranslatorKey::class, TranslatorKey.serializer())
}
