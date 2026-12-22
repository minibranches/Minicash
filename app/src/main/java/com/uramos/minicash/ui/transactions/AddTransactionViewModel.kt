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
    val settles: Settles? = null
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
        _uiState.update { it.copy(type = type, selectedCategoryId = null, autocompleteSuggestions = emptyList()) }
    }

    private fun normalizeText(input: String): String {
        val normalized = java.text.Normalizer.normalize(input.trim(), java.text.Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase()
    }

    fun onConceptChange(concept: String) {
        _uiState.update { it.copy(concept = concept) }

        // La búsqueda anterior ya no vale: si terminara tarde pisaría las sugerencias de lo que se ve ahora
        suggestionsJob?.cancel()
        val normalizedQuery = normalizeText(concept)
        val currentType = _uiState.value.type

        if (normalizedQuery.length >= 2 && currentType != TransactionType.TRANSFER) {
            suggestionsJob = viewModelScope.launch {
                val sortedTx = history ?: transactionDao.getAllTransactionsList().sortedByDescending { it.date }.also { history = it }

                val matchingTxList = sortedTx.filter { tx ->
                    if (tx.type != currentType) return@filter false
                    val txConcept = tx.note?.substringBefore(" • ")?.trim().orEmpty()
                    txConcept.isNotEmpty() && normalizeText(txConcept).contains(normalizedQuery)
                }

                val uniqueMatches = matchingTxList
                    .distinctBy { tx ->
                        val txConcept = tx.note?.substringBefore(" • ")?.trim().orEmpty()
                        Triple(
                            normalizeText(txConcept),
                            tx.categoryId,
                            tx.sourceAccountId
                        )
                    }
                    .take(5)

                if (uniqueMatches.size == 1) {
                    val singleMatch = uniqueMatches.first()
                    val singleConcept = singleMatch.note?.substringBefore(" • ")?.trim().orEmpty()
                    val currentState = _uiState.value
                    if (currentState.concept.trim() == singleConcept &&
                        currentState.selectedCategoryId == singleMatch.categoryId &&
                        currentState.selectedAccountId == singleMatch.sourceAccountId) {
                        _uiState.update { it.copy(autocompleteSuggestions = emptyList()) }
                        return@launch
                    }
                }

                if (uniqueMatches.isNotEmpty()) {
                    val allCategories = categoryDao.getAllCategoriesList()
                    val allAccounts = accountDao.getAllAccountsList()

                    val suggestions = uniqueMatches.map { match ->
                        val conceptStr = match.note?.substringBefore(" • ")?.trim() ?: concept.trim()
                        val catName = match.categoryId?.let { catId ->
                            allCategories.firstOrNull { it.id == catId }?.name
                        }
                        val accName = allAccounts.firstOrNull { it.id == match.sourceAccountId }?.name ?: AppStrings.get(R.string.tx_account)

                        AutocompleteSuggestion(
                            concept = conceptStr,
                            categoryId = match.categoryId,
                            categoryName = catName,
                            sourceAccountId = match.sourceAccountId,
                            accountName = accName
                        )
                    }
                    _uiState.update { it.copy(autocompleteSuggestions = suggestions) }
                } else {
                    _uiState.update { it.copy(autocompleteSuggestions = emptyList()) }
                }
            }
        } else {
            _uiState.update { it.copy(autocompleteSuggestions = emptyList()) }
        }
    }

    fun applySuggestion(suggestion: AutocompleteSuggestion) {
        suggestionsJob?.cancel()
        _uiState.update { state ->
            state.copy(
                concept = suggestion.concept,
                selectedCategoryId = suggestion.categoryId ?: state.selectedCategoryId,
                selectedAccountId = suggestion.sourceAccountId,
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
        _uiState.update { it.copy(selectedAccountId = accountId) }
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
        _uiState.update { it.copy(selectedCategoryId = categoryId) }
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
            _uiState.update { it.copy(selectedCategoryId = id) }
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
