package com.example.shoppinglist.ui.shoppinglist

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.shoppinglist.data.AppDatabase
import com.example.shoppinglist.data.CatalogProduct
import com.example.shoppinglist.data.ShoppingItem
import com.example.shoppinglist.data.ShoppingRepository
import com.example.shoppinglist.ui.common.MAX_QUANTITY
import com.example.shoppinglist.ui.common.MIN_QUANTITY
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShoppingListUiState(
    /** Articolele vizibile pentru filtrul selectat. */
    val items: List<ShoppingItem> = emptyList(),
    /** Aceleași articole, grupate pe magazin, cu subtotal pe grup. */
    val sections: List<ShoppingSection> = emptyList(),
    /** Totalul estimat al tuturor produselor din magazinul selectat. */
    val estimatedTotal: Double = 0.0,
    /** Subtotalul produselor bifate (în coș). */
    val boughtTotal: Double = 0.0,
    val storeFilter: StoreFilter = StoreFilter.ALL,
    /** Dacă descrierile de preț apar pe articole și pe sugestii. */
    val showPrices: Boolean = true,
    /** Bugetul setat de utilizator, în lei; null dacă nu există. Se compară cu [estimatedTotal]. */
    val budget: Double? = null,
    val budgetExceeded: Boolean = false,
    /** Toate articolele vizibile sunt bifate (coșul este complet). */
    val allBought: Boolean = false,
    val query: String = "",
    val suggestions: List<CatalogProduct> = emptyList(),
    val errorMessage: String? = null,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class ShoppingListViewModel(
    private val repository: ShoppingRepository,
    private val preferences: SharedPreferences,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val errorMessage = MutableStateFlow<String?>(null)
    private val storeFilter = MutableStateFlow(StoreFilter.ALL)
    private val showPrices = MutableStateFlow(preferences.getBoolean(KEY_SHOW_PRICES, true))
    private val budget = MutableStateFlow(preferences.getString(KEY_BUDGET, null)?.toDoubleOrNull())

    private val removed = MutableSharedFlow<ShoppingItem>(
        extraBufferCapacity = REMOVED_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Articolele șterse recent, pentru care UI-ul oferă „Anulează”. */
    val removedItems: SharedFlow<ShoppingItem> = removed.asSharedFlow()

    private val suggestions: Flow<List<CatalogProduct>> = query
        .debounce(SEARCH_DEBOUNCE_MS)
        .distinctUntilChanged()
        .combine(storeFilter) { text, filter -> text to filter }
        .flatMapLatest { (text, filter) ->
            if (text.isBlank()) flowOf(emptyList()) else repository.searchCatalog(text, filter.targetStore)
        }

    private val filterAndPrices = combine(storeFilter, showPrices, budget) { selected, prices, limit ->
        Triple(selected, prices, limit)
    }

    val uiState: StateFlow<ShoppingListUiState> = combine(
        repository.observeShoppingItems(),
        query,
        suggestions,
        errorMessage,
        filterAndPrices,
    ) { items, currentQuery, matches, error, filterAndPrice ->
        val (selected, prices, limit) = filterAndPrice
        val visible = items.visibleFor(selected)
        val total = estimatedTotalFor(items, selected)
        ShoppingListUiState(
            items = visible,
            sections = visible.bySection(),
            estimatedTotal = total,
            boughtTotal = boughtTotalFor(items, selected),
            storeFilter = selected,
            showPrices = prices,
            budget = limit,
            budgetExceeded = isOverBudget(total, limit),
            allBought = visible.isNotEmpty() && visible.all { it.isBought },
            query = currentQuery,
            suggestions = matches.filter { product ->
                selected.targetStore == null || product.storeName.toTargetStore() == selected.targetStore
            },
            errorMessage = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = ShoppingListUiState(),
    )

    fun onQueryChanged(value: String) {
        query.value = value
    }

    fun onStoreFilterSelected(filter: StoreFilter) {
        storeFilter.value = filter
    }

    /** Arată sau ascunde descrierile de preț; alegerea se păstrează între sesiuni. */
    fun setShowPrices(value: Boolean) {
        showPrices.value = value
        preferences.edit { putBoolean(KEY_SHOW_PRICES, value) }
    }

    /** Setează bugetul (în lei); null îl șterge. Se păstrează între sesiuni. */
    fun setBudget(value: Double?) {
        budget.value = value
        preferences.edit {
            if (value == null) remove(KEY_BUDGET) else putString(KEY_BUDGET, value.toString())
        }
    }

    fun dismissError() {
        errorMessage.value = null
    }

    /** Adaugă textul scris: dacă se potrivește exact cu un produs din catalog, folosește prețul din catalog. */
    fun addTypedItem() {
        val state = uiState.value
        val typed = state.query.trim()
        if (typed.isEmpty()) {
            errorMessage.value = "Scrie numele produsului înainte de adăugare."
            return
        }
        val exactMatch = state.suggestions.firstOrNull { it.title.equals(typed, ignoreCase = true) }
        if (exactMatch != null) {
            addFromCatalog(exactMatch)
        } else {
            addFreeText(typed)
        }
    }

    fun addFromCatalog(product: CatalogProduct) {
        addProductToList(product)
        query.value = ""
    }

    /** Adaugă un produs din catalog în listă, în cantitatea dată, fără să modifice textul de căutare. */
    fun addProductToList(product: CatalogProduct, quantity: Int = MIN_QUANTITY) {
        launchSafely {
            repository.addItem(
                ShoppingItem(
                    title = product.title,
                    targetStore = product.storeName.toTargetStore(),
                    estimatedPrice = product.price,
                    quantity = quantity,
                    catalogProductId = product.id,
                ),
            )
        }
    }

    fun toggleBought(item: ShoppingItem) {
        launchSafely { repository.setBought(item.id, !item.isBought) }
    }

    /** Schimbă cantitatea unui articol; valoarea este încadrată între [MIN_QUANTITY] și [MAX_QUANTITY]. */
    fun changeQuantity(item: ShoppingItem, quantity: Int) {
        val bounded = quantity.coerceIn(MIN_QUANTITY, MAX_QUANTITY)
        if (bounded == item.quantity) return
        launchSafely { repository.setQuantity(item.id, bounded) }
    }

    /** Șterge un articol și îl anunță, ca UI-ul să ofere anularea. */
    fun deleteItem(item: ShoppingItem) {
        launchSafely {
            repository.deleteItem(item.id)
            removed.tryEmit(item)
        }
    }

    /** Anulează ștergerea: reinserează articolul așa cum era. */
    fun undoDelete(item: ShoppingItem) {
        launchSafely { repository.restoreItem(item) }
    }

    private fun addFreeText(title: String) {
        launchSafely {
            repository.addItem(ShoppingItem(title = title, targetStore = storeFilter.value.targetStore ?: com.example.shoppinglist.data.TargetStore.GENERAL))
            query.value = ""
        }
    }

    private fun launchSafely(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
                errorMessage.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Operația pe baza de date a eșuat", e)
                errorMessage.value = "Modificarea nu a putut fi salvată. Încearcă din nou."
            }
        }
    }

    companion object {
        private const val TAG = "ShoppingListViewModel"
        private const val SEARCH_DEBOUNCE_MS = 200L
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val REMOVED_BUFFER = 8
        private const val PREFERENCES_NAME = "ui_prefs"
        private const val KEY_SHOW_PRICES = "show_prices"
        private const val KEY_BUDGET = "budget"

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val database = AppDatabase.getInstance(appContext)
                ShoppingListViewModel(
                    repository = ShoppingRepository(
                        database.catalogDao(),
                        database.shoppingDao(),
                        database.priceObservationDao(),
                    ),
                    preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE),
                )
            }
        }
    }
}
