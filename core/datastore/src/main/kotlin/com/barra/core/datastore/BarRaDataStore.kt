package com.barra.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

internal val Context.barraDataStore: DataStore<Preferences> by preferencesDataStore(name = "barra_preferences")
