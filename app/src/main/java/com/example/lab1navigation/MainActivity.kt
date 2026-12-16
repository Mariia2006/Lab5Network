package com.example.lab1navigation

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.lab1navigation.ui.theme.Lab1NavigationTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val labViewModel: LabViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Lab1NavigationTheme {
                Lab1NavigationApp(labViewModel)
            }
        }
    }
}

@Composable
fun Lab1NavigationApp(viewModel: LabViewModel) {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestinations.TASKS) }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestinations.entries.forEach {
                item(
                    icon = {
                        Icon(
                            painter = painterResource(it.icon),
                            contentDescription = it.label
                        )
                    },
                    label = { Text(it.label) },
                    selected = it == currentDestination,
                    onClick = { currentDestination = it }
                )
            }
        }
    ) {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            val screenModifier = Modifier.padding(innerPadding)
            when (currentDestination) {
                AppDestinations.TASKS -> TasksScreen(viewModel = viewModel, modifier = screenModifier)
                AppDestinations.NOTES -> NotesScreen(modifier = screenModifier)
                AppDestinations.INFO -> InfoScreen(modifier = screenModifier)
            }
        }
    }
}

enum class AppDestinations(
    val label: String,
    val icon: Int,
) {
    TASKS("Завдання", android.R.drawable.ic_menu_agenda),
    NOTES("Нотатки", android.R.drawable.ic_menu_edit),
    INFO("Інфо", android.R.drawable.ic_dialog_info),
}

// екран 1, робота з локальною БД Room, завантаження з JSON API та спільний список
@Composable
fun TasksScreen(viewModel: LabViewModel, modifier: Modifier = Modifier) {
    val items by viewModel.feedItems.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val apiStatusMessage by viewModel.apiStatusMessage.collectAsState()

    var showAddCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var showTaskDialog by rememberSaveable { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Панель керування, додавання записів вручну та завантаження з зовнішнього API
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = {
                    editingTask = null
                    showTaskDialog = true
                },
                modifier = Modifier.weight(1f),
                enabled = categories.isNotEmpty()
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(2.dp))
                Text("Справа", maxLines = 1)
            }
            OutlinedButton(
                onClick = { showAddCategoryDialog = true }
            ) {
                Text("+ Кат.", maxLines = 1)
            }
            OutlinedButton(
                onClick = { viewModel.loadFromApi() },
                enabled = !isLoading
            ) {
                Text("З API", maxLines = 1)
            }
        }

        // Індикатор завантаження мережевого запиту
        if (isLoading) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Повідомлення про результат синхронізації з API
        apiStatusMessage?.let { message ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                fontSize = 13.sp,
                color = if (message.startsWith("Помилка")) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Спільний список, що виводить дані з обох таблиць бази даних
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(
                items = items,
                key = { it.key }
            ) { item ->
                when (item) {
                    is CategoriesRowItem -> CategoryFilterRow(
                        categories = item.categories,
                        selectedId = item.selectedCategoryId,
                        onSelect = { viewModel.selectCategory(it) },
                        onDeleteCategory = { viewModel.deleteCategory(it) }
                    )
                    is CategoryHeaderItem -> CategorySectionHeader(item)
                    is TaskWithCategoryItem -> TaskDatabaseCard(
                        item = item,
                        onToggleComplete = { viewModel.toggleTaskCompleted(item.task) },
                        onEdit = {
                            editingTask = item.task
                            showTaskDialog = true
                        },
                        onDelete = { viewModel.deleteTask(item.task) }
                    )
                }
            }
        }
    }

    // Діалог додавання нової категорії - таблиця categories
    if (showAddCategoryDialog) {
        var categoryName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("Нова категорія") },
            text = {
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = { categoryName = it },
                    label = { Text("Назва категорії") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addCategory(categoryName)
                    showAddCategoryDialog = false
                }) { Text("Зберегти") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text("Скасувати") }
            }
        )
    }

    // Діалог додавання або редагування справи - таблиця tasks
    if (showTaskDialog && categories.isNotEmpty()) {
        var title by remember { mutableStateOf(editingTask?.title ?: "") }
        var deadline by remember { mutableStateOf(editingTask?.deadline ?: "") }
        var selectedCatId by remember {
            mutableStateOf(editingTask?.categoryId ?: categories.first().id)
        }

        AlertDialog(
            onDismissRequest = { showTaskDialog = false },
            title = { Text(if (editingTask == null) "Додати справу" else "Редагувати справу") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Назва справи") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = deadline,
                        onValueChange = { deadline = it },
                        label = { Text("Термін виконання") },
                        singleLine = true
                    )
                    Text("Категорія:", fontWeight = FontWeight.Medium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = cat.id == selectedCatId,
                                onClick = { selectedCatId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        val current = editingTask
                        if (current == null) {
                            viewModel.addTask(selectedCatId, title, deadline)
                        } else {
                            viewModel.updateTask(
                                current.copy(
                                    categoryId = selectedCatId,
                                    title = title.trim(),
                                    deadline = deadline.ifBlank { "Без терміну" }
                                )
                            )
                        }
                    }
                    showTaskDialog = false
                }) { Text("Зберегти") }
            },
            dismissButton = {
                TextButton(onClick = { showTaskDialog = false }) { Text("Скасувати") }
            }
        )
    }
}

