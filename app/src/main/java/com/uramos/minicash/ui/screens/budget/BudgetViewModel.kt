package com.uramos.minicash.ui.screens.budget

import com.uramos.minicash.data.Ledger
import com.uramos.minicash.i18n.AppStrings
import com.uramos.minicash.R
import com.uramos.minicash.i18n.appLocale
import com.uramos.minicash.i18n.appDateFormat
import com.uramos.minicash.i18n.toCents
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uramos.minicash.data.local.dao.AccountDao
import com.uramos.minicash.data.local.dao.BudgetDao
import com.uramos.minicash.data.local.dao.CategoryDao
import com.uramos.minicash.data.local.dao.TransactionDao
import com.uramos.minicash.data.local.entities.AccountEntity
import com.uramos.minicash.data.local.entities.BudgetItemEntity
import com.uramos.minicash.data.local.entities.BudgetItemType
import com.uramos.minicash.data.local.entities.CategoryEntity
import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Immutable
data class BudgetSummary(
    val executedIncome: Long = 0L,
    val executedReimbursement: Long = 0L,
    val paidExpense: Long = 0L,
    val actualFreeAmount: Long = 0L,
    val expectedIncome: Long = 0L,
    val expectedReimbursement: Long = 0L,
    val expectedExpense: Long = 0L,
    val projectedFreeAmount: Long = 0L
)

@Immutable
data class BudgetUiState(
    val currentMonthLabel: String = "",
    val selectedFortnight: Int = 1,
    val fortnightKey: String = "",
    val summary: BudgetSummary = BudgetSummary(),
    val items: List<BudgetItemEntity> = emptyList(),
    val isLoading: Boolean = false
)

