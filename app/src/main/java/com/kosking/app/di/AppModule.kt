package com.kosking.app.di

import com.kosking.app.datos.ClienteRepository
import com.kosking.app.datos.CuentaRepository
import com.kosking.app.datos.ICuentaRepository
import com.kosking.app.datos.EmpleadoRepository
import com.kosking.app.datos.IClienteRepository
import com.kosking.app.datos.IEmpleadoRepository
import com.kosking.app.datos.ILocalRepository
import com.kosking.app.datos.IMovimientoRepository
import com.kosking.app.datos.IProductoRepository
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.datos.LocalRepository
import com.kosking.app.datos.MovimientoRepository
import com.kosking.app.datos.ProductoRepository
import com.kosking.app.datos.UsuarioRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun provideClienteRepository(): IClienteRepository = ClienteRepository

    @Provides @Singleton
    fun provideCuentaRepository(): ICuentaRepository = CuentaRepository

    @Provides @Singleton
    fun provideEmpleadoRepository(): IEmpleadoRepository = EmpleadoRepository

    @Provides @Singleton
    fun provideLocalRepository(): ILocalRepository = LocalRepository

    @Provides @Singleton
    fun provideMovimientoRepository(): IMovimientoRepository = MovimientoRepository

    @Provides @Singleton
    fun provideProductoRepository(): IProductoRepository = ProductoRepository

    @Provides @Singleton
    fun provideUsuarioRepository(): IUsuarioRepository = UsuarioRepository
}
