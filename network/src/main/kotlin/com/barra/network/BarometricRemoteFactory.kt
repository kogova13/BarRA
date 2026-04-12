package com.barra.network

import com.barra.core.model.BarometricRemoteDataSource

fun createBarometricRemoteDataSource(): BarometricRemoteDataSource =
    KtorBarometricRemoteDataSource()
