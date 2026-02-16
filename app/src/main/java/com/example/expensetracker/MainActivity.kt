package com.example.expensetracker

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.round

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ExpenseApp() }
    }
}

/* ----------------------- Model ----------------------- */

data class Expense(
    val id: Long,
    val title: String,
    val amount: Double,
    val category: String,
    val createdAtMillis: Long
)

/* ----------------------- UI State Enums ----------------------- */

private enum class TimeFilter(val label: String) {
    TODAY("Danas"),
    THIS_MONTH("Ovaj mesec"),
    ALL("Sve")
}

private enum class SortOption(val label: String) {
    NEWEST("Najnovije"),
    OLDEST("Najstarije"),
    AMOUNT_DESC("Najveći iznos"),
    AMOUNT_ASC("Najmanji iznos")
}

/* ----------------------- Screen ----------------------- */

@Composable
fun ExpenseApp() {
    val context = androidx.compose.ui.platform.LocalContext.current

    val categories = remember {
        listOf("Ostalo", "Hrana", "Internet", "Prevoz", "Računi", "Zabava", "Kupovina", "Trening")
    }

    // Persistent state
    var expenses by remember { mutableStateOf(loadExpenses(context)) }

    // Filters / sort
    var timeFilter by remember { mutableStateOf(TimeFilter.ALL) }
    var categoryFilter by remember { mutableStateOf("Sve kategorije") }
    var sortOption by remember { mutableStateOf(SortOption.NEWEST) }

    // Form state
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(categories.first()) }

    // Validation
    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }

    // Edit mode
    var editingId by remember { mutableStateOf<Long?>(null) }

    // Menus
    var sortMenuOpen by remember { mutableStateOf(false) }
    var categoryFilterMenuOpen by remember { mutableStateOf(false) }
    var categoryPickMenuOpen by remember { mutableStateOf(false) }

    // Filtered + sorted list
    val filtered = remember(expenses, timeFilter, categoryFilter) {
        expenses
            .asSequence()
            .filter { exp ->
                when (timeFilter) {
                    TimeFilter.TODAY -> isToday(exp.createdAtMillis)
                    TimeFilter.THIS_MONTH -> isThisMonth(exp.createdAtMillis)
                    TimeFilter.ALL -> true
                }
            }
            .filter { exp ->
                if (categoryFilter == "Sve kategorije") true else exp.category == categoryFilter
            }
            .toList()
    }

    val shown = remember(filtered, sortOption) {
        when (sortOption) {
            SortOption.NEWEST -> filtered.sortedByDescending { it.createdAtMillis }
            SortOption.OLDEST -> filtered.sortedBy { it.createdAtMillis }
            SortOption.AMOUNT_DESC -> filtered.sortedByDescending { it.amount }
            SortOption.AMOUNT_ASC -> filtered.sortedBy { it.amount }
        }
    }

    val totalShown = remember(shown) { shown.sumOf { it.amount } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        /* ---------- Header row ---------- */
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Evidencija troškova",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Ukupno (${timeFilter.label}): ${formatRsd(totalShown)}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            TextButton(
                onClick = {
                    expenses = emptyList()
                    saveExpenses(context, expenses)
                    // exit edit mode + clear inputs
                    editingId = null
                    title = ""
                    amountText = ""
                    selectedCategory = categories.first()
                    titleError = null
                    amountError = null
                },
                enabled = expenses.isNotEmpty()
            ) {
                Text("Obriši sve")
            }
        }

        Spacer(Modifier.height(12.dp))

        /* ---------- Filter row (time) ---------- */
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { timeFilter = TimeFilter.TODAY },
                colors = if (timeFilter == TimeFilter.TODAY) selectedOutlinedButtonColors() else ButtonDefaults.outlinedButtonColors()
            ) { Text(TimeFilter.TODAY.label) }

            OutlinedButton(
                onClick = { timeFilter = TimeFilter.THIS_MONTH },
                colors = if (timeFilter == TimeFilter.THIS_MONTH) selectedOutlinedButtonColors() else ButtonDefaults.outlinedButtonColors()
            ) { Text(TimeFilter.THIS_MONTH.label) }

            OutlinedButton(
                onClick = { timeFilter = TimeFilter.ALL },
                colors = if (timeFilter == TimeFilter.ALL) selectedOutlinedButtonColors() else ButtonDefaults.outlinedButtonColors()
            ) { Text(TimeFilter.ALL.label) }
        }

        Spacer(Modifier.height(10.dp))

        /* ---------- Filter row (category + sort) ---------- */
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box {
                OutlinedButton(onClick = { categoryFilterMenuOpen = true }) {
                    Text(categoryFilter)
                }
                DropdownMenu(
                    expanded = categoryFilterMenuOpen,
                    onDismissRequest = { categoryFilterMenuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Sve kategorije") },
                        onClick = {
                            categoryFilter = "Sve kategorije"
                            categoryFilterMenuOpen = false
                        }
                    )
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                categoryFilter = cat
                                categoryFilterMenuOpen = false
                            }
                        )
                    }
                }
            }

            Box {
                OutlinedButton(onClick = { sortMenuOpen = true }) {
                    Text("Sort: ${sortOption.label}")
                }
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false }
                ) {
                    SortOption.entries.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt.label) },
                            onClick = {
                                sortOption = opt
                                sortMenuOpen = false
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        /* ---------- Form ---------- */
        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                if (titleError != null) titleError = null
            },
            label = { Text("Naziv troška") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = titleError != null,
            supportingText = {
                if (titleError != null) Text(titleError!!)
            }
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = amountText,
            onValueChange = {
                amountText = it
                if (amountError != null) amountError = null
            },
            label = { Text("Iznos") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = amountError != null,
            supportingText = {
                if (amountError != null) Text(amountError!!)
                else Text("Dozvoljeno: 1200 ili 1200,50")
            }
        )

        Spacer(Modifier.height(8.dp))

        Box {
            OutlinedButton(
                onClick = { categoryPickMenuOpen = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Kategorija: $selectedCategory")
            }

            DropdownMenu(
                expanded = categoryPickMenuOpen,
                onDismissRequest = { categoryPickMenuOpen = false }
            ) {
                categories.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat) },
                        onClick = {
                            selectedCategory = cat
                            categoryPickMenuOpen = false
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val isEditing = editingId != null

            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    val cleanTitle = title.trim()
                    val parsed = parseAmount(amountText)

                    var ok = true
                    if (cleanTitle.isBlank()) {
                        titleError = "Unesi naziv."
                        ok = false
                    }
                    if (parsed == null) {
                        amountError = "Nevalidan iznos (npr. 1200 ili 1200,50)."
                        ok = false
                    }

                    if (!ok) return@Button

                    if (isEditing) {
                        val id = editingId!!
                        expenses = expenses.map { e ->
                            if (e.id == id) {
                                e.copy(
                                    title = cleanTitle,
                                    amount = parsed!!,
                                    category = selectedCategory
                                )
                            } else e
                        }
                    } else {
                        expenses = expenses + Expense(
                            id = System.currentTimeMillis(),
                            title = cleanTitle,
                            amount = parsed!!,
                            category = selectedCategory,
                            createdAtMillis = System.currentTimeMillis()
                        )
                    }

                    saveExpenses(context, expenses)

                    // reset form + exit edit
                    editingId = null
                    title = ""
                    amountText = ""
                    selectedCategory = categories.first()
                    titleError = null
                    amountError = null
                }
            ) {
                Text(if (isEditing) "Sačuvaj izmene" else "Dodaj trošak")
            }

            if (editingId != null) {
                OutlinedButton(
                    onClick = {
                        editingId = null
                        title = ""
                        amountText = ""
                        selectedCategory = categories.first()
                        titleError = null
                        amountError = null
                    }
                ) { Text("Otkaži") }
            }
        }

        Spacer(Modifier.height(16.dp))

        /* ---------- List ---------- */
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(shown) { _, exp ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = exp.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = exp.category,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = formatDateTime(exp.createdAtMillis),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = formatRsd(exp.amount),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            TextButton(
                                onClick = {
                                    // Enter edit mode: load fields
                                    editingId = exp.id
                                    title = exp.title
                                    amountText = if (exp.amount % 1.0 == 0.0) exp.amount.toInt().toString() else exp.amount.toString()
                                    selectedCategory = exp.category
                                    titleError = null
                                    amountError = null
                                }
                            ) { Text("Izmeni") }

                            TextButton(
                                onClick = {
                                    expenses = expenses.filterNot { it.id == exp.id }
                                    saveExpenses(context, expenses)

                                    // if deleted the one being edited -> exit edit
                                    if (editingId == exp.id) {
                                        editingId = null
                                        title = ""
                                        amountText = ""
                                        selectedCategory = categories.first()
                                        titleError = null
                                        amountError = null
                                    }
                                }
                            ) { Text("Obriši") }
                        }
                    }
                }
            }
        }
    }
}

