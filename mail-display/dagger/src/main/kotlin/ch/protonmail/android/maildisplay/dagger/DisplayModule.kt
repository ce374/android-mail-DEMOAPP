/*
 * Copyright (c) 2026 Proton Technologies AG
 */
package ch.protonmail.android.maildisplay.dagger

import android.content.Context
import ch.protonmail.android.maildisplay.domain.repository.DisplayMailManager
import ch.protonmail.android.maildisplay.domain.repository.DisplayMailStore
import ch.protonmail.android.maildisplay.data.manager.DisplayMailManagerImpl
import ch.protonmail.android.maildisplay.data.store.InMemoryDisplayMailStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
@Suppress("unused")
abstract class DisplayModule {

    @Binds
    @Singleton
    abstract fun bindDisplayMailStore(impl: InMemoryDisplayMailStore): DisplayMailStore

    @Binds
    @Singleton
    abstract fun bindDisplayMailManager(impl: DisplayMailManagerImpl): DisplayMailManager
}
