package com.example.shoppinglist.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.shoppinglist.BuildConfig
import com.example.shoppinglist.data.AppDatabase
import com.example.shoppinglist.data.CatalogImportResult
import com.example.shoppinglist.data.CatalogImporter
import com.example.shoppinglist.data.CatalogJsonStore
import com.example.shoppinglist.data.CatalogSync
import com.example.shoppinglist.data.CatalogSyncResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Import local urmat de verificarea în fundal. */
class MainViewModel(
    private val app: Context,
    private val sync: CatalogSync,
    private val importer: CatalogImporter,
) : ViewModel() {

    private val _isAppReady = MutableStateFlow(false)
    val isAppReady: StateFlow<Boolean> = _isAppReady.asStateFlow()

    private val status = MutableStateFlow("Catalog local")
    val syncStatus = status.asStateFlow()
    private var lastCheck = 0L
    private var updating = false

    init {
        viewModelScope.launch {
            importer.importIfNeeded()
            _isAppReady.value = true
            refresh()
        }
    }

    fun refresh(force: Boolean = false) {
        if (updating || !_isAppReady.value) return
        if (!force && System.currentTimeMillis() - lastCheck < 30 * 60_000L) return
        updating = true
        viewModelScope.launch {
            status.value = "Verific ofertele…"
            try {
                status.value = when {
                    sync.refresh() !is CatalogSyncResult.Updated -> "Offline · catalog local"
                    importer.importIfNeeded() is CatalogImportResult.Failed -> "Import nereușit"
                    else -> {
                        lastCheck = System.currentTimeMillis()
                        val time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                        "Verificat la $time"
                    }
                }
                com.example.shoppinglist.data.WeeklyAlerts.check(app)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Actualizare nereușită", e)
                status.value = "Catalog local"
            } finally {
                updating = false
            }
        }
    }

    companion object {
        private const val TAG = "MainViewModel"

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val store = CatalogJsonStore(appContext)
                MainViewModel(
                    app = appContext,
                    sync = CatalogSync(store, BuildConfig.CATALOG_URL),
                    importer = CatalogImporter(appContext, AppDatabase.getInstance(appContext), store),
                )
            }
        }
    }
}
