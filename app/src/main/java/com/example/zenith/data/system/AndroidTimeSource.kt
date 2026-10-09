package com.example.zenith.data.system

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.example.zenith.domain.time.CurrentDate
import com.example.zenith.domain.time.TimeSource
import com.example.zenith.domain.time.TimeSourceCurrentDate
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidTimeSource @Inject constructor(
    @ApplicationContext private val context: Context
) : TimeSource {

    override fun wallMs(): Long = System.currentTimeMillis()

    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    override fun zoneId(): ZoneId = ZoneId.systemDefault()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TimeSourceModule {
    @Binds
    abstract fun bindTimeSource(impl: AndroidTimeSource): TimeSource

    @Binds
    abstract fun bindCurrentDate(impl: TimeSourceCurrentDate): CurrentDate
}
