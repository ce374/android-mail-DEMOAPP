/*
 * Copyright (c) 2026 Proton Technologies AG
 */
package ch.protonmail.android.maildisplay.dagger

import ch.protonmail.android.maildisplay.domain.repository.DisplayMailManager
import ch.protonmail.android.maildisplay.domain.repository.DisplayMailStore
import ch.protonmail.android.maildisplay.data.manager.DisplayMailManagerImpl
import ch.protonmail.android.maildisplay.data.store.InMemoryDisplayMailStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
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
