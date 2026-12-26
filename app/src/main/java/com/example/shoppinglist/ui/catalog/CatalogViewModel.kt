package com.example.shoppinglist.ui.catalog

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.shoppinglist.data.AppDatabase
import com.example.shoppinglist.data.ShoppingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

/** Produsele valabile din cataloage, filtrate după magazin și după categorie. */
class CatalogViewModel(
    repository: ShoppingRepository,
) : ViewModel() {

    private val selectedCategory = MutableStateFlow(CatalogCategory.ALL)
    val category = selectedCategory.asStateFlow()
    val editions = repository.observeEditions().stateIn<List<com.example.shoppinglist.data.CatalogProduct>?>(
        viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null,
    )

    fun selectCategory(category: CatalogCategory) {
        selectedCategory.value = category
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val database = AppDatabase.getInstance(context.applicationContext)
                CatalogViewModel(
                    repository = ShoppingRepository(
                        database.catalogDao(),
                        database.shoppingDao(),
                        database.priceObservationDao(),
                    ),
                )
            }
        }
    }
}
