package com.uramos.minicash.ui.transactions

import kotlinx.coroutines.Job
import com.uramos.minicash.ui.components.processKeypadPress
import com.uramos.minicash.ui.components.evaluateMathExpression
import com.uramos.minicash.ui.components.centsToExpression
import com.uramos.minicash.data.Ledger
import com.uramos.minicash.data.Settles
import com.uramos.minicash.i18n.AppStrings
import com.uramos.minicash.R
import com.uramos.minicash.data.local.dao.findOrCreateByName
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uramos.minicash.data.local.dao.AccountDao
import com.uramos.minicash.data.local.dao.CategoryDao
import com.uramos.minicash.data.local.dao.TransactionDao
import com.uramos.minicash.data.local.entities.AccountEntity
import com.uramos.minicash.data.local.entities.CategoryEntity
import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

data class AutocompleteSuggestion(
    val concept: String,
    val categoryId: Long?,
    val categoryName: String?,
    val sourceAccountId: Long,
    val accountName: String
)

data class AddTransactionUiState(
    val type: TransactionType = TransactionType.EXPENSE,
    val concept: String = "",
    val note: String = "",
    val amountExpression: String = "",
    val calculatedAmount: Double = 0.0,
    val selectedAccountId: Long? = null,
    val selectedDestinationAccountId: Long? = null,
    val selectedCategoryId: Long? = null,
    val selectedDate: Long = System.currentTimeMillis(),
    val autocompleteSuggestions: List<AutocompleteSuggestion> = emptyList(),
    /** Planeado o cuota que se está pagando con este formulario. */
    val settles: Settles? = null,
    /** Lo elegido a mano no lo pisa el llenado automático. */
    val categoryByUser: Boolean = false,
    val accountByUser: Boolean = false,
    /** Lo llenado solo se retira si el concepto deja de coincidir. */
    val categoryAuto: Boolean = false,
    val accountAuto: Boolean = false,
    /** Viene de un borrador retomado: al cerrarse vuelve a ser borrador aunque no se le toque nada. */
    val resumed: Boolean = false
)