// Горизонтальний список категорій із БД
@Composable
fun CategoryFilterRow(
    categories: List<CategoryEntity>,
    selectedId: Int?,
    onSelect: (Int?) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = selectedId == null,
                onClick = { onSelect(null) },
                label = { Text("Усі") }
            )
        }
        items(categories, key = { it.id }) { category ->
            FilterChip(
                selected = selectedId == category.id,
                onClick = { onSelect(category.id) },
                label = { Text(category.name) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Видалити категорію",
                        modifier = Modifier.clickable { onDeleteCategory(category) }
                    )
                }
            )
        }
    }
}

// Заголовок секції категорії у спільному списку
@Composable
fun CategorySectionHeader(item: CategoryHeaderItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Категорія: ${item.category.name}",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Справ: ${item.tasksCount}",
            fontSize = 14.sp
        )
    }
}

// Картка завдання з БД
@Composable
fun TaskDatabaseCard(
    item: TaskWithCategoryItem,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleComplete() },
        colors = CardDefaults.cardColors(
            containerColor = if (item.task.isCompleted) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.task.isCompleted) "✓ ${item.task.title}" else item.task.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${item.categoryName} • ${item.task.deadline}",
                    fontSize = 13.sp
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Редагувати")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Видалити")
            }
        }
    }
}

@Composable
fun NotesScreen(modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "notes_main",
        modifier = modifier.fillMaxSize()
    ) {
        composable("notes_main") {
            NotesMainSubScreen(
                onNavigateToDetails = { navController.navigate("notes_details") }
            )
        }
        composable("notes_details") {
            NotesDetailsSubScreen(
                onNavigateToExtra = { navController.navigate("notes_extra") },
                onBack = { navController.popBackStack() }
            )
        }
        composable("notes_extra") {
            NotesExtraSubScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
fun InfoScreen(modifier: Modifier = Modifier) {
    var infoText by rememberSaveable { mutableStateOf("Лабораторна робота №5") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Bottom
    ) {
        Text(
            text = infoText,
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = { infoText = "Розробник: студентка" },
            modifier = Modifier
                .width(220.dp)
                .height(56.dp)
        ) {
            Text("Показати автора")
        }
    }
}

// підекран 1
@Composable
fun NotesMainSubScreen(onNavigateToDetails: () -> Unit) {
    var noteText by rememberSaveable { mutableStateOf("Нотатка порожня") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top
    ) {
        Text(
            text = noteText,
            fontSize = 28.sp
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = { noteText = "Запис збережено" },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Зберегти запис", fontSize = 18.sp)
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onNavigateToDetails,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Відкрити деталі нотатки →", fontSize = 16.sp)
        }
    }
}

// підекран 2
@Composable
fun NotesDetailsSubScreen(
    onNavigateToExtra: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Деталі нотатки",
                    fontSize = 22.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Тут відображається розширений опис нотатки.",
                    fontSize = 16.sp
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onNavigateToExtra,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Додаткові налаштування →")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("← Назад до нотаток")
        }
    }
}

// підекран 3
@Composable
fun NotesExtraSubScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Параметри нотатки",
            fontSize = 24.sp
        )
        Text(
            text = "Спробуйте натиснути системну кнопку « ← Назад» на панелі телефону або зробити свайп від краю екрана.",
            fontSize = 16.sp
        )
        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(" ← Назад")
        }
    }
}

// Моделі елементів для спільного списку, вони об'єднують дані з обох таблиць БД
sealed interface FeedListItem {
    val key: String
}

data class CategoriesRowItem(
    val categories: List<CategoryEntity>,
    val selectedCategoryId: Int?
) : FeedListItem {
    override val key: String = "categories_row"
}

data class CategoryHeaderItem(
    val category: CategoryEntity,
    val tasksCount: Int
) : FeedListItem {
    override val key: String = "cat_header_${category.id}"
}

data class TaskWithCategoryItem(
    val task: TaskEntity,
    val categoryName: String
) : FeedListItem {
    override val key: String = "task_${task.id}"
}

// Репозиторій для роботи з Room DAO та мережевим API (Retrofit)
class TasksRepository(private val dao: AppDao) {
    val categoriesFlow = dao.getAllCategories()
    val tasksFlow = dao.getAllTasks()