/* ----------------------- Storage (SharedPreferences JSON) ----------------------- */

private const val PREFS_NAME = "expense_prefs"
private const val KEY_EXPENSES = "expenses_json"

private fun loadExpenses(context: Context): List<Expense> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_EXPENSES, null) ?: return emptyList()

    return try {
        val arr = JSONArray(raw)
        val out = ArrayList<Expense>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                Expense(
                    id = o.getLong("id"),
                    title = o.getString("title"),
                    amount = o.getDouble("amount"),
                    category = o.optString("category", "Ostalo"),
                    createdAtMillis = o.getLong("createdAtMillis")
                )
            )
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

private fun saveExpenses(context: Context, expenses: List<Expense>) {
    val arr = JSONArray()
    expenses.forEach { e ->
        val o = JSONObject()
        o.put("id", e.id)
        o.put("title", e.title)
        o.put("amount", e.amount)
        o.put("category", e.category)
        o.put("createdAtMillis", e.createdAtMillis)
        arr.put(o)
    }

    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_EXPENSES, arr.toString()).apply()
}

/* ----------------------- Helpers ----------------------- */

private fun parseAmount(text: String): Double? {
    val cleaned = text.trim().replace(",", ".")
    if (cleaned.isBlank()) return null

    // allow only digits and one dot
    var dots = 0
    for (ch in cleaned) {
        if (ch == '.') dots++
        else if (!ch.isDigit()) return null
    }
    if (dots > 1) return null

    return cleaned.toDoubleOrNull()
}

private fun formatDateTime(millis: Long): String {
    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}

private fun formatRsd(value: Double): String {
    val rounded = round(value * 100) / 100.0
    val txt = if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    return "$txt RSD"
}

private fun isToday(millis: Long): Boolean {
    val cal = Calendar.getInstance()
    val nowYear = cal.get(Calendar.YEAR)
    val nowDay = cal.get(Calendar.DAY_OF_YEAR)

    cal.timeInMillis = millis
    return cal.get(Calendar.YEAR) == nowYear && cal.get(Calendar.DAY_OF_YEAR) == nowDay
}

private fun isThisMonth(millis: Long): Boolean {
    val cal = Calendar.getInstance()
    val nowYear = cal.get(Calendar.YEAR)
    val nowMonth = cal.get(Calendar.MONTH)

    cal.timeInMillis = millis
    return cal.get(Calendar.YEAR) == nowYear && cal.get(Calendar.MONTH) == nowMonth
}

@Composable
private fun selectedOutlinedButtonColors() = ButtonDefaults.outlinedButtonColors(
    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
    contentColor = MaterialTheme.colorScheme.primary
)
