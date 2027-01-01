@file:Suppress("MatchingDeclarationName")

package com.velord.data.os

import com.velord.data.os.camera.CameraControllerFactory
import com.velord.data.os.camera.CameraDataSource
import com.velord.data.os.camera.CameraDataSourceImpl
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single

@Module(includes = [OsPlatformModule::class])
class OsModule {

    @Single(binds = [CameraDataSource::class])
    fun provideCameraDataSource(controllerFactory: CameraControllerFactory): CameraDataSourceImpl =
        CameraDataSourceImpl(controllerFactory)
}

@Module
expect class OsPlatformModule()