class BudgetViewModel(
    private val ledger: Ledger,
    private val budgetDao: BudgetDao,
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao? = null
) : ViewModel() {

    val accounts: StateFlow<List<AccountEntity>> = accountDao.getAllActiveAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = (categoryDao?.getAllActiveCategories() ?: kotlinx.coroutines.flow.flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Quincena que se ve; nula mientras se decide con cuál abrir (ver [defaultFortnight]). */
    private val selected = MutableStateFlow<Fortnight?>(null)

    init {
        viewModelScope.launch {
            val today = LocalDate.now()
            val lastPaid = Fortnight.containing(today).shifted(-1)
            val items = listOf(lastPaid, lastPaid.shifted(1)).associateWith { budgetDao.getItemsByFortnightList(it.key) }
            selected.value = defaultFortnight(today) { items[it].orEmpty() }
        }
    }

    val uiState: StateFlow<BudgetUiState> = selected.filterNotNull().flatMapLatest { fortnight ->
        val monthDate = Date.from(LocalDate.of(fortnight.year, fortnight.month, 1).atStartOfDay(ZoneId.systemDefault()).toInstant())
        val label = appDateFormat("MMMM yyyy").format(monthDate).replaceFirstChar { it.uppercase() }
        budgetDao.getItemsByFortnight(fortnight.key).map { unsorted ->
            val items = sortBudgetItems(unsorted)
            val executedIncome = items.filter { it.type == BudgetItemType.INCOME && it.isPaid }.sumOf { it.amount }
            val executedReimbursement = items.filter { it.type == BudgetItemType.REIMBURSEMENT && it.isPaid }.sumOf { it.amount }
            val paidExpense = items.filter { it.type == BudgetItemType.EXPENSE && it.isPaid }.sumOf { it.amount }
            val actualFree = (executedIncome + executedReimbursement) - paidExpense

            val expectedIncome = items.filter { it.type == BudgetItemType.INCOME }.sumOf { it.amount }
            val expectedReimbursement = items.filter { it.type == BudgetItemType.REIMBURSEMENT }.sumOf { it.amount }
            val expectedExpense = items.filter { it.type == BudgetItemType.EXPENSE }.sumOf { it.amount }
            val projectedFree = (expectedIncome + expectedReimbursement) - expectedExpense

            BudgetUiState(
                currentMonthLabel = label,
                selectedFortnight = fortnight.half,
                fortnightKey = fortnight.key,
                summary = BudgetSummary(
                    executedIncome = executedIncome,
                    executedReimbursement = executedReimbursement,
                    paidExpense = paidExpense,
                    actualFreeAmount = actualFree,
                    expectedIncome = expectedIncome,
                    expectedReimbursement = expectedReimbursement,
                    expectedExpense = expectedExpense,
                    projectedFreeAmount = projectedFree
                ),
                items = items,
                isLoading = false
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BudgetUiState(isLoading = true))

    /** Elige la primera o la segunda quincena del mes que se está viendo. */
    fun selectFortnight(half: Int) {
        selected.update { it?.copy(half = half) }
    }

    /** Las flechas avanzan y retroceden de quincena en quincena, pasando de mes cuando toca. */
    fun nextFortnight() {
        selected.update { it?.shifted(1) }
    }

    fun previousFortnight() {
        selected.update { it?.shifted(-1) }
    }

    suspend fun getItemsForFortnightList(sourceKey: String): List<BudgetItemEntity> {
        return budgetDao.getItemsByFortnightList(sourceKey)
    }

    fun copyFortnight(
        sourceKey: String,
        targetKey: String,
        targetYear: Int,
        targetMonth: Int,
        itemIds: Set<Long>? = null,
        onSuccess: (Int) -> Unit
    ) {
        if (sourceKey.isBlank() || targetKey.isBlank()) return

        viewModelScope.launch {
            val sourceItems = budgetDao.getItemsByFortnightList(sourceKey)
                .filter { itemIds == null || it.id in itemIds }
            if (sourceItems.isNotEmpty()) {
                val clonedItems = sourceItems.map { item ->
                    val newDueDate = item.dueDate?.let { shiftDueDate(it, sourceKey, targetYear, targetMonth) }

                    item.copy(
                        id = 0,
                        fortnightKey = targetKey,
                        isPaid = false,
                        dueDate = newDueDate,
                        displayOrder = item.displayOrder
                    )
                }
                budgetDao.insertItems(clonedItems)
                onSuccess(clonedItems.size)
            } else {
                onSuccess(0)
            }
        }
    }

    fun cloneItemsFromFortnight(sourceKey: String, onSuccess: (Int) -> Unit) {
        val currentKey = uiState.value.fortnightKey
        if (currentKey.isBlank()) return
        val parts = currentKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)
        copyFortnight(sourceKey, currentKey, year, month, null, onSuccess)
    }

    fun markItemAsPaidWithTransaction(
        item: BudgetItemEntity,
        accountId: Long,
        categoryId: Long? = null,
        createTransaction: Boolean
    ) {
        viewModelScope.launch {
            // El movimiento y la marca de pagado se confirman juntos
            ledger.atomically {
                if (createTransaction) {
                    when (item.type) {
                        BudgetItemType.EXPENSE -> {
                            add(
                                TransactionEntity(
                                    sourceAccountId = accountId,
                                    categoryId = categoryId,
                                    amount = item.amount,
                                    type = TransactionType.EXPENSE,
                                    date = executedAt(item.dueDate),
                                    note = AppStrings.get(R.string.budget_tx_note, item.concept)
                                )
                            )
                        }
                        BudgetItemType.REIMBURSEMENT, BudgetItemType.INCOME -> {
                            add(
                                TransactionEntity(
                                    sourceAccountId = accountId,
                                    categoryId = categoryId,
                                    amount = item.amount,
                                    type = TransactionType.INCOME,
                                    date = executedAt(item.dueDate),
                                    note = AppStrings.get(R.string.budget_tx_note_typed, item.type.displayName, item.concept)
                                )
                            )
                        }
                    }
                }
                budgetDao.updateItem(item.copy(isPaid = true))
            }
        }
    }

    fun toggleItemPaid(item: BudgetItemEntity) {
        viewModelScope.launch {
            budgetDao.updateItem(item.copy(isPaid = !item.isPaid))
        }
    }

    fun addItem(concept: String, amountDouble: Double, type: BudgetItemType, responsible: String, dueDate: Long? = null) {
        val key = uiState.value.fortnightKey
        if (key.isBlank() || concept.isBlank()) return

        viewModelScope.launch {
            budgetDao.insertItem(
                BudgetItemEntity(
                    concept = concept,
                    amount = amountDouble.toCents(),
                    type = type,
                    responsible = responsible,
                    dueDate = dueDate,
                    fortnightKey = key,
                    isPaid = false,
                    displayOrder = uiState.value.items.size
                )
            )
        }
    }

    fun updateBudgetItem(item: BudgetItemEntity, concept: String, amountDouble: Double, type: BudgetItemType, responsible: String, dueDate: Long?) {
        viewModelScope.launch {
            budgetDao.updateItem(
                item.copy(
                    concept = concept,
                    amount = amountDouble.toCents(),
                    type = type,
                    responsible = responsible,
                    dueDate = dueDate
                )
            )
        }
    }

    fun deleteItem(item: BudgetItemEntity) {
        viewModelScope.launch {
            budgetDao.deleteItem(item)
        }
    }

    /** Deshace el borrado de una partida: se vuelve a insertar con su mismo id, orden y estado. */
    fun restoreItem(item: BudgetItemEntity) {
        viewModelScope.launch {
            budgetDao.insertItems(listOf(item))
        }
    }
}
/** Partidas del tipo elegido con las píldoras del resumen; sin filtro (null) se devuelven todas, en el mismo orden. */
internal fun filterBudgetItems(items: List<BudgetItemEntity>, filter: BudgetItemType?): List<BudgetItemEntity> =
    if (filter == null) items else items.filter { it.type == filter }

/** Fecha con la que se registra un planeado al marcarlo ejecutado: su día y la hora de ahora (o ahora mismo si no tiene día). */
internal fun executedAt(dueDate: Long?, now: Long = System.currentTimeMillis()): Long =
    if (dueDate == null) now else com.uramos.minicash.ui.utils.combineDayAndTime(dueDate, now)
