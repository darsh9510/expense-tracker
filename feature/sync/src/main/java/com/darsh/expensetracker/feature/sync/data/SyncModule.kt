package com.darsh.expensetracker.feature.sync.data

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface SyncModule {
    @Binds fun transport(impl: UrlTransport): HttpTransport

    @Binds fun partnerPublisher(impl: PartnerRepository): PartnerPublisher
}