    // Початкове заповнення БД тестовими даними при першому запуску
    suspend fun seedIfEmpty() {
        if (dao.getCategoriesCount() == 0) {
            val homeId = dao.insertCategory(CategoryEntity(name = "Дім")).toInt()
            val shopId = dao.insertCategory(CategoryEntity(name = "Покупки")).toInt()
            val healthId = dao.insertCategory(CategoryEntity(name = "Здоров'я")).toInt()
            val personalId = dao.insertCategory(CategoryEntity(name = "Особисте")).toInt()

            dao.insertTask(TaskEntity(categoryId = healthId, title = "Зробити ранкову зарядку", deadline = "Щодня вранці", isCompleted = true))
            dao.insertTask(TaskEntity(categoryId = personalId, title = "Забрати посилку з поштомату", deadline = "Сьогодні до 20:00", isCompleted = false))
            dao.insertTask(TaskEntity(categoryId = shopId, title = "Купити продукти на вечерю", deadline = "Сьогодні, 19:00", isCompleted = false))
            dao.insertTask(TaskEntity(categoryId = homeId, title = "Передати показники лічильників", deadline = "До кінця тижня", isCompleted = false))
            dao.insertTask(TaskEntity(categoryId = healthId, title = "Записатися на огляд до стоматолога", deadline = "Завтра, 11:00", isCompleted = false))
        }
    }

    // Завантаження JSON із зовнішнього API через Retrofit та збереження в локальну БД Room
    suspend fun syncTodosFromApi(): Int {
        val remoteTodos = RetrofitClient.apiService.getTodos().take(10)
        val existingCategory = dao.getCategoryByName("З API")
        val categoryId = existingCategory?.id
            ?: dao.insertCategory(CategoryEntity(name = "З API")).toInt()

        val entities = remoteTodos.map { dto ->
            TaskEntity(
                id = 10000 + dto.id,
                categoryId = categoryId,
                title = dto.title.replaceFirstChar { it.uppercase() },
                deadline = "API #${dto.id}",
                isCompleted = dto.completed
            )
        }
        dao.insertTasks(entities)
        return categoryId
    }

    suspend fun addCategory(name: String) = dao.insertCategory(CategoryEntity(name = name))
    suspend fun deleteCategory(category: CategoryEntity) = dao.deleteCategory(category)
    suspend fun addTask(task: TaskEntity) = dao.insertTask(task)
    suspend fun updateTask(task: TaskEntity) = dao.updateTask(task)
    suspend fun deleteTask(task: TaskEntity) = dao.deleteTask(task)
}

// ViewModel керує операціями з БД мережевими запитами та формує спільний список для UI
class LabViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TasksRepository(AppDatabase.getDatabase(application).appDao())
    private val selectedCategoryId = MutableStateFlow<Int?>(null)

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _apiStatusMessage = MutableStateFlow<String?>(null)
    val apiStatusMessage: StateFlow<String?> = _apiStatusMessage

    val categories: StateFlow<List<CategoryEntity>> = repository.categoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val feedItems: StateFlow<List<FeedListItem>> = combine(
        repository.categoriesFlow,
        repository.tasksFlow,
        selectedCategoryId
    ) { categories, tasks, selectedId ->
        val result = mutableListOf<FeedListItem>()
        result.add(CategoriesRowItem(categories, selectedId))

        val visibleCategories = if (selectedId == null) {
            categories
        } else {
            categories.filter { it.id == selectedId }
        }

        visibleCategories.forEach { category ->
            val categoryTasks = tasks.filter { it.categoryId == category.id }
            result.add(CategoryHeaderItem(category, categoryTasks.size))
            categoryTasks.forEach { task ->
                result.add(TaskWithCategoryItem(task, category.name))
            }
        }
        result
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.seedIfEmpty()
        }
    }

    fun loadFromApi() {
        viewModelScope.launch {
            _isLoading.value = true
            _apiStatusMessage.value = null
            try {
                val apiCategoryId = repository.syncTodosFromApi()
                selectedCategoryId.value = apiCategoryId
                _apiStatusMessage.value = "Завантажено 10 завдань із JSON API та збережено в БД"
            } catch (e: Exception) {
                _apiStatusMessage.value = "Помилка мережі: ${e.localizedMessage ?: "перевірте інтернет"}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun selectCategory(categoryId: Int?) {
        selectedCategoryId.value = categoryId
    }

    fun addCategory(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.addCategory(name.trim()) }
    }

    fun deleteCategory(category: CategoryEntity) {
        if (selectedCategoryId.value == category.id) selectedCategoryId.value = null
        viewModelScope.launch { repository.deleteCategory(category) }
    }

    fun addTask(categoryId: Int, title: String, deadline: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addTask(
                TaskEntity(
                    categoryId = categoryId,
                    title = title.trim(),
                    deadline = deadline.ifBlank { "Без терміну" }
                )
            )
        }
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch { repository.updateTask(task) }
    }

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            repository.updateTask(task.copy(isCompleted = !task.isCompleted))
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch { repository.deleteTask(task) }
    }
}