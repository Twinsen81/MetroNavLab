package com.evartem.metronavlab

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.navigation.TopLevelDestination
import com.evartem.metronavlab.core.network.PokeApiService
import com.evartem.metronavlab.core.ui.mvi.AndroidLogCoreLogger
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.StaticMviConfig
import com.evartem.metronavlab.feature.pokedex.api.PokedexList
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@DependencyGraph(AppScope::class)
interface AppGraph {
    val navigator: Navigator

    @Multibinds(allowEmpty = true)
    val entryInstallers: Set<@JvmSuppressWildcards EntryProviderInstaller>

    @Multibinds(allowEmpty = true)
    val sharedHeaders: Map<String, @JvmSuppressWildcards @Composable () -> Unit>

    @Multibinds(allowEmpty = true)
    val topLevelDestinations: Set<@JvmSuppressWildcards TopLevelDestination>

    @Provides
    @SingleIn(AppScope::class)
    fun provideJson(): Json = Json { ignoreUnknownKeys = true }

    @Provides
    @SingleIn(AppScope::class)
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC },
            )
            .build()

    @Provides
    @SingleIn(AppScope::class)
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl("https://pokeapi.co/api/v2/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @SingleIn(AppScope::class)
    fun providePokeApiService(retrofit: Retrofit): PokeApiService =
        retrofit.create(PokeApiService::class.java)

    @Provides
    @SingleIn(AppScope::class)
    fun provideNavigator(
        topLevelDestinations: Set<@JvmSuppressWildcards TopLevelDestination>,
        @Named("startRoute") startRoute: NavKey,
    ): Navigator = Navigator(
        topLevelRoutes = topLevelDestinations.sortedBy { it.order }.map { it.route },
        startRoute = startRoute,
    )

    @Provides
    @Named("startRoute")
    fun provideStartRoute(): NavKey = PokedexList

    @Provides
    @SingleIn(AppScope::class)
    fun provideCoreLogger(): CoreLogger = AndroidLogCoreLogger()

    @Provides
    @SingleIn(AppScope::class)
    fun provideMviConfig(): MviConfig = StaticMviConfig
}
