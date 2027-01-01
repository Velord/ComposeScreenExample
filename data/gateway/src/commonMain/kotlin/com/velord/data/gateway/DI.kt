@file:Suppress("MatchingDeclarationName")

package com.velord.data.gateway

import com.velord.data.appstate.AppStateModule
import com.velord.data.auth.AuthModule
import com.velord.data.backend.BackendModule
import com.velord.data.billing.BillingModule
import com.velord.data.datastore.DataStoreModule
import com.velord.data.db.DbModule
import com.velord.data.localization.LocalizationModule
import com.velord.data.os.OsModule
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module

@Module(
    includes = [
        AppStateModule::class,
        AuthModule::class,
        DbModule::class,
        BackendModule::class,
        BillingModule::class,
        DataStoreModule::class,
        LocalizationModule::class,
        OsModule::class,
    ],
)
@ComponentScan("com.velord.data.gateway")
class GatewayModule
