package com.uramos.minicash.ui.screens.budget

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uramos.minicash.ui.components.centsToExpression
import com.uramos.minicash.ui.utils.asIconTint
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import com.uramos.minicash.ui.components.MinicashTonalButton
import com.uramos.minicash.i18n.AppStrings
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.uramos.minicash.R
import com.uramos.minicash.i18n.appLocale
import com.uramos.minicash.i18n.appDateFormat
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.itemsIndexed
import com.uramos.minicash.ui.utils.rememberTabListBottomPadding
import androidx.compose.material.icons.outlined.ContentCopy
import com.uramos.minicash.ui.components.TabActionButton
import com.uramos.minicash.ui.components.LocalBottomBlurBand
import androidx.compose.ui.unit.sp
import com.uramos.minicash.ui.components.StatPill
import com.uramos.minicash.ui.theme.screenBackground
import com.uramos.minicash.ui.theme.cardSurface
import com.uramos.minicash.ui.theme.trackSurface
import com.uramos.minicash.ui.theme.sheetBackground
import com.uramos.minicash.ui.components.underHeaderBlur
import com.uramos.minicash.ui.components.BlurHeaderScaffold
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import com.uramos.minicash.ui.utils.normalizeLocalToUtcMillis
import com.uramos.minicash.ui.components.MinicashLoading
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.compositeOver
import com.uramos.minicash.ui.components.MinicashBackButton
import com.uramos.minicash.ui.components.TabTopBarActions
import androidx.compose.material3.Checkbox
import com.uramos.minicash.ui.theme.minicashSpatialSpec
import com.uramos.minicash.ui.theme.minicashFastSpatialSpec
import androidx.compose.material3.MaterialShapes
import androidx.graphics.shapes.Morph
import com.uramos.minicash.ui.components.MorphShape
import com.uramos.minicash.ui.theme.minicashEffectsSpec
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import com.uramos.minicash.i18n.toCompactCurrency
import com.uramos.minicash.ui.components.WavyProgressIndicator
import sh.calvin.reorderable.rememberReorderableLazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import com.uramos.minicash.ui.components.GuardedModalBottomSheet
import com.uramos.minicash.ui.components.MinicashAlertDialog
import com.uramos.minicash.ui.components.MinicashSegmentedChoice
import com.uramos.minicash.ui.components.MinicashTextButton
import com.uramos.minicash.ui.components.MinicashFilledButton
import com.uramos.minicash.ui.components.MinicashIconButton
import com.uramos.minicash.ui.components.MinicashOutlinedButton
import com.uramos.minicash.ui.components.MinicashTonalIconButton
import androidx.compose.material.icons.filled.DragHandle
import sh.calvin.reorderable.ReorderableItem
import com.uramos.minicash.ui.components.WithoutMinTouchTarget
import com.uramos.minicash.ui.components.listEntrance
import com.uramos.minicash.ui.components.rememberEntranceTracker
import com.uramos.minicash.ui.components.DiscardChangesDialog
import com.uramos.minicash.ui.components.rememberDiscardGuard
import com.uramos.minicash.i18n.toCents
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import com.uramos.minicash.ui.theme.MinicashShapes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import com.uramos.minicash.ui.components.MinicashSwipeNumpad
import com.uramos.minicash.ui.transactions.KeypadButton
import com.uramos.minicash.ui.utils.normalizeUtcToLocalMillis
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.uramos.minicash.ui.utils.FLOATING_NAV_CLEARANCE
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import com.uramos.minicash.ui.utils.rememberMinicashHaptics
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.uramos.minicash.data.local.entities.BudgetItemEntity
import com.uramos.minicash.data.local.entities.BudgetItemType
import com.uramos.minicash.ui.components.CardTonalLevel
import androidx.compose.animation.core.snap
import com.uramos.minicash.ui.components.MinicashCard
import com.uramos.minicash.ui.components.MinicashEmptyState
import com.uramos.minicash.ui.components.MoneyDisplayType
import com.uramos.minicash.ui.components.MoneyTextView
import com.uramos.minicash.ui.components.MinicashButton
import com.uramos.minicash.ui.components.MinicashPillTabs
import com.uramos.minicash.ui.components.rememberSegmentedShape
import com.uramos.minicash.ui.theme.LocalAnimationRestriction
import com.uramos.minicash.ui.theme.MinicashThemeExtensions
import com.uramos.minicash.ui.utils.formatTransactionDate
import com.uramos.minicash.i18n.toCurrencyFormat
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BudgetScreen(
    viewModel: BudgetViewModel,
    listState: LazyGridState = rememberLazyGridState(),
    showAddDialogExternal: Boolean = false,
    onAddDialogExternalHandled: () -> Unit = {},
    onOpenAddTransactionForBudgetItem: ((BudgetItemEntity) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onOpenReports: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val spacing = MinicashThemeExtensions.spacing
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val haptics = rememberMinicashHaptics()

    val entranceTracker = rememberEntranceTracker()

    var showAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(showAddDialogExternal) {
        if (showAddDialogExternal) {
            showAddDialog = true
            onAddDialogExternalHandled()
        }
    }
    var showSelectiveCloneDialog by remember { mutableStateOf(false) }
    var itemToPay by remember { mutableStateOf<BudgetItemEntity?>(null) }
    var itemToEdit by remember { mutableStateOf<BudgetItemEntity?>(null) }

    // Filtro rápido por tipo con las píldoras del resumen: un toque filtra y otro lo quita
    var typeFilter by rememberSaveable { mutableStateOf<BudgetItemType?>(null) }

    // Los planeados llegan ya ordenados por fecha (ver sortBudgetItems); el filtro conserva ese orden
    val visibleItems = remember(state.items, typeFilter) { filterBudgetItems(state.items, typeFilter) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.screenBackground,
        contentWindowInsets = WindowInsets(0.dp),
        snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.padding(bottom = FLOATING_NAV_CLEARANCE)) },
    ) { paddingValues ->
        BlurHeaderScaffold(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            listState = listState,
            header = {
                TopAppBar(
                                    windowInsets = WindowInsets(0.dp),
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = Color.Transparent
                                    ),
                                    navigationIcon = { onBack?.let { MinicashBackButton(onClick = it) } },
                                    title = {
                                        Text(
                                            stringResource(R.string.nav_budget),
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    actions = {
                                        TabActionButton(
                                            icon = Icons.Outlined.ContentCopy,
                                            contentDescription = stringResource(R.string.budget_copy_cd),
                                            onClick = { showSelectiveCloneDialog = true }
                                        )
                                        TabTopBarActions(onOpenReports = onOpenReports, onOpenSettings = onOpenSettings)
                                    }
                                )
            },
            pinned = {
                Column {
                    BudgetPeriodBar(
                                    monthLabel = state.currentMonthLabel,
                                    fortnight = state.selectedFortnight,
                                    onPrevious = {
                                        haptics.tick()
                                        viewModel.previousFortnight()
                                    },
                                    onNext = {
                                        haptics.tick()
                                        viewModel.nextFortnight()
                                    },
                                    onSelectFortnight = {
                                        haptics.tick()
                                        viewModel.selectFortnight(it)
                                    },
                                    modifier = Modifier.padding(horizontal = spacing.screen, vertical = spacing.extraSmall)
                                )
                }
            }
        ) { headerHeight ->
            // Una sola fila: mes y quincena


            // El resumen va dentro de la cuadrícula para que se desplace junto con las partidas
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = listState,
                modifier = Modifier.fillMaxSize().underHeaderBlur(headerHeight, bottomBand = LocalBottomBlurBand.current, listState = listState),
                contentPadding = PaddingValues(
                    top = headerHeight + spacing.standard,
                    start = spacing.screen,
                    end = spacing.screen,
                    bottom = rememberTabListBottomPadding()
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "budget_summary", span = { GridItemSpan(maxLineSpan) }) {
                    BudgetSummaryCard(
                        summary = state.summary,
                        typeFilter = typeFilter,
                        onTypeFilterSelect = { type ->
                            haptics.tick()
                            typeFilter = if (typeFilter == type) null else type
                        }
                    )
                }

                if (visibleItems.isEmpty()) {
                    item(key = "budget_empty", span = { GridItemSpan(maxLineSpan) }) {
                        MinicashEmptyState(
                            icon = Icons.Default.Savings,
                            title = if (typeFilter != null) stringResource(R.string.budget_empty_filtered) else stringResource(R.string.budget_empty),
                            subtitle = if (typeFilter != null) {
                                stringResource(R.string.budget_empty_filter_hint)
                            } else {
                                stringResource(R.string.budget_empty_sub)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = spacing.large)
                        )
                    }
                } else {
                    itemsIndexed(visibleItems, key = { _, item -> item.id }) { index, item ->
                        BudgetItemCard(
                            item = item,
                            onClick = { itemToEdit = item },
                            onToggleExecuted = { itemToPay = item },
                            modifier = Modifier.listEntrance(entranceTracker, item.id, index)
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddBudgetItemDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { concept, amountDouble, itemType, responsible, dueDate ->
                viewModel.addItem(concept, amountDouble, itemType, responsible, dueDate)
                showAddDialog = false
            }
        )
    }

    if (itemToEdit != null) {
        val item = itemToEdit!!
        EditBudgetItemSheet(
            item = item,
            onDismiss = { itemToEdit = null },
            onConfirm = { concept, amountDouble, itemType, responsible, dueDate ->
                viewModel.updateBudgetItem(item, concept, amountDouble, itemType, responsible, dueDate)
                itemToEdit = null
            },
            onDelete = { target ->
                viewModel.deleteItem(target)
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = AppStrings.get(R.string.budget_item_deleted),
                        actionLabel = AppStrings.get(R.string.common_undo),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.restoreItem(target)
                }
                itemToEdit = null
            }
        )
    }

    if (showSelectiveCloneDialog) {
        CopyFortnightSheet(
            viewModel = viewModel,
            onDismiss = { showSelectiveCloneDialog = false },
            onConfirmed = { count ->
                scope.launch {
                    if (count > 0) {
                        snackbarHostState.showSnackbar(AppStrings.plural(R.plurals.budget_copied, count, count))
                    } else {
                        snackbarHostState.showSnackbar(AppStrings.get(R.string.budget_copy_none))
                    }
                }
                showSelectiveCloneDialog = false
            }
        )
    }

    if (itemToPay != null) {
        val item = itemToPay!!
        if (item.isPaid) {
            ReactivateBudgetItemDialog(
                item = item,
                onDismiss = { itemToPay = null },
                onConfirm = {
                    viewModel.toggleItemPaid(item)
                    itemToPay = null
                }
            )
        } else {
            ConfirmPaymentDialog(
                item = item,
                onDismiss = { itemToPay = null },
                onConfirm = { createTx ->
                    haptics.confirm()
                    itemToPay = null
                    // Con movimiento, se marca pagado al guardarlo; si se cierra la hoja, sigue pendiente
                    if (createTx && onOpenAddTransactionForBudgetItem != null) {
                        onOpenAddTransactionForBudgetItem(item)
                    } else {
                        viewModel.toggleItemPaid(item)
                    }
                }
            )
        }
    }
}

/** Selector de periodo en una sola fila: mes con flechas y las dos quincenas. */
@Composable
internal fun BudgetPeriodBar(
    monthLabel: String,
    fortnight: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelectFortnight: (Int) -> Unit,
    modifier: Modifier = Modifier,
    leadingLabel: String? = null
) {
    val isRestricted = LocalAnimationRestriction.current
    val motionScheme = MaterialTheme.motionScheme

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.trackSurface,
        modifier = modifier.fillMaxWidth()
    ) {
        WithoutMinTouchTarget {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (leadingLabel != null) {
                    Text(
                        text = leadingLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp)
                    )
                }
                MinicashIconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.budget_prev_fortnight))
                }
                AnimatedContent(
                    targetState = monthLabel,
                    transitionSpec = {
                        if (isRestricted) {
                            fadeIn(animationSpec = snap()) togetherWith fadeOut(animationSpec = snap())
                        } else {
                            val spatialSpec = motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
                            val effectsSpec = motionScheme.defaultEffectsSpec<Float>()
                            (slideInHorizontally(animationSpec = spatialSpec) { width -> width / 2 } + fadeIn(animationSpec = effectsSpec)) togetherWith
                                (slideOutHorizontally(animationSpec = spatialSpec) { width -> -width / 2 } + fadeOut(animationSpec = effectsSpec))
                        }
                    },
                    label = "budget_month_transition",
                    modifier = Modifier.weight(1f)
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                MinicashIconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.budget_next_fortnight))
                }

                listOf(1, 2).forEach { q ->
                    val selected = q == fortnight
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        animationSpec = minicashEffectsSpec(),
                        label = "fortnight_pill"
                    )
                    Surface(
                        onClick = { onSelectFortnight(q) },
                        shape = CircleShape,
                        color = pillColor,
                        modifier = Modifier
                            .height(40.dp)
                            .widthIn(min = 48.dp)
                            .semantics { contentDescription = AppStrings.get(R.string.budget_fortnight_cd, q) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(
                                text = stringResource(R.string.budget_fortnight_chip, q),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Resumen de la quincena en estadios: disponible con el avance de pago como relleno y las tres cifras ejecutadas. */
@Composable
private fun BudgetSummaryCard(
    summary: BudgetSummary,
    typeFilter: BudgetItemType?,
    onTypeFilterSelect: (BudgetItemType) -> Unit
) {
    val financialColors = MinicashThemeExtensions.financialColors
    val progress = if (summary.expectedExpense > 0) {
        (summary.paidExpense.toFloat() / summary.expectedExpense.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatPill(
            label = stringResource(R.string.budget_available, (progress * 100).toInt()),
            progress = progress,
            modifier = Modifier.fillMaxWidth()
        ) { style, _ ->
            MoneyTextView(
                amountCents = summary.actualFreeAmount,
                type = if (summary.actualFreeAmount >= 0) MoneyDisplayType.INCOME else MoneyDisplayType.EXPENSE,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SummaryFigure(
                stringResource(R.string.common_income), "+" + summary.executedIncome.toCompactCurrency(), financialColors.income,
                selected = typeFilter == BudgetItemType.INCOME,
                onClick = { onTypeFilterSelect(BudgetItemType.INCOME) },
                modifier = Modifier.weight(1f)
            )
            SummaryFigure(
                stringResource(R.string.budget_reimbursements), "+" + summary.executedReimbursement.toCompactCurrency(), financialColors.income,
                selected = typeFilter == BudgetItemType.REIMBURSEMENT,
                onClick = { onTypeFilterSelect(BudgetItemType.REIMBURSEMENT) },
                modifier = Modifier.weight(1f)
            )
            SummaryFigure(
                stringResource(R.string.common_expenses), "-" + summary.paidExpense.toCompactCurrency(), financialColors.expense,
                selected = typeFilter == BudgetItemType.EXPENSE,
                onClick = { onTypeFilterSelect(BudgetItemType.EXPENSE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryFigure(
    label: String,
    value: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StatPill(label = label, valueColor = color, selected = selected, onClick = onClick, modifier = modifier) { style, tint ->
        Text(
            text = value,
            style = style.copy(fontSize = 16.sp),
            color = tint,
            maxLines = 1
        )
    }
}

/**
 * Planeado como tarjeta de la cuadrícula, con el mismo estilo que los créditos: ícono según su tipo, fecha, concepto,
 * tipo, monto y un botón a todo el ancho («Pagar» en gastos, «Recibir» en ingresos y reembolsos; «Reactivar» si ya se
 * ejecutó). Tocar la tarjeta abre la edición.
 */
@Composable
fun BudgetItemCard(
    item: BudgetItemEntity,
    onClick: () -> Unit,
    onToggleExecuted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val financialColors = MinicashThemeExtensions.financialColors
    val spacing = MinicashThemeExtensions.spacing
    // Ejecutado: tinte del color primario y más recesivo; pendiente: tarjeta normal
    val containerColor = if (item.isPaid) {
        colorScheme.primaryContainer.copy(alpha = 0.30f).compositeOver(colorScheme.cardSurface)
    } else {
        colorScheme.cardSurface
    }
    val isExpense = item.type == BudgetItemType.EXPENSE
    val displayType = if (isExpense) MoneyDisplayType.EXPENSE else MoneyDisplayType.INCOME
    val typeColor = if (isExpense) financialColors.expense else financialColors.income
    val typeIcon = when (item.type) {
        BudgetItemType.EXPENSE -> Icons.AutoMirrored.Filled.TrendingDown
        BudgetItemType.INCOME -> Icons.AutoMirrored.Filled.TrendingUp
        BudgetItemType.REIMBURSEMENT -> Icons.Default.Replay
    }
    val dateFormat = remember { appDateFormat("dd/MM", "MM/dd") }
    val dateLabel = item.dueDate?.let { dateFormat.format(Date(it)) }

    MinicashCard(
        level = CardTonalLevel.LOW,
        shape = MinicashShapes.Card,
        containerColor = containerColor,
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = typeColor.copy(alpha = 0.2f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = typeColor.asIconTint()
                        )
                    }
                }
                if (item.isPaid) {
                    Surface(shape = CircleShape, color = colorScheme.surfaceContainerHighest) {
                        Text(
                            text = stringResource(R.string.budget_executed_chip),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = spacing.small, vertical = 2.dp)
                        )
                    }
                } else if (dateLabel != null) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = item.concept,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (item.isPaid) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (item.isPaid && dateLabel != null) "${item.type.displayName} • $dateLabel" else item.type.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MoneyTextView(
                amountCents = item.amount,
                type = displayType,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                autoSizeMin = 12.sp,
                modifier = Modifier.alpha(if (item.isPaid) 0.7f else 1f)
            )
            if (item.isPaid) {
                MinicashFilledButton(
                    onClick = onToggleExecuted,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.secondaryContainer,
                        contentColor = colorScheme.onSecondaryContainer
                    ),
                    contentPadding = PaddingValues(horizontal = spacing.medium, vertical = spacing.extraSmall)
                ) {
                    Text(stringResource(R.string.budget_reactivate))
                }
            } else {
                MinicashFilledButton(
                    onClick = onToggleExecuted,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = spacing.medium, vertical = spacing.extraSmall)
                ) {
                    Text(stringResource(if (isExpense) R.string.budget_pay else R.string.budget_receive))
                }
            }
        }
    }
}

@Composable
fun ReactivateBudgetItemDialog(
    item: BudgetItemEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    MinicashAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.budget_reactivate_title), fontWeight = FontWeight.SemiBold) },
        text = {
            Text(
                stringResource(R.string.budget_reactivate_text),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            MinicashFilledButton(
                onClick = onConfirm,
            ) {
                Text(stringResource(R.string.budget_reactivate), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            MinicashTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
        shape = MinicashShapes.Hero
    )
}

@Composable
fun ConfirmPaymentDialog(
    item: BudgetItemEntity,
    onDismiss: () -> Unit,
    onConfirm: (createTransaction: Boolean) -> Unit
) {
    var createTransaction by remember { mutableStateOf(true) }

    MinicashAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.budget_confirm_title, item.concept), fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.budget_confirm_text, item.concept, item.amount.toCurrencyFormat()),
                    style = MaterialTheme.typography.bodyMedium
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = createTransaction,
                        onCheckedChange = { createTransaction = it }
                    )
                    Text(
                        text = stringResource(R.string.budget_create_tx),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            MinicashFilledButton(
                onClick = { onConfirm(createTransaction) },
            ) {
                Text(stringResource(R.string.common_confirm), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            MinicashTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
        shape = MinicashShapes.Hero
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBudgetItemDialog(
    onDismiss: () -> Unit,
    onConfirm: (concept: String, amountDouble: Double, itemType: BudgetItemType, responsible: String, dueDate: Long?) -> Unit
) {
    var concept by remember { mutableStateOf("") }
    var amountExpression by remember { mutableStateOf("") }
    var calculatedAmount by remember { mutableDoubleStateOf(0.0) }
    var responsible by remember { mutableStateOf("") }
    var itemType by remember { mutableStateOf(BudgetItemType.EXPENSE) }
    var selectedDateMillis by remember { mutableStateOf<Long?>(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val haptic = LocalHapticFeedback.current
    val haptics = rememberMinicashHaptics()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val conceptFocusRequester = remember { FocusRequester() }

    val canConfirm = concept.isNotBlank() && calculatedAmount > 0.0

    

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        conceptFocusRequester.requestFocus()
    }

    val guard = rememberDiscardGuard(isDirty = concept.isNotBlank() || amountExpression.isNotBlank() || responsible.isNotBlank(), onDismiss = onDismiss)
    DiscardChangesDialog(guard)
        GuardedModalBottomSheet(
        guard = guard,
        containerColor = MaterialTheme.colorScheme.sheetBackground,
        shape = MinicashShapes.SheetTop
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.budget_new_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                val formattedDateLabel = selectedDateMillis?.let { formatTransactionDate(it) } ?: stringResource(R.string.common_no_date)
                Surface(
                    onClick = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        showDatePicker = true
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.height(32.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formattedDateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Selector superior en píldora: [ Gasto | Ingreso | Reembolso ]
            MinicashSegmentedChoice(
                options = BudgetItemType.entries,
                isSelected = { itemType == it },
                onSelect = { itemType = it },
                label = { it.displayName }
            )

            // Importe destacado
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MinicashShapes.Card,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (amountExpression.isNotBlank()) amountExpression else "0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val cents = calculatedAmount.toCents()
                    Text(
                        text = cents.toCurrencyFormat(),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = concept,
                onValueChange = { concept = it },
                label = { Text(stringResource(R.string.tx_concept)) },
                placeholder = { Text(stringResource(R.string.budget_name_hint)) },
                singleLine = true,
                shape = MinicashShapes.Input,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(conceptFocusRequester)
            )

            OutlinedTextField(
                value = responsible,
                onValueChange = { responsible = it },
                label = { Text(stringResource(R.string.budget_responsible)) },
                placeholder = { Text(stringResource(R.string.budget_responsible_hint)) },
                singleLine = true,
                shape = MinicashShapes.Input,
                modifier = Modifier.fillMaxWidth()
            )

            // Teclado Numérico Embebido con Swipe a Operadores
            MinicashSwipeNumpad(
                amountExpression = amountExpression,
                onExpressionChange = { expr, calcVal ->
                    amountExpression = expr
                    calculatedAmount = calcVal
                }
            )

            // Botón de acción principal (Píldora full width independiente)
            MinicashButton(
                text = stringResource(R.string.budget_add),
                onClick = {
                    haptics.confirm()
                    if (calculatedAmount > 0.0) {
                        onConfirm(concept.trim(), calculatedAmount, itemType, responsible.trim(), selectedDateMillis)
                    }
                
                },
                enabled = canConfirm,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = normalizeLocalToUtcMillis(selectedDateMillis ?: System.currentTimeMillis())
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                MinicashTextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            selectedDateMillis = normalizeUtcToLocalMillis(it)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.common_accept), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                MinicashTextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBudgetItemSheet(
    item: BudgetItemEntity,
    onDismiss: () -> Unit,
    onConfirm: (concept: String, amountDouble: Double, itemType: BudgetItemType, responsible: String, dueDate: Long?) -> Unit,
    onDelete: (item: BudgetItemEntity) -> Unit
) {
    var concept by remember { mutableStateOf(item.concept) }
    val initialVal = remember(item) { centsToExpression(item.amount) }
    var amountExpression by remember { mutableStateOf(initialVal) }
    var calculatedAmount by remember { mutableDoubleStateOf(item.amount / 100.0) }
    var responsible by remember { mutableStateOf(item.responsible) }
    var itemType by remember { mutableStateOf(item.type) }
    var selectedDateMillis by remember { mutableStateOf<Long?>(item.dueDate ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    val haptic = LocalHapticFeedback.current
    val haptics = rememberMinicashHaptics()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val canConfirm = concept.isNotBlank() && calculatedAmount > 0.0

    

    if (showDeleteConfirmDialog) {
        MinicashAlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text(stringResource(R.string.budget_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.budget_delete_text, item.concept)) },
            confirmButton = {
                MinicashFilledButton(
                    onClick = {
                        haptics.heavyOrDelete()
                        onDelete(item)
                        showDeleteConfirmDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                ) {
                    Text(stringResource(R.string.common_delete), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                MinicashTextButton(onClick = { showDeleteConfirmDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            },
            shape = MinicashShapes.Hero
        )
    }

    val guard = rememberDiscardGuard(isDirty = concept != item.concept || amountExpression != initialVal || responsible != item.responsible || itemType != item.type || (item.dueDate != null && selectedDateMillis != item.dueDate), onDismiss = onDismiss)
    DiscardChangesDialog(guard)
        GuardedModalBottomSheet(
        guard = guard,
        containerColor = MaterialTheme.colorScheme.sheetBackground,
        shape = MinicashShapes.SheetTop
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.budget_edit_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                val formattedDateLabel = selectedDateMillis?.let { formatTransactionDate(it) } ?: stringResource(R.string.common_no_date)
                Surface(
                    onClick = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        showDatePicker = true
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.height(32.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formattedDateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Selector superior en píldora: [ Gasto | Ingreso | Reembolso ]
            MinicashSegmentedChoice(
                options = BudgetItemType.entries,
                isSelected = { itemType == it },
                onSelect = { itemType = it },
                label = { it.displayName }
            )

            // Importe destacado
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MinicashShapes.Card,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (amountExpression.isNotBlank()) amountExpression else "0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val cents = calculatedAmount.toCents()
                    Text(
                        text = cents.toCurrencyFormat(),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = concept,
                onValueChange = { concept = it },
                label = { Text(stringResource(R.string.tx_concept)) },
                placeholder = { Text(stringResource(R.string.budget_name_hint)) },
                singleLine = true,
                shape = MinicashShapes.Input,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = responsible,
                onValueChange = { responsible = it },
                label = { Text(stringResource(R.string.budget_responsible)) },
                placeholder = { Text(stringResource(R.string.budget_responsible_hint)) },
                singleLine = true,
                shape = MinicashShapes.Input,
                modifier = Modifier.fillMaxWidth()
            )

            // Teclado Numérico Embebido con Swipe a Operadores
            MinicashSwipeNumpad(
                amountExpression = amountExpression,
                onExpressionChange = { expr, calcVal ->
                    amountExpression = expr
                    calculatedAmount = calcVal
                }
            )

            // Botón de acción principal (Píldora full width independiente)
            MinicashButton(
                text = stringResource(R.string.tx_save_changes),
                onClick = {
                    haptics.confirm()
                    if (calculatedAmount > 0.0) {
                        onConfirm(concept.trim(), calculatedAmount, itemType, responsible.trim(), selectedDateMillis)
                    }
                
                },
                enabled = canConfirm,
                modifier = Modifier.fillMaxWidth()
            )

            MinicashOutlinedButton(
                onClick = { showDeleteConfirmDialog = true },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.budget_delete), fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = normalizeLocalToUtcMillis(selectedDateMillis ?: System.currentTimeMillis())
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                MinicashTextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            selectedDateMillis = normalizeUtcToLocalMillis(it)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.common_accept), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                MinicashTextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            )
        }
    }
}

private fun isSameDay(cal1Millis: Long, cal2Millis: Long): Boolean {
    val c1 = Calendar.getInstance().apply { timeInMillis = cal1Millis }
    val c2 = Calendar.getInstance().apply { timeInMillis = cal2Millis }
    return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) && c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopyFortnightSheet(
    viewModel: BudgetViewModel,
    onDismiss: () -> Unit,
    onConfirmed: (Int) -> Unit
) {
    val haptics = rememberMinicashHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Destino: la quincena que se está viendo; origen sugerido: la inmediata anterior
    val current = remember(uiState.fortnightKey) { Fortnight.parse(uiState.fortnightKey) ?: Fortnight.containing(java.time.LocalDate.now()) }
    var dest by remember { mutableStateOf(current) }
    var source by remember { mutableStateOf(current.shifted(-1)) }

    val monthNames = remember {
        (1..12).map { java.time.Month.of(it).getDisplayName(java.time.format.TextStyle.FULL, com.uramos.minicash.i18n.appLocale()).replaceFirstChar { c -> c.uppercase() } }
    }
    fun label(year: Int, month: Int) = "${monthNames[month - 1].take(3)} $year"

    val sourceKey = source.key
    val destKey = dest.key

    var sourceItems by remember { mutableStateOf<List<BudgetItemEntity>>(emptyList()) }
    var duplicateIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var isLoading by remember { mutableStateOf(false) }
    val isSameKey = sourceKey == destKey

    // Al cambiar origen o destino se recalcula qué partidas ya existen; las repetidas quedan desmarcadas
    LaunchedEffect(sourceKey, destKey) {
        isLoading = true
        val source = viewModel.getItemsForFortnightList(sourceKey)
        val target = if (isSameKey) emptyList() else viewModel.getItemsForFortnightList(destKey)
        val duplicates = source.filter { isDuplicateInTarget(it, target) }.map { it.id }.toSet()
        sourceItems = source
        duplicateIds = duplicates
        selectedIds = source.map { it.id }.toSet() - duplicates
        isLoading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.sheetBackground,
        shape = MinicashShapes.SheetTop
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.budget_copy_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            BudgetPeriodBar(
                leadingLabel = stringResource(R.string.common_from),
                monthLabel = label(source.year, source.month),
                fortnight = source.half,
                onPrevious = { source = source.shifted(-1) },
                onNext = { source = source.shifted(1) },
                onSelectFortnight = { source = source.copy(half = it) }
            )
            BudgetPeriodBar(
                leadingLabel = stringResource(R.string.common_to),
                monthLabel = label(dest.year, dest.month),
                fortnight = dest.half,
                onPrevious = { dest = dest.shifted(-1) },
                onNext = { dest = dest.shifted(1) },
                onSelectFortnight = { dest = dest.copy(half = it) }
            )

            if (isSameKey) {
                Text(
                    text = stringResource(R.string.budget_copy_same),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.budget_copy_items, selectedIds.size, sourceItems.size),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (sourceItems.isNotEmpty()) {
                    val allSelected = selectedIds.size == sourceItems.size
                    MinicashTextButton(
                        onClick = { selectedIds = if (allSelected) emptySet() else sourceItems.map { it.id }.toSet() }
                    ) {
                        Text(if (allSelected) stringResource(R.string.common_none) else stringResource(R.string.common_all_f), fontWeight = FontWeight.Bold)
                    }
                }
            }

            when {
                isLoading -> MinicashLoading(modifier = Modifier.size(40.dp).align(Alignment.CenterHorizontally))
                sourceItems.isEmpty() -> Text(
                    text = stringResource(R.string.budget_copy_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(sourceItems, key = { _, item -> item.id }) { index, item ->
                        val checked = item.id in selectedIds
                        Surface(
                            onClick = {
                                haptics.tick()
                                selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                            },
                            // Regla 4 de CONTRACTS: primero y último con las esquinas grandes hacia afuera, intermedios con 4 dp
                            shape = rememberSegmentedShape(index, sourceItems.size),
                            color = if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.trackSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.concept,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.type.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (item.id in duplicateIds) {
                                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
                                        Text(
                                            text = stringResource(R.string.budget_exists),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = item.amount.toCurrencyFormat(),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            MinicashFilledButton(
                onClick = {
                    haptics.confirm()
                    viewModel.copyFortnight(
                        sourceKey = sourceKey,
                        targetKey = destKey,
                        targetYear = dest.year,
                        targetMonth = dest.month,
                        itemIds = selectedIds
                    ) { count ->
                        onConfirmed(count)
                        onDismiss()
                    }
                },
                enabled = selectedIds.isNotEmpty() && !isSameKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = pluralStringResource(R.plurals.budget_copy_button, selectedIds.size, selectedIds.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** Alto de la tarjeta de partida en la cuadrícula de Gastos fijos. */
