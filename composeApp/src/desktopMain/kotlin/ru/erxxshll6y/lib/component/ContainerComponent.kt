package ru.erxxshll6y.lib.component

import com.arkivanov.decompose.Child
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.children.ChildNavState
import com.arkivanov.decompose.router.children.NavState
import com.arkivanov.decompose.router.children.SimpleChildNavState
import com.arkivanov.decompose.router.children.SimpleNavigation
import com.arkivanov.decompose.router.children.children
import com.arkivanov.decompose.value.Value
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import ru.erxxshll6y.lib.component.ContainerComponent.Children

/**
 * Контейнер: хранит слоты (дочерние decompose-компоненты) и умеет по ним навигироваться.
 *
 * @param SlotComponent тип слота, который создаёт `slotFactory`.
 */
interface ContainerComponent<out SlotComponent : Any> {
    val children: Value<Children<*, SlotComponent>>

    /** В UI выбрали вкладку. */
    fun onSelect(index: Int)

    /** В UI перетащили вкладку с позиции [fromIndex] на [toIndex]. */
    fun onMove(fromIndex: Int, toIndex: Int)

    /** В UI нажали «закрыть» на вкладке. */
    fun onTabCloseClicked(index: Int)

    class Children<out C : Any, out T : Any>(
        /** Созданные слоты вместе с их конфигурациями, в порядке вкладок. */
        val items: List<Child.Created<C, T>>,
        /** Индекс выбранного слота или `null`, если вкладок не осталось. */
        val selected: Int?,
    )
}

/**
 * @param configurations начальный набор вкладок. Конфигурации должны быть уникальными по `equals`:
 * decompose использует их как ключи дочерних компонентов.
 */
class DefaultContainerComponent<Configuration : Any, SlotComponent : Any>(
    componentContext: ComponentContext,
    private val configurations: List<Configuration>,
    serializer: KSerializer<Configuration>,
    private val slotFactory: (componentContext: ComponentContext, config: Configuration) -> SlotComponent,
) : ComponentContext by componentContext, ContainerComponent<SlotComponent> {

    init {
        require(configurations.distinct().size == configurations.size) {
            "Configurations must be unique, but got duplicates: $configurations"
        }
    }

    private val navigation = SimpleNavigation<(NavigationState<Configuration>) -> NavigationState<Configuration>>()

    // Важно: `=`, а не `get() =`. Иначе при каждом обращении будет заново вызываться children(...)
    // и мы получим "Another supplier is already registered with the key: tabs".
    override val children: Value<Children<Configuration, SlotComponent>> = children(
        source = navigation,
        stateSerializer = NavigationState.serializer(serializer),
        key = "tabs",
        initialState = {
            NavigationState(configurations = configurations, index = if (configurations.isEmpty()) null else 0)
        },
        navTransformer = { state, transformer -> transformer(state) },
        stateMapper = { state, children ->
            Children(
                items = children.map { it as Child.Created },
                selected = state.index,
            )
        },
        backTransformer = { state ->
            state.index
                ?.takeIf { it > 0 }
                ?.let { index -> { state.copy(index = index - 1) } }
        },
        childFactory = { configuration, componentContext ->
            slotFactory(componentContext, configuration)
        },
    )

    // Все проверки границ делаем внутри navigate { } по актуальному state,
    // а не по `configurations` из конструктора: после закрытия вкладок они расходятся.

    override fun onSelect(index: Int) {
        navigation.navigate { state -> state.select(index) }
    }

    override fun onMove(fromIndex: Int, toIndex: Int) {
        navigation.navigate { state -> state.move(fromIndex, toIndex) }
    }

    override fun onTabCloseClicked(index: Int) {
        navigation.navigate { state -> state.close(index) }
    }
}

@Serializable
internal data class NavigationState<Configuration : Any>(
    val configurations: List<Configuration>,
    val index: Int?,
) : NavState<Configuration> {

    override val children: List<ChildNavState<Configuration>> by lazy {
        configurations.mapIndexed { index, config ->
            SimpleChildNavState(
                configuration = config,
                status = if (index == this.index) ChildNavState.Status.RESUMED else ChildNavState.Status.CREATED,
            )
        }
    }

    fun select(newIndex: Int): NavigationState<Configuration> =
        if (newIndex in configurations.indices) copy(index = newIndex) else this

    /** Переставляет вкладку; выделение остаётся на той же вкладке, на которой было. */
    fun move(fromIndex: Int, toIndex: Int): NavigationState<Configuration> {
        if (fromIndex !in configurations.indices || toIndex !in configurations.indices || fromIndex == toIndex) {
            return this
        }

        val updated = configurations.toMutableList()
        updated.add(toIndex, updated.removeAt(fromIndex))

        val selected = index
        val newIndex = when {
            selected == null -> null
            selected == fromIndex -> toIndex
            selected in (fromIndex + 1)..toIndex -> selected - 1 // утащили вправо через выбранную
            selected in toIndex until fromIndex -> selected + 1 // утащили влево через выбранную
            else -> selected
        }

        return copy(configurations = updated, index = newIndex)
    }

    /**
     * Закрывает вкладку. Если закрыли выбранную, выбирается соседняя (та, что встала на её место,
     * или последняя). Если закрыли вкладку левее выбранной, выделение сдвигается вместе с ней.
     */
    fun close(closedIndex: Int): NavigationState<Configuration> {
        if (closedIndex !in configurations.indices) return this

        val updated = configurations.toMutableList().apply { removeAt(closedIndex) }

        val selected = index
        val newIndex = when {
            updated.isEmpty() || selected == null -> null
            selected == closedIndex -> closedIndex.coerceAtMost(updated.lastIndex)
            selected > closedIndex -> selected - 1
            else -> selected
        }

        return copy(configurations = updated, index = newIndex)
    }
}
