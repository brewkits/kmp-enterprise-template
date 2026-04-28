# Navigation Architecture & Migration Guide

## Kiến trúc Tổng quan (Command Bus Pattern)

```
ViewModel / UseCase
       │ inject Navigator (GuardedNavigator)
       │ navigator.navigateTo(SomeRoute)
       ▼
GuardedNavigator ──── isLoggedIn? ──── NO ──► navigateAndClear(NavRoute.Login)
       │ YES
       ▼
GlobalNavigator
  Relay<NavigationCommand>.dispatch(Push(route))
       │
       ▼ (Flow)
NavigationEventHandler  ← THE ONLY FILE that knows about the UI nav library
       │
       ▼
NavHostController.navigate(route)   ← Jetpack (current)
 — OR —
VoyagerNavigator.push(screen)       ← Voyager (future)
 — OR —
StackNavigation.push(config)        ← Decompose (future)
```

---

## Thêm Route mới cho Feature mới

### 1. Định nghĩa Route trong `:feature:<name>:api`

```kotlin
// feature/booking/api/.../BookingRoute.kt
sealed interface BookingRoute {
    @Serializable data object List : BookingRoute
    @Serializable data class Detail(val bookingId: String) : BookingRoute
}
```

### 2. Điều hướng từ ViewModel

```kotlin
class BookingViewModel(private val navigator: Navigator) : BaseMviViewModel(...) {
    fun onBookingTapped(id: String) = execute {
        navigator.navigateTo(BookingRoute.Detail(id))
    }
}
```

### 3. Đăng ký NavGraph trong `composeApp`

```kotlin
// App.kt → NavHost block
composable<BookingRoute.List> { BookingListScreen() }
composable<BookingRoute.Detail> { entry ->
    val route: BookingRoute.Detail = entry.toRoute()
    BookingDetailScreen(bookingId = route.bookingId)
}
```

### 4. Thêm Public Route (nếu không cần auth)

```kotlin
// GuardedNavigator.kt
private fun isPublicRoute(route: Any): Boolean = when (route) {
    is NavRoute.Login -> true
    is BookingRoute.Preview -> true  // ← thêm ở đây
    else -> false
}
```

---

## Swap sang Voyager

**Chỉ 1 file thay đổi:** `NavigationEventHandler.kt`

```kotlin
// BEFORE (Jetpack)
@Composable
fun NavigationEventHandler(navController: NavHostController, bus: NavigationBus = koinInject()) {
    LaunchedEffect(navController) {
        bus.commands.collect { command ->
            when (command) {
                is NavigationCommand.Push -> navController.navigate(command.route) { ... }
                NavigationCommand.Pop -> navController.popBackStack()
                NavigationCommand.PopToRoot -> navController.popBackStack(NavRoute.Home, false)
            }
        }
    }
}

// AFTER (Voyager)
@Composable
fun NavigationEventHandler(bus: NavigationBus = koinInject()) {
    val voyagerNavigator = LocalNavigator.currentOrThrow
    LaunchedEffect(Unit) {
        bus.commands.collect { command ->
            when (command) {
                is NavigationCommand.Push -> {
                    val screen = RouteMapper.toVoyagerScreen(command.route)
                    if (command.clearBackStack) voyagerNavigator.replaceAll(screen)
                    else voyagerNavigator.push(screen)
                }
                NavigationCommand.Pop -> voyagerNavigator.pop()
                NavigationCommand.PopToRoot -> voyagerNavigator.popUntilRoot()
            }
        }
    }
}
```

**Cần viết thêm:** `RouteMapper.toVoyagerScreen(route: Any): Screen` — map từng Route sang Screen tương ứng của Voyager.

---

## Swap sang Decompose

Decompose có triết lý khác: Navigation là **State** (không phải Command). Cần tái cấu trúc thêm:

### Điểm khác biệt cốt lõi

| | Jetpack / Voyager | Decompose |
|---|---|---|
| Navigation trigger | `navController.navigate()` | `navigation.push(Config)` |
| Back stack | UI-managed | Component tree |
| State persistence | SavedStateHandle | Decompose state |
| iOS compatible | Limited | First-class |

### Migration Steps (1-2 tuần cho app lớn)

1. **Tạo `RootComponent`** — thay thế `NavHost` bằng `ChildStack`.
2. **Map Route → Config**: `NavRoute.Login → Config.Login`, `NavRoute.Home → Config.Home`, v.v.
3. **Thay hầu hết `LaunchedEffect` navigation** bằng callbacks qua Component.
4. **Update `NavigationEventHandler`** để gọi `RootComponent.navigate(config)`.
5. **Test kỹ iOS** — điểm mạnh nhất của Decompose là state persistence trên iOS (qua process death).

### Khi nào nên dùng Decompose?
- Dự án ≥ 10 màn hình với navigation state phức tạp.
- Yêu cầu state persistence trên iOS khi app bị kill.
- Team có thời gian học và không cần ra mắt gấp.

---

## Kết luận

> **Nguyên tắc vàng:** Không có ViewModel nào được `import` bất kỳ thứ gì từ `androidx.navigation`, `cafe.adriel.voyager`, hay `com.arkivanov.decompose`.
> 
> Toàn bộ Feature module chỉ được phép biết đến: `Navigator` interface và Route của chính mình.