class AddTransactionViewModel(
    private val ledger: Ledger,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao
) : ViewModel() {

    val accounts: StateFlow<List<AccountEntity>> = accountDao.getAllAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = categoryDao.getAllActiveCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(AddTransactionUiState())
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()

    /** El historial se lee una vez por hoja abierta, no en cada tecla. */
    private var history: List<TransactionEntity>? = null
    private var suggestionsJob: Job? = null

    fun onTypeChange(type: TransactionType) {
        suggestionsJob?.cancel()
        _uiState.update {
            it.copy(
                type = type,
                selectedCategoryId = null,
                categoryByUser = false,
                categoryAuto = false,
                selectedAccountId = if (it.accountAuto) null else it.selectedAccountId,
                accountAuto = false,
                autocompleteSuggestions = emptyList()
            )
        }
        // Con el concepto ya escrito, el otro tipo tiene su propio historial
        if (_uiState.value.concept.isNotBlank()) onConceptChange(_uiState.value.concept)
    }

    /** Aplica categoría y cuenta de [source]; sin coincidencia retira solo lo que se había llenado así. */
    private fun autoFill(source: TransactionEntity?) {
        _uiState.update { state ->
            state.copy(
                selectedCategoryId = when {
                    state.categoryByUser -> state.selectedCategoryId
                    source != null -> source.categoryId
                    state.categoryAuto -> null
                    else -> state.selectedCategoryId
                },
                categoryAuto = !state.categoryByUser && source != null,
                selectedAccountId = when {
                    state.accountByUser -> state.selectedAccountId
                    source != null -> source.sourceAccountId
                    state.accountAuto -> null
                    else -> state.selectedAccountId
                },
                accountAuto = !state.accountByUser && source != null
            )
        }
    }

    fun onConceptChange(concept: String) {
        _uiState.update { it.copy(concept = concept) }

        // La búsqueda anterior ya no vale: si terminara tarde pisaría las sugerencias de lo que se ve ahora
        suggestionsJob?.cancel()
        val normalizedQuery = normalizeConcept(concept)
        val currentType = _uiState.value.type

        if (normalizedQuery.isEmpty() || currentType == TransactionType.TRANSFER) {
            autoFill(null)
            _uiState.update { it.copy(autocompleteSuggestions = emptyList()) }
            return
        }

        suggestionsJob = viewModelScope.launch {
            val sortedTx = history ?: transactionDao.getAllTransactionsList().sortedByDescending { it.date }.also { history = it }
            val allCategories = categoryDao.getAllCategoriesList()
            val allAccounts = accountDao.getAllAccountsList()

            autoFill(
                autoFillSource(
                    concept, currentType, sortedTx,
                    categoryIds = allCategories.filter { it.isActive }.map { it.id }.toSet(),
                    accountIds = allAccounts.map { it.id }.toSet()
                )
            )

            val uniqueMatches = if (normalizedQuery.length < 2) emptyList() else sortedTx
                .filter { it.type == currentType && it.concept().isNotEmpty() && normalizeConcept(it.concept()).contains(normalizedQuery) }
                .distinctBy { Triple(normalizeConcept(it.concept()), it.categoryId, it.sourceAccountId) }
                .take(5)

            // Si la única coincidencia ya está puesta tal cual, no hay nada que sugerir
            val current = _uiState.value
            val alreadyApplied = uniqueMatches.singleOrNull()?.let {
                current.concept.trim() == it.concept() &&
                    current.selectedCategoryId == it.categoryId &&
                    current.selectedAccountId == it.sourceAccountId
            } == true

            val suggestions = if (alreadyApplied) emptyList() else uniqueMatches.map { match ->
                AutocompleteSuggestion(
                    concept = match.concept(),
                    categoryId = match.categoryId,
                    categoryName = match.categoryId?.let { id -> allCategories.firstOrNull { it.id == id }?.name },
                    sourceAccountId = match.sourceAccountId,
                    accountName = allAccounts.firstOrNull { it.id == match.sourceAccountId }?.name ?: AppStrings.get(R.string.tx_account)
                )
            }
            _uiState.update { it.copy(autocompleteSuggestions = suggestions) }
        }
    }

    /** Si el concepto es solo un número y falta el monto, lo pasa al monto y deja el concepto libre. */
    fun moveConceptToAmount(): Boolean {
        val state = _uiState.value
        if (state.type == TransactionType.TRANSFER || state.amountExpression.isNotBlank()) return false
        val amount = amountFromConcept(state.concept) ?: return false
        _uiState.update { it.copy(amountExpression = amount, calculatedAmount = evaluateMathExpression(amount)) }
        onConceptChange("")
        return true
    }

    fun applySuggestion(suggestion: AutocompleteSuggestion) {
        suggestionsJob?.cancel()
        _uiState.update { state ->
            state.copy(
                concept = suggestion.concept,
                selectedCategoryId = suggestion.categoryId ?: state.selectedCategoryId,
                selectedAccountId = suggestion.sourceAccountId,
                categoryByUser = suggestion.categoryId != null || state.categoryByUser,
                accountByUser = true,
                autocompleteSuggestions = emptyList()
            )
        }
    }

    fun onKeypadPress(key: String) {
        _uiState.update { state ->
            val expression = processKeypadPress(state.amountExpression, key)
            state.copy(amountExpression = expression, calculatedAmount = evaluateMathExpression(expression))
        }
    }

    fun resetState() {
        suggestionsJob?.cancel()
        history = null
        _uiState.value = AddTransactionUiState()
    }

    fun resetForm() {
        resetState()
    }

    private val _draft = MutableStateFlow<AddTransactionUiState?>(null)

    /** Lo que se cerró a medias; vive unos segundos, solo en memoria. */
    val draft: StateFlow<AddTransactionUiState?> = _draft.asStateFlow()

    fun keepDraft() {
        _draft.value = _uiState.value.copy(autocompleteSuggestions = emptyList())
    }

    fun resumeDraft() {
        val saved = _draft.value ?: return
        _draft.value = null
        resetState()
        _uiState.value = saved.copy(resumed = true)
    }

    fun discardDraft() {
        _draft.value = null
    }

    fun onNoteChange(note: String) {
        _uiState.update { it.copy(note = note) }
    }

    fun setNotes(notes: String) {
        onNoteChange(notes)
    }

    fun setConcept(concept: String) {
        onConceptChange(concept)
    }

    fun onAccountSelect(accountId: Long) {
        _uiState.update { it.copy(selectedAccountId = accountId, accountByUser = true, accountAuto = false) }
    }

    fun setSourceAccount(accountId: Long) {
        onAccountSelect(accountId)
    }

    fun onDestinationAccountSelect(accountId: Long) {
        _uiState.update { it.copy(selectedDestinationAccountId = accountId) }
    }

    fun setDestinationAccount(accountId: Long) {
        onDestinationAccountSelect(accountId)
    }

    fun onCategorySelect(categoryId: Long) {
        _uiState.update { it.copy(selectedCategoryId = categoryId, categoryByUser = true, categoryAuto = false) }
    }

    fun prefillForBudgetItem(item: com.uramos.minicash.data.local.entities.BudgetItemEntity) {
        val txType = when (item.type) {
            com.uramos.minicash.data.local.entities.BudgetItemType.EXPENSE -> TransactionType.EXPENSE
            com.uramos.minicash.data.local.entities.BudgetItemType.REIMBURSEMENT, com.uramos.minicash.data.local.entities.BudgetItemType.INCOME -> TransactionType.INCOME
        }
        val amountCents = item.amount
        val amountDouble = amountCents / 100.0

        _uiState.update { state ->
            state.copy(
                type = txType,
                settles = Settles.BudgetItem(item.id),
                concept = item.concept.trim(),
                note = "",
                amountExpression = if (amountCents > 0) centsToExpression(amountCents) else "",
                calculatedAmount = amountDouble,
                selectedDate = System.currentTimeMillis()
            )
        }
    }

    /** El formulario deja de pagar lo que traía, p. ej. si un atajo lo reutiliza para otro movimiento. */
    fun forgetSettlement() {
        _uiState.update { it.copy(settles = null) }
    }

    fun prefillForCredit(creditId: Long, amountCents: Long, conceptStr: String, notesStr: String) {
        val amountDouble = amountCents / 100.0
        _uiState.update { state ->
            state.copy(
                type = TransactionType.EXPENSE,
                settles = Settles.Installment(creditId),
                concept = conceptStr.trim(),
                note = "",
                amountExpression = if (amountCents > 0) centsToExpression(amountCents) else "",
                calculatedAmount = amountDouble,
                selectedDate = System.currentTimeMillis()
            )
        }
    }

    /** Alta rápida: reutiliza la categoría si ya existe con ese nombre y la deja seleccionada. */
    fun addCategory(name: String, type: TransactionType) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = categoryDao.findOrCreateByName(name, type)
            _uiState.update { it.copy(selectedCategoryId = id, categoryByUser = true, categoryAuto = false) }
        }
    }

    fun onDateChange(dateMillis: Long) {
        _uiState.update { it.copy(selectedDate = dateMillis) }
    }

    private var saving = false

    fun saveTransaction(onSuccess: () -> Unit) {
        val state = _uiState.value
        val amountDouble = if (state.calculatedAmount > 0.0) {
            state.calculatedAmount
        } else {
            evaluateMathExpression(state.amountExpression).takeIf { it > 0.0 }
                ?: state.amountExpression.toDoubleOrNull()
                ?: return
        }
        val amountCents = (amountDouble * 100.0).roundToLong()
        if (amountCents <= 0L) return

        // Un segundo toque antes de terminar de guardar no registra el movimiento dos veces
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                if (state.type == TransactionType.TRANSFER) {
                    val (source, destination) = resolveTransferAccounts(state.selectedAccountId, state.selectedDestinationAccountId, accounts.value)
                        ?: return@launch
                    val sourceId = source.id
                    val destId = destination.id

                    val conceptStr = state.concept.ifBlank { AppStrings.get(R.string.tx_type_transfer) }
                    val finalNote = if (state.note.isNotBlank()) "$conceptStr • ${state.note}" else conceptStr

                    ledger.add(
                        TransactionEntity(
                            sourceAccountId = sourceId,
                            destinationAccountId = destId,
                            categoryId = null,
                            amount = amountCents,
                            type = TransactionType.TRANSFER,
                            date = state.selectedDate,
                            note = finalNote
                        ),
                        state.settles
                    )
                    resetForm()
                    onSuccess()
                } else {
                    val sourceId = state.selectedAccountId ?: defaultAccountFor(state.type, accounts.value)?.id ?: return@launch
                    val categoryId = state.selectedCategoryId ?: return@launch
                    if (state.concept.isBlank()) return@launch

                    val finalNote = if (state.note.isNotBlank()) "${state.concept.trim()} • ${state.note.trim()}" else state.concept.trim()

                    ledger.add(
                        TransactionEntity(
                            sourceAccountId = sourceId,
                            categoryId = categoryId,
                            amount = amountCents,
                            type = state.type,
                            date = state.selectedDate,
                            note = finalNote
                        ),
                        state.settles
                    )
                    resetForm()
                    onSuccess()
                }
            } finally {
                saving = false
            }
        }
    }
}

/**
 * Cuenta que se propone mientras el usuario no elige una: en transferencias, la de mayor saldo (suele ser el
 * origen); en gastos e ingresos, la primera de la lista. Con saldos iguales gana la primera.
 */
fun defaultAccountFor(type: TransactionType, accounts: List<AccountEntity>): AccountEntity? =
    if (type == TransactionType.TRANSFER) accounts.maxByOrNull { it.balance } else accounts.firstOrNull()

/**
 * Origen y destino de una transferencia tal como los muestra la hoja: el origen elegido (o el propuesto por
 * [defaultAccountFor]) y el destino elegido, siempre distinto del origen; si no hay uno válido, la primera cuenta que no
 * sea el origen. La hoja y el guardado usan esta misma regla para que el botón «Guardar» nunca esté activo sin poder
 * guardar. Nulo si no hay dos cuentas distintas.
 */
fun resolveTransferAccounts(
    selectedSourceId: Long?,
    selectedDestinationId: Long?,
    accounts: List<AccountEntity>
): Pair<AccountEntity, AccountEntity>? {
    val source = accounts.firstOrNull { it.id == selectedSourceId }
        ?: defaultAccountFor(TransactionType.TRANSFER, accounts)
        ?: return null
    val destination = accounts.firstOrNull { it.id == selectedDestinationId && it.id != source.id }
        ?: accounts.firstOrNull { it.id != source.id }
        ?: return null
    return source to destination
}
